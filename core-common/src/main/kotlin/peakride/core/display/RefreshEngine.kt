package peakride.core.display

enum class AdaptiveState { IDLE, RESPONSIVE, PERFORMANCE, SUSTAINED_PERFORMANCE, THERMAL_CONTROL, RECOVERY }

/** Refresh selection with hysteresis; never pick unsupported rates. */
object RefreshEngine {
    fun select(supportedRates: List<Float>, currentFps: Double?, targetFps: Double, batteryPct: Double?, thermalHot: Boolean, touchActive: Boolean, currentRate: Float?, minHoldMs: Long, lastSwitchMs: Long, nowMs: Long): Float? {
        val sorted = supportedRates.filter { it > 0f }.sorted()
        if (sorted.isEmpty()) return null // unsupported; cannot control
        // hysteresis: don't switch too often
        if (currentRate != null && lastSwitchMs != 0L && nowMs - lastSwitchMs < minHoldMs) return currentRate
        // pick the highest sustainable rate that doesn't waste power
        val fps = currentFps ?: targetFps
        val chosen = when {
            thermalHot -> sorted.first() // reduce display workload
            batteryPct != null && batteryPct < 0.15 -> sorted.minOrNull()!!
            touchActive -> sorted.last() // responsiveness
            fps >= targetFps - 1 -> smallestSufficient(sorted, targetFps)
            else -> smallestSufficient(sorted, fps.coerceAtLeast(30.0)).coerceAtLeast(sorted.first())
        }
        return chosen
    }
    private fun smallestSufficient(sorted: List<Float>, needFps: Double): Float {
        // choose lowest refresh >= needFps; else highest available
        return sorted.firstOrNull { it + 0.5f >= needFps } ?: sorted.last()
    }
}

object SmoothnessEngine {
    /** Sustainable score 0..100; frame pacing dominates over peak FPS. */
    fun score(stats: peakride.core.performance.FrameTimeStats, targetFps: Double): Int {
        if (stats.count == 0) return 0
        val fps = stats.averageFps ?: 0.0
        val fpsScore = (fps.coerceAtMost(targetFps) / targetFps * 100).coerceIn(0.0, 100.0)
        val low = stats.onePercentLowFps ?: 0.0
        val pacingScore = (low / targetFps * 100).coerceIn(0.0, 100.0)
        val stutterPenalty = (stats.stutters.toDouble() / stats.count * 100).coerceIn(0.0, 50.0)
        val variancePenalty = ((stats.frameVariance ?: 0.0) / 10.0).coerceIn(0.0, 30.0)
        val s = 0.45 * fpsScore + 0.45 * pacingScore - stutterPenalty - variancePenalty
        return s.coerceIn(0.0, 100.0).toInt()
    }
}
