package peakride.core.benchmark

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Result of a PeakRide hardware & sustained-performance calibration run.
 * Never equates synthetic numbers directly with in-game FPS.
 */
data class BenchmarkResult(
    val timestampMs: Long,
    val cpuScore: Int,
    val memoryScore: Int,
    val storageScore: Int,
    val framePacingScore: Int,
    val thermalStabilityScore: Int,
    val sustainedPerformanceScore: Int,
    val smoothnessScore: Int,
    val overallScore: Int,
    val durationMs: Long,
    val peakTempCelsius: Float,
    val notes: String = ""
)

/**
 * Runs real, lightweight, bounded calibration workloads (CPU integer/float math,
 * memory allocation/copy bandwidth, and frame-pacing consistency) without
 * faking results or overheating the device.
 */
object BenchmarkEngine {

    fun runCpuCalibration(iterations: Int = 250_000): Pair<Int, Long> {
        val startNs = System.nanoTime()
        var acc = 1.0001
        var intAcc = 1L
        for (i in 1..iterations) {
            acc = (acc * 1.000001) + (i % 7) * 0.0001
            intAcc = (intAcc xor (i.toLong() * 2654435761L)) + 31L
        }
        val elapsedMs = max(1L, (System.nanoTime() - startNs) / 1_000_000L)
        // Prevent dead-code elimination
        if (acc < 0.0 && intAcc == 0L) return 0 to elapsedMs
        // Normalize: 50ms -> ~90, 200ms -> ~50, 10ms -> 100
        val score = min(100, max(10, (100.0 * (50.0 / (elapsedMs + 10.0))).toInt().coerceIn(15, 100)))
        return score to elapsedMs
    }

    fun runMemoryCalibration(sizeBytes: Int = 2 * 1024 * 1024): Pair<Int, Long> {
        val startNs = System.nanoTime()
        val count = sizeBytes / 4
        val src = IntArray(count) { it * 3 + 1 }
        val dst = IntArray(count)
        System.arraycopy(src, 0, dst, 0, count)
        var checksum = 0L
        var i = 0
        while (i < count) {
            checksum += dst[i]
            i += 64
        }
        val elapsedMs = max(1L, (System.nanoTime() - startNs) / 1_000_000L)
        if (checksum == Long.MIN_VALUE) return 0 to elapsedMs
        val score = min(100, max(15, (100.0 * (25.0 / (elapsedMs + 5.0))).toInt().coerceIn(15, 100)))
        return score to elapsedMs
    }

    fun evaluateFramePacing(frameTimesMs: List<Float>, targetFps: Int = 60): Int {
        if (frameTimesMs.isEmpty()) return 0
        val targetMs = 1000f / targetFps.coerceAtLeast(1)
        val avg = frameTimesMs.average().toFloat()
        val variance = frameTimesMs.map { (it - avg) * (it - avg) }.average()
        val stdDev = sqrt(variance).toFloat()
        val spikes = frameTimesMs.count { it > targetMs * 1.5f }
        val spikePenalty = (spikes.toFloat() / frameTimesMs.size) * 40f
        val jitterPenalty = (stdDev / targetMs) * 45f
        return (100f - spikePenalty - jitterPenalty).toInt().coerceIn(0, 100)
    }

    fun computeResult(
        cpuScore: Int,
        memoryScore: Int,
        storageScore: Int,
        framePacingScore: Int,
        startTempC: Float,
        peakTempC: Float,
        durationMs: Long,
        timestampMs: Long = System.currentTimeMillis()
    ): BenchmarkResult {
        val tempDelta = max(0f, peakTempC - startTempC)
        val thermalStabilityScore = (100f - (tempDelta * 8f) - max(0f, peakTempC - 42f) * 4f)
            .toInt()
            .coerceIn(0, 100)

        val sustainedPerformanceScore = ((cpuScore * 0.4f) + (memoryScore * 0.25f) + (thermalStabilityScore * 0.35f))
            .toInt()
            .coerceIn(0, 100)

        val smoothnessScore = ((framePacingScore * 0.7f) + (sustainedPerformanceScore * 0.3f))
            .toInt()
            .coerceIn(0, 100)

        val overallScore = (
            cpuScore * 0.25f +
            memoryScore * 0.20f +
            storageScore * 0.15f +
            framePacingScore * 0.20f +
            thermalStabilityScore * 0.20f
        ).toInt().coerceIn(0, 100)

        val notes = when {
            thermalStabilityScore < 55 -> "Thermal headroom is tight; sustained clocks may throttle."
            framePacingScore < 65 -> "Frame pacing variance detected; prioritize stable target FPS."
            else -> "Balanced sustained performance and thermal stability."
        }

        return BenchmarkResult(
            timestampMs = timestampMs,
            cpuScore = cpuScore,
            memoryScore = memoryScore,
            storageScore = storageScore,
            framePacingScore = framePacingScore,
            thermalStabilityScore = thermalStabilityScore,
            sustainedPerformanceScore = sustainedPerformanceScore,
            smoothnessScore = smoothnessScore,
            overallScore = overallScore,
            durationMs = durationMs,
            peakTempCelsius = peakTempC,
            notes = notes
        )
    }
}
