package peakride.android.benchmark

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import peakride.android.telemetry.AndroidTelemetryCollector
import peakride.core.benchmark.BenchmarkEngine
import peakride.core.benchmark.BenchmarkResult
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Runs real, bounded device calibration on Android:
 * - CPU math calibration
 * - Memory copy/bandwidth calibration
 * - App-private storage sequential write/read calibration
 * - Thermal delta tracking via AndroidTelemetryCollector
 */
class AndroidBenchmarkRunner(
    private val context: Context,
    private val telemetryCollector: AndroidTelemetryCollector
) {
    suspend fun runCalibration(
        recentFrameTimesMs: List<Float> = emptyList(),
        targetFps: Int = 60
    ): BenchmarkResult = withContext(Dispatchers.Default) {
        val startMs = System.currentTimeMillis()
        val startSnap = telemetryCollector.snapshot(context)
        val startTemp = startSnap.batteryTempC?.toFloat() ?: 0f

        val (cpuScore, _) = BenchmarkEngine.runCpuCalibration()
        val (memScore, _) = BenchmarkEngine.runMemoryCalibration()
        val storageScore = runStorageCalibration()

        val framePacingScore = if (recentFrameTimesMs.isNotEmpty()) {
            BenchmarkEngine.evaluateFramePacing(recentFrameTimesMs, targetFps)
        } else {
            // Neutral baseline when no active game frame samples exist
            75
        }

        val endSnap = telemetryCollector.snapshot(context)
        val peakTemp = max(startTemp, endSnap.batteryTempC?.toFloat() ?: 0f)
        val durationMs = max(1L, System.currentTimeMillis() - startMs)

        BenchmarkEngine.computeResult(
            cpuScore = cpuScore,
            memoryScore = memScore,
            storageScore = storageScore,
            framePacingScore = framePacingScore,
            startTempC = startTemp,
            peakTempC = peakTemp,
            durationMs = durationMs
        )
    }

    private fun runStorageCalibration(sizeBytes: Int = 1024 * 1024): Int {
        val file = File(context.cacheDir, "peakride_calib.tmp")
        return try {
            val data = ByteArray(64 * 1024) { (it % 127).toByte() }
            val startNs = System.nanoTime()
            file.outputStream().use { out ->
                repeat(sizeBytes / data.size) { out.write(data) }
                out.flush()
            }
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (input.read(buf) > 0) {
                    // read through
                }
            }
            val elapsedMs = max(1L, (System.nanoTime() - startNs) / 1_000_000L)
            min(100, max(15, (100.0 * (20.0 / (elapsedMs + 5.0))).toInt().coerceIn(15, 100)))
        } catch (_: Throwable) {
            50
        } finally {
            file.delete()
        }
    }
}
