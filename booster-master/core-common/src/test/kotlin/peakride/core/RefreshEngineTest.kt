package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import peakride.core.display.RefreshEngine

class RefreshEngineTest {

    @Test
    fun returnsNullWhenNoRefreshRateIsSupported() {
        assertNull(
            RefreshEngine.select(
                supportedRates = emptyList(),
                currentFps = 60.0,
                targetFps = 60.0,
                batteryPct = 80.0,
                thermalHot = false,
                touchActive = false,
                currentRate = null,
                minHoldMs = 0L,
                lastSwitchMs = 0L,
                nowMs = 1000L
            )
        )
    }

    @Test
    fun picksLowestRefreshRateSufficientForTargetFps() {
        val rate = RefreshEngine.select(
            supportedRates = listOf(60f, 90f, 120f),
            currentFps = 60.0,
            targetFps = 60.0,
            batteryPct = 80.0,
            thermalHot = false,
            touchActive = false,
            currentRate = null,
            minHoldMs = 0L,
            lastSwitchMs = 0L,
            nowMs = 1000L
        )
        assertEquals(60f, rate)
    }
}
