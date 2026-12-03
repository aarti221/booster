package peakride.android.automation

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import peakride.android.input.InputCoordinator
import peakride.android.settings.SettingsStore
import peakride.core.automation.AutomationAction
import peakride.core.automation.AutomationEngine
import peakride.core.automation.AutomationEvent
import peakride.core.automation.AutomationRule
import peakride.core.automation.AutomationTrigger
import peakride.core.telemetry.TelemetrySnapshot

data class AutomationLogEntry(
    val timestampMs: Long,
    val ruleId: String,
    val trigger: AutomationTrigger,
    val action: AutomationAction,
    val detail: String
)

/**
 * Safe allow-listed rule coordinator.
 * Persists rule enablement in SettingsStore and executes only built-in AETHER actions.
 */
object AndroidAutomationCoordinator {
    private const val PREF_PREFIX = "automation.rule."
    private const val CHANNEL_ID = "nexos_automation"
    private var lastThermalAlertMs = 0L
    private var lastBatteryAlertMs = 0L

    private val defaultRules = listOf(
        AutomationRule("game_launch_load_profile", AutomationTrigger.GAME_LAUNCHED, AutomationAction.LOAD_PROFILE, true),
        AutomationRule("game_launch_activate_panel", AutomationTrigger.GAME_LAUNCHED, AutomationAction.ACTIVATE_PANEL, true),
        AutomationRule("game_launch_init_keymapper", AutomationTrigger.GAME_LAUNCHED, AutomationAction.INITIALIZE_KEYMAPPER, false),
        AutomationRule("controller_disconnect_release", AutomationTrigger.CONTROLLER_DISCONNECTED, AutomationAction.RELEASE_INPUTS, true),
        AutomationRule("game_exit_stop_services", AutomationTrigger.GAME_EXITED, AutomationAction.STOP_GAMING_SERVICES, true),
        AutomationRule("thermal_warning_notify", AutomationTrigger.THERMAL_WARNING, AutomationAction.NOTIFY_USER, true),
        AutomationRule("battery_low_notify", AutomationTrigger.BATTERY_LOW, AutomationAction.NOTIFY_USER, true)
    )

    private var engine: AutomationEngine? = null
    private val _rules = MutableStateFlow<List<AutomationRule>>(defaultRules)
    val rules: StateFlow<List<AutomationRule>> = _rules.asStateFlow()

    private val _history = MutableStateFlow<List<AutomationLogEntry>>(emptyList())
    val history: StateFlow<List<AutomationLogEntry>> = _history.asStateFlow()

    @Synchronized
    fun ensureLoaded(context: Context): AutomationEngine {
        engine?.let { return it }
        val app = context.applicationContext
        val loaded = defaultRules.map { rule ->
            rule.copy(enabled = SettingsStore.getBoolean(app, PREF_PREFIX + rule.id, rule.enabled))
        }
        val created = AutomationEngine(loaded)
        engine = created
        _rules.value = created.all()
        return created
    }

    @Synchronized
    fun setRuleEnabled(context: Context, ruleId: String, enabled: Boolean) {
        val eng = ensureLoaded(context)
        eng.setEnabled(ruleId, enabled)
        SettingsStore.setBoolean(context.applicationContext, PREF_PREFIX + ruleId, enabled)
        _rules.value = eng.all()
    }

    fun evaluateTelemetry(context: Context, snapshot: TelemetrySnapshot) {
        if (!SettingsStore.getBoolean(context, "automation.enabled", true)) return
        val now = System.currentTimeMillis()
        val thermal = snapshot.thermalSeverity ?: 0
        val tempC = snapshot.batteryTempC ?: snapshot.cpuTempC ?: 0.0
        if ((thermal >= 3 || tempC >= 44.0) && now - lastThermalAlertMs > 60_000L) {
            lastThermalAlertMs = now
            dispatch(context, AutomationEvent(AutomationTrigger.THERMAL_WARNING, "Thermal level $thermal (${String.format("%.1f", tempC)}°C)", now))
        }
        val battery = snapshot.batteryPercent
        if (battery != null && battery <= 15.0 && snapshot.charging != true && now - lastBatteryAlertMs > 120_000L) {
            lastBatteryAlertMs = now
            dispatch(context, AutomationEvent(AutomationTrigger.BATTERY_LOW, "Battery ${battery.toInt()}%", now))
        }
    }

    fun onControllerDisconnected(context: Context) {
        if (!SettingsStore.getBoolean(context, "automation.enabled", true)) return
        dispatch(context, AutomationEvent(AutomationTrigger.CONTROLLER_DISCONNECTED, "Input device removed", System.currentTimeMillis()))
    }

    fun dispatch(context: Context, event: AutomationEvent): List<AutomationRule> {
        if (!SettingsStore.getBoolean(context, "automation.enabled", true)) return emptyList()
        val eng = ensureLoaded(context)
        val matched = eng.evaluate(event)
        matched.forEach { rule ->
            when (rule.action) {
                AutomationAction.RELEASE_INPUTS -> InputCoordinator.emergencyReleaseAll()
                AutomationAction.NOTIFY_USER -> postAlert(context.applicationContext, event)
                else -> Unit // Session lifecycle actions are executed by AndroidSessionManager.
            }
            val entry = AutomationLogEntry(event.timestampMs, rule.id, event.trigger, rule.action, event.payload ?: "Triggered")
            _history.value = (listOf(entry) + _history.value).take(30)
        }
        return matched
    }

    private fun postAlert(context: Context, event: AutomationEvent) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "AETHER Automation Alerts", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
        }
        val title = when (event.trigger) {
            AutomationTrigger.THERMAL_WARNING -> "AETHER Thermal Warning"
            AutomationTrigger.BATTERY_LOW -> "AETHER Low Battery Warning"
            else -> "AETHER Automation"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(event.payload ?: event.trigger.name)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(event.trigger.ordinal + 900, notification) }
    }
}
