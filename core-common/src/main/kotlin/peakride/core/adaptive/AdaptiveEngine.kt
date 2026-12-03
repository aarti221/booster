package peakride.core.adaptive

/** Adaptive operating states (internal, not fake user modes). */
enum class OperatingState { IDLE, RESPONSIVE, PERFORMANCE, SUSTAINED_PERFORMANCE, THERMAL_CONTROL, RECOVERY }

/** Central adaptive decision. Measure->Analyze->Detect->Candidates->Safe->Rank->Apply->Measure->Keep/Rollback->Learn. */
object AdaptiveEngine {
    data class Decision(val state: OperatingState, val bottleneck: peakride.core.performance.Bottleneck, val actions: List<String>, val note: String)

    fun decide(assessment: peakride.core.performance.BottleneckAssessment, thermalHot: Boolean, batteryLow: Boolean, gameForeground: Boolean, capabilitySupported: (String) -> Boolean): Decision {
        val state = when {
            thermalHot -> OperatingState.THERMAL_CONTROL
            !gameForeground -> OperatingState.IDLE
            batteryLow -> OperatingState.SUSTAINED_PERFORMANCE
            assessment.bottleneck == peakride.core.performance.Bottleneck.NO_SIGNIFICANT_BOTTLENECK -> OperatingState.RESPONSIVE
            else -> OperatingState.PERFORMANCE
        }
        val actions = mutableListOf<String>()
        fun add(id: String, cond: Boolean) { if (cond && capabilitySupported(id)) actions.add(id) }
        // Prefer platform game-mode controls when a verified elevated backend exposes them.
        val hasBottleneck = assessment.bottleneck != peakride.core.performance.Bottleneck.NO_SIGNIFICANT_BOTTLENECK
        add("gamemode", gameForeground && !thermalHot && hasBottleneck)
        add("appstandby", gameForeground && !thermalHot && hasBottleneck)
        when (assessment.bottleneck) {
            // IDs are capability IDs, not invented operation names. Controllers still must
            // validate and verify any selected action before applying it.
            peakride.core.performance.Bottleneck.GPU_BOUND -> add("display.refresh", !thermalHot)
            peakride.core.performance.Bottleneck.CPU_BOUND -> add("process.priority", true)
            peakride.core.performance.Bottleneck.THERMAL_BOUND -> add("display.refresh", true)
            else -> {}
        }
        if (thermalHot) { actions.clear(); add("display.refresh", true) }
        return Decision(state, assessment.bottleneck, actions, "candidate capabilities only; an operation must be separately validated and verified before application")
    }
}
