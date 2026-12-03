package peakride.core

import peakride.core.benchmark.BenchmarkEngine
import kotlin.test.Test
import kotlin.test.assertTrue

class BenchmarkEngineTest {
    @Test
    fun `cpu and memory calibration return bounded scores`() {
        val (cpuScore, cpuMs) = BenchmarkEngine.runCpuCalibration(iterations = 50_000)
        val (memScore, memMs) = BenchmarkEngine.runMemoryCalibration(sizeBytes = 512 * 1024)
        assertTrue(cpuScore in 10..100, "CPU score out of range: $cpuScore")
        assertTrue(cpuMs >= 1L)
        assertTrue(memScore in 15..100, "Memory score out of range: $memScore")
        assertTrue(memMs >= 1L)
    }

    @Test
    fun `frame pacing penalizes spikes and jitter`() {
        val smooth = List(60) { 16.6f }
        val stuttery = List(60) { if (it % 10 == 0) 45f else 16.6f }
        val smoothScore = BenchmarkEngine.evaluateFramePacing(smooth, targetFps = 60)
        val stutteryScore = BenchmarkEngine.evaluateFramePacing(stuttery, targetFps = 60)
        assertTrue(smoothScore > stutteryScore, "Smooth ($smoothScore) should beat stuttery ($stutteryScore)")
        assertTrue(smoothScore >= 95)
    }

    @Test
    fun `computeResult reflects thermal delta`() {
        val cool = BenchmarkEngine.computeResult(
            cpuScore = 85,
            memoryScore = 80,
            storageScore = 75,
            framePacingScore = 90,
            startTempC = 32f,
            peakTempC = 34f,
            durationMs = 1500L
        )
        val hot = BenchmarkEngine.computeResult(
            cpuScore = 85,
            memoryScore = 80,
            storageScore = 75,
            framePacingScore = 90,
            startTempC = 35f,
            peakTempC = 46f,
            durationMs = 1500L
        )
        assertTrue(cool.thermalStabilityScore > hot.thermalStabilityScore)
        assertTrue(cool.overallScore > hot.overallScore)
    }
}
