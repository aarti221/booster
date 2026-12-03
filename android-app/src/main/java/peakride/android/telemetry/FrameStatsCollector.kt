package peakride.android.telemetry

import peakride.android.shizuku.ShizukuManager

/** Real frame statistics parsed from `dumpsys gfxinfo <package> framestats`. */
data class FrameStats(
    val frameCount: Int,
    val medianFrameMs: Double?,
    val onePercentLowMs: Double?,
    val pointOnePercentLowMs: Double?,
    val stutterCount: Int?,
    val averageFps: Double?
)

/**
 * Reads frame data through Shizuku's shell identity. Without Shizuku this is unavailable —
 * we never substitute an estimate or a synthetic number.
 */
object FrameStatsCollector {
    private val SAFE_PACKAGE = Regex("[A-Za-z0-9_.]+")

    fun collect(packageName: String?): FrameStats? {
        if (packageName.isNullOrBlank() || !SAFE_PACKAGE.matches(packageName)) return null
        val result = ShizukuManager.readFrameStats(packageName) ?: return null
        if (!result.ok) return null
        return parse(result.stdout)
    }

    /** Parse the ---PROFILEDATA--- CSV block. Visible for testing with captured output. */
    fun parse(output: String): FrameStats? {
        val lines = output.lineSequence().map { it.trim() }.toList()
        val start = lines.indexOfFirst { it == "---PROFILEDATA---" }
        if (start < 0 || start + 2 >= lines.size) return null
        val header = lines[start + 1].split(",").map { it.trim() }
        val completedIndex = header.indexOfFirst { it.contains("Frame Completed", ignoreCase = true) }
        if (completedIndex < 0) return null

        val completed = mutableListOf<Long>()
        var i = start + 2
        while (i < lines.size && lines[i] != "---PROFILEDATA---") {
            val cells = lines[i].split(",")
            if (cells.size > completedIndex) {
                val raw = cells[completedIndex].trim()
                raw.toLongOrNull()?.let { completed += it }
            }
            i++
        }
        if (completed.size < 2) return null

        val frameTimes = mutableListOf<Double>()
        for (j in 1 until completed.size) {
            val deltaMs = (completed[j] - completed[j - 1]) / 1_000_000.0
            // Drop background gaps and nonsensical values; keep real frame intervals only.
            if (deltaMs in 1.0..500.0) frameTimes += deltaMs
        }
        if (frameTimes.isEmpty()) return null

        val descending = frameTimes.sortedByDescending { it }
        fun percentile(fraction: Double): Double =
            descending[(descending.size * fraction).toInt().coerceIn(0, descending.size - 1)]

        val median = percentile(0.5)
        return FrameStats(
            frameCount = frameTimes.size,
            medianFrameMs = median,
            onePercentLowMs = percentile(0.01),
            pointOnePercentLowMs = percentile(0.001),
            stutterCount = frameTimes.count { it > median * 2.0 },
            averageFps = if (frameTimes.isNotEmpty()) 1000.0 / frameTimes.average() else null
        )
    }
}
