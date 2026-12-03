package peakride.core.safety

/** Every optimization is a transaction. */
sealed class TxState { object SNAPSHOT : TxState(); object APPLIED : TxState(); object VERIFIED : TxState(); object MONITORING : TxState(); object COMMITTED : TxState(); object ROLLED_BACK : TxState(); object FAILED : TxState() }

data class OptimizationTransaction(
    val id: String,
    val capabilityId: String,
    val snapshotState: Map<String, String>,
    val appliedValue: String? = null,
    var state: TxState = TxState.SNAPSHOT,
    var verified: Boolean = false,
    var improvedPerformance: Boolean? = null,
    val reversible: Boolean = true
)

object SafetyGuard {
    /** Only allowlisted capabilities may be applied; no arbitrary shell input. */
    val ALLOWLIST = setOf("display.refresh", "gamemode", "process.priority", "background.trim", "power.plan", "appstandby", "notification.batching")
    fun isAllowlisted(capabilityId: String): Boolean = capabilityId in ALLOWLIST
    fun canApply(tx: OptimizationTransaction, capabilitySupported: Boolean): Boolean = capabilitySupported && isAllowlisted(tx.capabilityId)
    /** Decide keep vs rollback from measured result. */
    fun decide(beforeFpsStable: Double, afterFpsStable: Double, thermalWorse: Boolean): TxState =
        if (!thermalWorse && afterFpsStable + 0.5 >= beforeFpsStable) TxState.COMMITTED else TxState.ROLLED_BACK
}

/** Watchdog restores safe state on instability. */
class Watchdog(private val onRollback: (OptimizationTransaction) -> Unit) {
    fun observe(tx: OptimizationTransaction, stable: Boolean) { if (!stable) { tx.state = TxState.ROLLED_BACK; onRollback(tx) } }
}
