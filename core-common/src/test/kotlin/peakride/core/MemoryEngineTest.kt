package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import peakride.core.memory.MemoryEngine
import peakride.core.memory.MemoryPressure

class MemoryEngineTest {

    @Test
    fun pressureComputesPercentOfPhysicalMemory() {
        val p: MemoryPressure = MemoryEngine.pressure(used = 8L * 1024 * 1024 * 1024, total = 16L * 1024 * 1024 * 1024)!!
        assertEquals(50, p.pressurePercent)
    }

    @Test
    fun pressureIsNullWhenTotalsUnknown() {
        assertNull(MemoryEngine.pressure(used = null, total = 1024L))
    }

    @Test
    fun reclaimOnlyAboveThresholdAndOnlyWithGameForeground() {
        val p = MemoryEngine.pressure(used = 15L * 1024 * 1024 * 1024, total = 16L * 1024 * 1024 * 1024)!!
        assertEquals(true, MemoryEngine.shouldReclaim(pressure = p, gameForeground = true))
        assertEquals(false, MemoryEngine.shouldReclaim(pressure = p, gameForeground = false))
    }
}
