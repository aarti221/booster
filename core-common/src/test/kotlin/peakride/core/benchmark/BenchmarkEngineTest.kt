package peakride.core.benchmark

import kotlin.test.Test
import kotlin.test.assertTrue

class BenchmarkEngineTest {
    @Test
    fun cpuAndMemoryCalibrationProduceBoundedScores() {
        val (cpuScore, cpuMs) = BenchmarkEngine.runCpuCalibration(50_000)
        val (memScore, memMs) = BenchmarkEngine.runMemoryCalibration(256 * 1024)
        assertTrue(cpuScore in 10..100, "cpuScore=$cpuScore")
        assertTrue(cpuMs >= 1L)
        assertTrue(memScore in 15..100, "memScore=$memScore")
        assertTrue(memMs >= 1L)
    }

    @Test
    fun framePacingPenalizesSpikesAndJitter() {
        val smooth = List(60) { 16.6f }
        val stuttery = List(50) { 16.6f } + List(10) { 45.0f }
        val smoothScore = BenchmarkEngine.evaluateFramePacing(smooth, 60)
        val stutterScore = BenchmarkEngine.evaluateFramePacing(stuttery, 60)
        assertTrue(smoothScore > stutterScore, "smooth=$smoothScore stutter=$stutterScore")
    }

    @Test
    fun computeResultCalculatesThermalAndSustainedScores() {
        val result = BenchmarkEngine.computeResult(
            cpuScore = 88,
            memoryScore = 82,
            storageScore = 76,
            framePacingScore = 90,
            startTempC = 32f,
            peakTempC = 35f,
            durationMs = 1200L
        )
        assertTrue(result.overallScore in 1..100)
        assertTrue(result.sustainedPerformanceScore in 1..100)
        assertTrue(result.thermalStabilityScore >= 70)
    }
}
