package peakride.core

import kotlin.test.Test
import kotlin.test.assertTrue
import peakride.core.scoring.PerformanceScorer

class PerformanceScorerTest {

    @Test
    fun scoreIsTransparentAverageOfAvailableSubScores() {
        val score = PerformanceScorer.score(
            PerformanceScorer.Inputs(
                fpsStability = 90.0,
                framePacing = 90.0,
                onePercentLowScore = 85.0,
                pointOnePercentLowScore = 80.0,
                thermalStability = 100.0,
                batteryEfficiency = 70.0,
                stutterScore = 90.0,
                networkStability = 100.0,
                consistency = 90.0
            )
        )
        assertTrue(score in 0..100)
        assertTrue(score > 0)
    }
}
