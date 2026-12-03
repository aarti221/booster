package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import peakride.core.performance.Bottleneck
import peakride.core.performance.BottleneckAnalyzer
import peakride.core.telemetry.TelemetrySnapshot

class BottleneckEvidenceTest {
    @Test
    fun thermalEvidenceShowsRealTemperatureNotATemplate() {
        val r = BottleneckAnalyzer.analyze(TelemetrySnapshot(cpuTempC = 47.0))
        assertEquals(Bottleneck.THERMAL_BOUND, r.bottleneck)
        val text = r.evidence.joinToString()
        assertFalse(text.contains("$"), "evidence must not contain a literal template: $text")
        assertTrue(text.contains("47"), text)
    }

    @Test
    fun gpuBoundEvidenceShowsPercentages() {
        val r = BottleneckAnalyzer.analyze(TelemetrySnapshot(gpuUtilPercent = 92.0, cpuUtilPercent = 40.0, fps = 30.0))
        assertEquals(Bottleneck.GPU_BOUND, r.bottleneck)
        assertFalse(r.evidence.joinToString().contains("$"))
    }
}
