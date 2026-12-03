package peakride.core.automation

enum class AutomationTrigger { GAME_LAUNCHED, GAME_EXITED, CONTROLLER_DISCONNECTED, THERMAL_WARNING, BATTERY_LOW }
enum class AutomationAction { LOAD_PROFILE, ACTIVATE_PANEL, INITIALIZE_KEYMAPPER, RELEASE_INPUTS, STOP_GAMING_SERVICES, NOTIFY_USER }
data class AutomationRule(val id: String, val trigger: AutomationTrigger, val action: AutomationAction, val enabled: Boolean = true) {
    init { require(id.isNotBlank() && id.length <= 80) }
}
data class AutomationEvent(val trigger: AutomationTrigger, val payload: String? = null, val timestampMs: Long)

/** Safe allow-listed rule engine. Rules contain enums and identifiers only, never shell/code. */
class AutomationEngine(rules: List<AutomationRule>) {
    private val rules = rules.associateBy { it.id }.toMutableMap()
    @Synchronized fun setEnabled(id: String, enabled: Boolean) { rules[id]?.let { rules[id] = it.copy(enabled = enabled) } }
    @Synchronized fun evaluate(event: AutomationEvent): List<AutomationRule> = rules.values.filter { it.enabled && it.trigger == event.trigger }
    @Synchronized fun all(): List<AutomationRule> = rules.values.toList()
}
