package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import peakride.core.learning.Conditions
import peakride.core.learning.LearnedOutcome
import peakride.core.learning.LearningEngine

class LearningEngineTest {

    @Test
    fun recommendsOnlyKeptOptimizationsForSameGameAndDevice() {
        val engine = LearningEngine()
        engine.record(
            LearnedOutcome(
                optimizationId = "opt1",
                game = "Free Fire",
                device = "dev",
                conditions = Conditions(tempC = 40.0, batteryPct = 80.0, charging = true),
                fpsStableAfter = 60.0,
                kept = true
            )
        )
        assertEquals(listOf("opt1"), engine.recommend(game = "Free Fire", device = "dev", tempC = 41.0))
        assertEquals(emptySet(), engine.knownBad(game = "Free Fire", device = "dev"))
    }
}
