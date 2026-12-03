package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import peakride.core.scoring.PerformanceScorer
import peakride.core.uiquality.QualityTier
import peakride.core.uiquality.VisualQualityEngine

class VisualQualityEngineTest {

    @Test
    fun budgetReducesEffectsUnderThermalPressureAndGameLoad() {
        val hot = VisualQualityEngine.budget(
            tier = QualityTier.HIGH,
            uiFps = 60f,
            thermalHot = true,
            gameActive = true,
            batteryLow = false,
            reducedMotion = false,
            reducedTransparency = false
        )
        assertEquals(0.25f, hot.particleDensity)
    }

    @Test
    fun budgetKeepsNormalEffectsWhenIdleAndCool() {
        val normal = VisualQualityEngine.budget(
            tier = QualityTier.HIGH,
            uiFps = 60f,
            thermalHot = false,
            gameActive = false,
            batteryLow = false,
            reducedMotion = false,
            reducedTransparency = false
        )
        assertEquals(1.0f, normal.particleDensity)
    }
}
