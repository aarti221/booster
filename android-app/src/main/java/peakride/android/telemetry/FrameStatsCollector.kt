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

    /** Accepts AOSP/OEM header spellings and harmless text between PROFILEDATA and its header. */
    fun parse(output: String): FrameStats? {
        val lines = output.lineSequence().map { it.trim() }.toList()
        val start = lines.indexOfFirst { it.equals("---PROFILEDATA---", ignoreCase = true) }
        if (start < 0) return null
        fun norm(value: String) = value.filter { it.isLetterOrDigit() }.lowercase()
        var headerIndex = -1
        var completedIndex = -1
        val searchEnd = minOf(lines.size, start + 12)
        for (i in (start + 1) until searchEnd) {
            val header = splitCsv(lines[i])
            val idx = header.indexOfFirst { norm(it) in setOf("framecompleted", "completed", "framecompletion", "framecompletiontime") }
            if (idx >= 0) { headerIndex = i; completedIndex = idx; break }
        }
        if (headerIndex < 0) return null

        val completed = mutableListOf<Long>()
        for (line in lines.drop(headerIndex + 1)) {
            if (line.equals("---PROFILEDATA---", ignoreCase = true)) break
            if (line.isBlank() || line.startsWith("---")) continue
            val cells = splitCsv(line)
            val value = cells.getOrNull(completedIndex)?.trim()?.toLongOrNull() ?: continue
            if (value > 0L && (completed.isEmpty() || value > completed.last())) completed += value
        }
        if (completed.size < 2) return null

        // FrameCompleted is a monotonic nanosecond timestamp in Android gfxinfo framestats.
        val intervals = completed.zipWithNext { a, b -> (b - a) / 1_000_000.0 }
            .filter { it in 1.0..500.0 }
        if (intervals.isEmpty()) return null
        val sorted = intervals.sorted()
        fun lowPercentile(p: Double): Double {
            val index = (kotlin.math.ceil((1.0 - p) * sorted.size).toInt() - 1)
                .coerceIn(0, sorted.lastIndex)
            return sorted[index]
        }
        val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2]
            else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        return FrameStats(
            frameCount = intervals.size,
            medianFrameMs = median,
            onePercentLowMs = lowPercentile(0.01),
            pointOnePercentLowMs = lowPercentile(0.001),
            stutterCount = intervals.count { it > median * 2.0 },
            averageFps = 1000.0 / intervals.average()
        )
    }

    private fun splitCsv(line: String): List<String> = line.split(',').map { it.trim().trim('"') }
}
