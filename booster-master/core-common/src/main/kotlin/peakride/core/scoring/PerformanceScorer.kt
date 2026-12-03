package peakride.core.scoring

/** Transparent score; never based solely on peak FPS. Null fields are skipped honestly. */
object PerformanceScorer {
    data class Inputs(
        val fpsStability: Double?, val framePacing: Double?, val onePercentLowScore: Double?, val pointOnePercentLowScore: Double?,
        val thermalStability: Double?, val batteryEfficiency: Double?, val stutterScore: Double?, val networkStability: Double?, val consistency: Double?
    )
    fun score(i: Inputs): Int {
        val parts = listOfNotNull(i.fpsStability, i.framePacing, i.onePercentLowScore, i.pointOnePercentLowScore, i.thermalStability, i.batteryEfficiency, i.stutterScore, i.networkStability, i.consistency)
        if (parts.isEmpty()) return 0
        return parts.average().coerceIn(0.0, 100.0).toInt()
    }
}
