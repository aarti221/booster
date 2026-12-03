package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import peakride.core.performance.FrameTimeEngine

class FrameTimeEngineTest {

    @Test
    fun computesStatsFromRealFrameTimes() {
        val stats = FrameTimeEngine.compute(frameTimesMs = listOf(16.6, 16.6, 45.0, 16.6), targetFps = 60.0)
        assertEquals(4, stats.count)
        assertNotNull(stats.averageFps)
        assertEquals(1, stats.spikes)
        assertEquals(1, stats.stutters)
    }

    @Test
    fun emptyWindowReturnsHonestEmptyStats() {
        val stats = FrameTimeEngine.compute(frameTimesMs = emptyList())
        assertEquals(0, stats.count)
        assertNull(stats.averageFps)
    }
}
