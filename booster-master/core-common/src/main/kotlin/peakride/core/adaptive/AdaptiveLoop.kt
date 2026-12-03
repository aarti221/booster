package peakride.core.adaptive

import peakride.core.learning.Conditions
import peakride.core.learning.LearningEngine
import peakride.core.learning.LearnedOutcome
import peakride.core.performance.BottleneckAssessment
import peakride.core.performance.OptimizationEngine
import peakride.core.safety.OptimizationTransaction
import peakride.core.safety.TxState

/**
 * Adaptive loop: decide -> optimize -> measure -> keep/rollback -> learn.
 *
 * The platform backend supplies the actual optimization apply/rollback hooks (through
 * OptimizationEngine); this loop owns decision ordering, transaction execution, keep/rollback
 * outcome handling and learning recording.
 */
class AdaptiveLoop(
    private val optimizationEngine: OptimizationEngine,
    private val learning: LearningEngine? = null,
    private val thermalHot: Boolean,
    private val batteryLow: Boolean,
    private val gameForeground: Boolean,
    private val fpsStableAfter: Double = 0.0
) {
    fun evaluate(assessment: BottleneckAssessment, capabilitySupported: (String) -> Boolean): AdaptiveEngine.Decision {
        val decision = AdaptiveEngine.decide(
            assessment = assessment,
            thermalHot = thermalHot,
            batteryLow = batteryLow,
            gameForeground = gameForeground,
            capabilitySupported = capabilitySupported
        )
        if (decision.actions.isEmpty()) return decision
        val tx = optimizationEngine.run(candidates = decision.actions)
        tx?.let { transaction ->
            learning?.record(
                LearnedOutcome(
                    optimizationId = transaction.capabilityId,
                    game = null,
                    device = "unknown",
                    conditions = Conditions(tempC = null, batteryPct = null, charging = null),
                    fpsStableAfter = fpsStableAfter,
                    kept = transaction.state == TxState.COMMITTED
                )
            )
        }
        // Platform backends own measurement after apply; the loop records the outcome via
        // the transaction state (COMMITTED / ROLLED_BACK / FAILED).
        return decision
    }
}
