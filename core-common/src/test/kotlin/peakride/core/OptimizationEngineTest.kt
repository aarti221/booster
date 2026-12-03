package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import peakride.core.performance.OptimizationEngine
import peakride.core.safety.OptimizationTransaction
import peakride.core.safety.SafetyGuard
import peakride.core.safety.TxState

class OptimizationEngineTest {

    @Test
    fun returnsNullWhenCandidateIsNotAllowlisted() {
        val engine = OptimizationEngine(
            capabilitySupported = { true },
            applyOptimization = { _tx -> true },
            fpsStableBefore = 50.0,
            fpsStableAfter = 60.0
        )
        assertNull(engine.run(candidates = listOf("cpu.boost")))
    }

    @Test
    fun appliesAndKeepsWhenCapabilitySupportedAndThermalStable() {
        var appliedTx: OptimizationTransaction? = null
        val engine = OptimizationEngine(
            capabilitySupported = { true },
            applyOptimization = { tx -> appliedTx = tx; true },
            rollbackOptimization = { _tx -> },
            fpsStableBefore = 50.0,
            fpsStableAfter = 60.0
        )
        val tx = engine.run(candidates = listOf("display.refresh"))!!
        assertEquals("display.refresh", tx.capabilityId)
        assertEquals(TxState.COMMITTED, tx.state)
        assertEquals(true, tx.improvedPerformance)
        assertEquals(true, appliedTx?.verified ?: false)
    }

    @Test
    fun rollsBackWhenThermalWorsened() {
        var rolledBack = false
        val engine = OptimizationEngine(
            capabilitySupported = { true },
            applyOptimization = { _tx -> true },
            rollbackOptimization = { _tx -> rolledBack = true },
            thermalWorsened = { _tx -> true },
            fpsStableBefore = 60.0,
            fpsStableAfter = 60.0
        )
        val tx = engine.run(candidates = listOf("display.refresh"))!!
        assertEquals(TxState.ROLLED_BACK, tx.state)
        assertEquals(true, rolledBack)
    }
}
