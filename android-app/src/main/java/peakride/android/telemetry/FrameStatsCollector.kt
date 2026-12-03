package peakride.android.telemetry

import peakride.android.shizuku.ShizukuManager

/** Frame intervals parsed from Android's gfxinfo PROFILEDATA block or SurfaceFlinger latency table. */
data class FrameStats(
    val frameCount: Int,
    val medianFrameMs: Double?,
    val onePercentLowMs: Double?,
    val pointOnePercentLowMs: Double?,
    val stutterCount: Int?,
    val averageFps: Double?
)

object FrameStatsCollector {
    private val SAFE_PACKAGE = Regex("[A-Za-z0-9_.]+")

    // Sources that failed are not retried every second: each is a separate shell round trip.
    private val retryAt = mutableMapOf<String, Long>()
    private const val BACKOFF_MS = 20_000L

    private inline fun attempt(source: String, block: () -> FrameStats?): FrameStats? {
        val now = System.currentTimeMillis()
        if ((retryAt[source] ?: 0L) > now) return null
        val result = block()
        if (result == null) retryAt[source] = now + BACKOFF_MS else retryAt.remove(source)
        return result
    }

    fun collect(packageName: String?): FrameStats? {
        if (packageName.isNullOrBlank() || !SAFE_PACKAGE.matches(packageName)) return null
        // 1) gfxinfo only sees frames drawn by HWUI (normal UI). Games draw to their own surface.
        attempt("gfxinfo") {
            ShizukuManager.readFrameStats(packageName)?.takeIf { it.ok }?.let { parse(it.stdout) }
        }?.let { return it }
        // 2) SurfaceFlinger per-layer latency table (percentiles, stutter). Gone on some builds.
        attempt("latency") {
            ShizukuManager.readSurfaceLatency(packageName)?.takeIf { it.ok }?.let { parseSurfaceFlinger(it.stdout) }
        }?.let { return it }
        // 3) SurfaceFlinger TimeStats frame counter: average fps only. Not backed off, because its
        //    first call is always a warm-up and it is a single cheap call.
        return ShizukuManager.readSurfaceFps(packageName)?.takeIf { it.ok }?.let { parseFpsLine(it.stdout) }
    }

    fun parseFpsLine(output: String): FrameStats? {
        val fps = Regex("fps=([0-9.]+)").find(output)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
        if (fps <= 0.0 || fps > 1000.0) return null
        return FrameStats(
            frameCount = 0,
            medianFrameMs = 1000.0 / fps,
            onePercentLowMs = null,
            pointOnePercentLowMs = null,
            stutterCount = null,
            averageFps = fps
        )
    }

    /** Accepts AOSP/OEM header spellings: FrameCompleted, Frame Completed, Frame_Completed. */
    fun parse(output: String): FrameStats? {
        val lines = output.lineSequence().map { it.trim() }.toList()
        val start = lines.indexOfFirst { it.equals("---PROFILEDATA---", ignoreCase = true) }
        if (start < 0 || start + 1 >= lines.size) return null
        val header = splitCsv(lines[start + 1])
        fun norm(value: String) = value.filter { it.isLetterOrDigit() }.lowercase()
        val completedIndex = header.indexOfFirst { norm(it) in setOf("framecompleted", "completed", "framecompletion") }
        if (completedIndex < 0) return null

        val completed = mutableListOf<Long>()
        for (line in lines.drop(start + 2)) {
            if (line.equals("---PROFILEDATA---", ignoreCase = true)) break
            val cells = splitCsv(line)
            val value = cells.getOrNull(completedIndex)?.trim()?.toLongOrNull() ?: continue
            if (value > 0L && (completed.isEmpty() || value > completed.last())) completed += value
        }
        return fromTimestamps(completed)
    }

    /**
     * `dumpsys SurfaceFlinger --latency <layer>`: line 1 is the refresh period, then up to 127 rows
     * of "desiredPresent actualPresent frameReady" in ns. Unused rows hold Long.MAX_VALUE.
     */
    fun parseSurfaceFlinger(output: String): FrameStats? {
        val rows = output.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("LAYER=") }
            .toList()
        if (rows.size < 3) return null
        val presented = mutableListOf<Long>()
        for (row in rows.drop(1)) {
            val cells = row.split(Regex("\\s+"))
            if (cells.size < 3) continue
            val actual = cells[1].toLongOrNull() ?: continue
            if (actual <= 0L || actual == Long.MAX_VALUE) continue
            if (presented.isEmpty() || actual > presented.last()) presented += actual
        }
        return fromTimestamps(presented)
    }

    private fun fromTimestamps(completed: List<Long>): FrameStats? {
        if (completed.size < 2) return null
        val intervals = completed.zipWithNext { a, b -> (b - a) / 1_000_000.0 }
            .filter { it in 1.0..500.0 }
        if (intervals.isEmpty()) return null
        val sorted = intervals.sorted()
        fun percentile(p: Double): Double {
            // Low-FPS percentile: select the slowest p fraction of frame intervals.
            val index = (kotlin.math.ceil((1.0 - p) * sorted.size).toInt() - 1).coerceIn(0, sorted.lastIndex)
            return sorted[index]
        }
        val median = sorted[sorted.size / 2]
        return FrameStats(
            frameCount = intervals.size,
            medianFrameMs = median,
            onePercentLowMs = percentile(0.01),
            pointOnePercentLowMs = percentile(0.001),
            stutterCount = intervals.count { it > median * 2.0 },
            averageFps = 1000.0 / intervals.average()
        )
    }

    private fun splitCsv(line: String): List<String> = line.split(',').map { it.trim().trim('"') }
}
