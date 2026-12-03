package peakride.android.telemetry

import peakride.android.shizuku.ShizukuManager

/** Frame intervals parsed from Android's gfxinfo PROFILEDATA block. */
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

    fun collect(packageName: String?): FrameStats? {
        if (packageName.isNullOrBlank() || !SAFE_PACKAGE.matches(packageName)) return null
        val result = ShizukuManager.readFrameStats(packageName) ?: return null
        if (!result.ok) return null
        return parse(result.stdout)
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
