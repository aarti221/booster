package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import peakride.core.adaptive.AdaptiveLoop
import peakride.core.adaptive.AdaptiveEngine
import peakride.core.performance.Bottleneck
import peakride.core.performance.BottleneckAssessment
import peakride.core.performance.OptimizationEngine

class AdaptiveLoopTest {

    @Test
    fun returnsDecisionWhenNoCandidateIsRequired() {
        val loop = AdaptiveLoop(
            optimizationEngine = OptimizationEngine(
                capabilitySupported = { false },
                applyOptimization = { _tx -> true },
                fpsStableBefore = 60.0,
                fpsStableAfter = 60.0
            ),
            thermalHot = false,
            batteryLow = false,
            gameForeground = true
        )
        val decision = loop.evaluate(
            assessment = BottleneckAssessment(bottleneck = Bottleneck.NO_SIGNIFICANT_BOTTLENECK, confidencePercent = 70, evidence = listOf("headroom")),
            capabilitySupported = { true }
        )
        assertEquals(Bottleneck.NO_SIGNIFICANT_BOTTLENECK, decision.bottleneck)
        assertTrue(decision.actions.isEmpty())
    }

    @Test
    fun runsOptimizationWhenCandidateIsSupported() {
        var ran = false
        val loop = AdaptiveLoop(
            optimizationEngine = OptimizationEngine(
                capabilitySupported = { _id -> true },
                applyOptimization = { _tx -> ran = true; true },
                fpsStableBefore = 50.0,
                fpsStableAfter = 60.0
            ),
            thermalHot = false,
            batteryLow = false,
            gameForeground = true
        )
        val decision = loop.evaluate(
            assessment = BottleneckAssessment(bottleneck = Bottleneck.GPU_BOUND, confidencePercent = 82, evidence = listOf("gpu high")),
            capabilitySupported = { true }
        )
        assertEquals(Bottleneck.GPU_BOUND, decision.bottleneck)
        assertEquals(true, ran)
    }
}
