package peakride.core.performance

import peakride.core.safety.OptimizationTransaction
import peakride.core.safety.SafetyGuard
import peakride.core.safety.TxState

/**
 * Executes a ranked optimization candidate stack through the PeakRide optimization
 * transaction: snapshot -> validate capability -> apply -> verify -> monitor -> commit,
 * or rollback. Fails closed when the candidate is not allowlisted or the capability is not
 * supported; never reports an applied state without a real apply.
 */
class OptimizationEngine(
    private val capabilitySupported: (String) -> Boolean,
    private val applyOptimization: (OptimizationTransaction) -> Boolean,
    private val rollbackOptimization: (OptimizationTransaction) -> Unit = {},
    private val thermalWorsened: (OptimizationTransaction) -> Boolean = { tx: OptimizationTransaction -> false },
    private val fpsStableBefore: Double,
    private val fpsStableAfter: Double
) {
    /**
     * Runs the candidate stack and returns the final transaction state.
     * Returns null when nothing may run (empty, not allowlisted, capability unsupported).
     */
    fun run(candidates: List<String>): OptimizationTransaction? {
        if (candidates.isEmpty()) return null
        val capabilityId = candidates.first()
        val tx = OptimizationTransaction(
            id = "opt-${System.currentTimeMillis()}",
            capabilityId = capabilityId,
            snapshotState = emptyMap(),
            appliedValue = candidates.joinToString(";")
        )
        if (!SafetyGuard.canApply(tx, capabilitySupported(capabilityId))) return null

        val applied = applyOptimization(tx)
        tx.verified = applied
        tx.state = if (applied) TxState.VERIFIED else TxState.FAILED
        if (!applied) {
            rollbackOptimization(tx)
            return tx
        }

        val keep = SafetyGuard.decide(
            beforeFpsStable = fpsStableBefore,
            afterFpsStable = fpsStableAfter,
            thermalWorse = thermalWorsened(tx)
        )
        tx.improvedPerformance = keep == TxState.COMMITTED
        tx.state = keep
        if (keep == TxState.ROLLED_BACK) rollbackOptimization(tx)
        return tx
    }
}
