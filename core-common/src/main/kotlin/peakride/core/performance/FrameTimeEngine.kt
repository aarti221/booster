package peakride.core.performance

/** FPS/frame-time statistics from a window of frame times (ms). Honest empties. */
data class FrameTimeStats(
    val count: Int,
    val averageFps: Double?, val medianFps: Double?, val minFps: Double?,
    val onePercentLowFps: Double?, val pointOnePercentLowFps: Double?,
    val averageFrameMs: Double?, val frameVariance: Double?,
    val spikes: Int, val stutters: Int, val timeBelowTargetFraction: Double?, val timeBelowTargetMs: Long
)

object FrameTimeEngine {
    fun compute(frameTimesMs: List<Double>, targetFps: Double = 60.0, frameBudgetMs: Double = 1000.0 / targetFps): FrameTimeStats {
        val clean = frameTimesMs.filter { it > 0.0 && it.isFinite() }
        if (clean.isEmpty()) return FrameTimeStats(0, null, null, null, null, null, null, null, 0, 0, null, 0)
        val fpsList = clean.map { 1000.0 / it }.sorted()
        val n = fpsList.size
        fun pct(p: Double): Double { val idx = ((n - 1) * p).toInt().coerceIn(0, n - 1); return fpsList[idx] }
        val avgMs = clean.average()
        val variance = clean.map { (it - avgMs) * (it - avgMs) }.average()
        val targetMs = frameBudgetMs
        // spike: frame much longer than budget
        val spikes = clean.count { it > targetMs * 1.5 }
        // stutter: frame longer than 2x budget (visible hitch)
        val stutters = clean.count { it > targetMs * 2.0 }
        val belowTargetCount = clean.count { it > targetMs }
        val timeBelowMs = clean.filter { it > targetMs }.sumOf { (it - targetMs) }.toLong()
        return FrameTimeStats(
            count = n,
            averageFps = fpsList.average(),
            medianFps = pct(0.5),
            minFps = fpsList.first(),
            // 1% low = worst 1% of frames averaged (approx via 1st percentile FPS)
            onePercentLowFps = pct(0.01),
            pointOnePercentLowFps = pct(0.001),
            averageFrameMs = avgMs,
            frameVariance = variance,
            spikes = spikes, stutters = stutters,
            timeBelowTargetFraction = belowTargetCount.toDouble() / n,
            timeBelowTargetMs = timeBelowMs
        )
    }
}
