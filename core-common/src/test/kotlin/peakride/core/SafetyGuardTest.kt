package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import peakride.core.safety.OptimizationTransaction
import peakride.core.safety.SafetyGuard
import peakride.core.safety.TxState

class SafetyGuardTest {

    @Test
    fun allowlistContainsOnlyKnownSafeCapabilities() {
        assertTrue(SafetyGuard.isAllowlisted("display.refresh"))
        assertTrue(SafetyGuard.isAllowlisted("gamemode"))
        assertTrue(SafetyGuard.isAllowlisted("process.priority"))
        assertFalse(SafetyGuard.isAllowlisted("cpu.boost"))
        assertFalse(SafetyGuard.isAllowlisted("thermal.disable"))
    }

    @Test
    fun canApplyRequiresCapabilitySupportAndAllowlist() {
        val tx = OptimizationTransaction(
            id = "t1",
            capabilityId = "display.refresh",
            snapshotState = mapOf("refresh" to "60")
        )
        assertFalse(SafetyGuard.canApply(tx, capabilitySupported = false))
        assertTrue(SafetyGuard.canApply(tx, capabilitySupported = true))

        val unsafe = tx.copy(capabilityId = "cpu.boost")
        assertFalse(SafetyGuard.canApply(unsafe, capabilitySupported = true))
    }

    @Test
    fun commitsWhenThermalStableAndPerformanceImproved() {
        val tx = OptimizationTransaction(id = "t2", capabilityId = "gamemode", snapshotState = emptyMap())
        assertEquals(TxState.COMMITTED, SafetyGuard.decide(beforeFpsStable = 55.0, afterFpsStable = 60.0, thermalWorse = false))
    }

    @Test
    fun rollsBackWhenThermalWorsenedOrPerformanceDidNotImprove() {
        assertEquals(TxState.ROLLED_BACK, SafetyGuard.decide(beforeFpsStable = 60.0, afterFpsStable = 60.0, thermalWorse = true))
        assertEquals(TxState.ROLLED_BACK, SafetyGuard.decide(beforeFpsStable = 60.0, afterFpsStable = 59.0, thermalWorse = false))
    }
}
