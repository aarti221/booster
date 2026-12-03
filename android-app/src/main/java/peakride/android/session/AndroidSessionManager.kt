package peakride.android.session

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import peakride.android.automation.AndroidAutomationCoordinator
import peakride.android.input.InputCoordinator
import peakride.android.overlay.PeakRideOverlayService
import peakride.android.profiles.AndroidProfilePersistence
import peakride.android.settings.SettingsStore
import peakride.core.automation.AutomationAction
import peakride.core.automation.AutomationEvent
import peakride.core.automation.AutomationTrigger
import peakride.core.games.GameProfile
import peakride.core.profiles.GameProfileDocument
import peakride.core.sessions.GameSessionState
import peakride.core.sessions.SessionCoordinator
import peakride.core.sessions.SessionResourceController
import peakride.core.telemetry.TelemetrySnapshot

/**
 * Coordinates the Android gaming session lifecycle using core SessionCoordinator.
 * Ensures profile loading, overlay activation, keymapper initialization, screen-off pause,
 * and guaranteed input/service cleanup on exit or interruption.
 */
object AndroidSessionManager {
    private var coordinator: SessionCoordinator? = null
    private var activeProfile: GameProfileDocument? = null
    private var receiverRegistered = false
    private var appContext: Context? = null

    private val _state = MutableStateFlow(GameSessionState.IDLE)
    val state: StateFlow<GameSessionState> = _state.asStateFlow()

    private val _activeGamePackage = MutableStateFlow<String?>(null)
    val activeGamePackage: StateFlow<String?> = _activeGamePackage.asStateFlow()

    private val _activeProfileName = MutableStateFlow<String?>(null)
    val activeProfileName: StateFlow<String?> = _activeProfileName.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    coordinator?.pause()
                    _state.value = coordinator?.state() ?: GameSessionState.IDLE
                }
                Intent.ACTION_USER_PRESENT -> {
                    if (coordinator?.state() == GameSessionState.PAUSED) {
                        coordinator?.resume()
                        _state.value = coordinator?.state() ?: GameSessionState.IDLE
                    }
                }
            }
        }
    }

    @Synchronized
    fun ensureInitialized(context: Context): SessionCoordinator {
        val app = context.applicationContext
        appContext = app
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            runCatching {
                ContextCompat.registerReceiver(app, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                receiverRegistered = true
            }
        }
        return coordinator ?: SessionCoordinator(object : SessionResourceController {
            override fun loadProfile(gamePackage: String) {
                val repo = AndroidProfilePersistence(app)
                val existing = repo.findForPackage(gamePackage)
                activeProfile = existing
                _activeProfileName.value = existing?.profileName ?: "Default"
                existing?.let { doc ->
                    SettingsStore.setString(app, "overlay.panelEdge", doc.panelEdge)
                    SettingsStore.setString(app, "overlay.opacity", doc.overlayOpacity.toString())
                }
            }

            override fun startMonitoring() {
                SettingsStore.setBoolean(app, "session.monitoringActive", true)
            }

            override fun startOverlay() {
                if (Settings.canDrawOverlays(app) && !PeakRideOverlayService.isRunning) {
                    ContextCompat.startForegroundService(app, Intent(app, PeakRideOverlayService::class.java))
                }
            }

            override fun startKeymapper() {
                val doc = activeProfile
                InputCoordinator.ensureInitialized(app, doc?.backendId ?: "native")
                InputCoordinator.loadMappings(doc?.mappings ?: emptyList())
            }

            override fun releaseInputs() {
                InputCoordinator.emergencyReleaseAll()
            }

            override fun stopOverlay() {
                if (SettingsStore.getBoolean(app, "overlay.autoStopOnExit", true) && PeakRideOverlayService.isRunning) {
                    app.stopService(Intent(app, PeakRideOverlayService::class.java))
                }
            }

            override fun stopMonitoring() {
                SettingsStore.setBoolean(app, "session.monitoringActive", false)
            }

            override fun stopKeymapper() {
                InputCoordinator.emergencyReleaseAll()
            }
        }).also { coordinator = it }
    }

    @Synchronized
    fun onGameTick(context: Context, game: GameProfile?, telemetry: TelemetrySnapshot) {
        val app = context.applicationContext
        val coord = ensureInitialized(app)
        AndroidAutomationCoordinator.evaluateTelemetry(app, telemetry)
        if (game != null) {
            if (coord.activePackage() != game.packageOrExecutable) {
                val rules = AndroidAutomationCoordinator.dispatch(
                    app,
                    AutomationEvent(AutomationTrigger.GAME_LAUNCHED, game.packageOrExecutable, System.currentTimeMillis())
                )
                val profileDoc = AndroidProfilePersistence(app).findForPackage(game.packageOrExecutable)
                val overlayEnabled = (profileDoc?.overlayEnabled ?: SettingsStore.getBoolean(app, "overlay.overlay", true)) &&
                    rules.any { it.action == AutomationAction.ACTIVATE_PANEL }
                val monitoringEnabled = profileDoc?.monitoringEnabled ?: true
                val keymapperEnabled = (profileDoc?.keymapperEnabled ?: SettingsStore.getBoolean(app, "keymapper.enabled", false)) ||
                    rules.any { it.action == AutomationAction.INITIALIZE_KEYMAPPER }
                runCatching {
                    coord.onGameDetected(
                        gamePackage = game.packageOrExecutable,
                        overlay = overlayEnabled,
                        monitoring = monitoringEnabled,
                        keymapper = keymapperEnabled
                    )
                    _lastError.value = null
                }.onFailure { err ->
                    _lastError.value = err.message ?: err::class.java.simpleName
                }
                _activeGamePackage.value = coord.activePackage()
                _state.value = coord.state()
            }
        } else if (coord.state() != GameSessionState.IDLE) {
            val rules = AndroidAutomationCoordinator.dispatch(
                app,
                AutomationEvent(AutomationTrigger.GAME_EXITED, coord.activePackage(), System.currentTimeMillis())
            )
            if (rules.any { it.action == AutomationAction.STOP_GAMING_SERVICES } || rules.isEmpty()) {
                coord.stop()
            } else {
                InputCoordinator.emergencyReleaseAll()
            }
            activeProfile = null
            _activeGamePackage.value = null
            _activeProfileName.value = null
            _state.value = coord.state()
        }
    }

    @Synchronized
    fun stopSession() {
        coordinator?.stop()
        activeProfile = null
        _activeGamePackage.value = null
        _activeProfileName.value = null
        _state.value = coordinator?.state() ?: GameSessionState.IDLE
    }

    fun currentProfile(): GameProfileDocument? = activeProfile
}
