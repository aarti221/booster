package peakride.core.learning

/** Constrained learning: Game + Device + Conditions -> Optimization History. No random parameter changes. */
data class Conditions(val tempC: Double?, val batteryPct: Double?, val charging: Boolean?, val coolerAttached: Boolean = false, val refreshHz: Float? = null)
data class LearnedOutcome(val optimizationId: String, val game: String?, val device: String, val conditions: Conditions, val fpsStableAfter: Double, val kept: Boolean)

class LearningEngine {
    private val history = mutableListOf<LearnedOutcome>()
    fun record(o: LearnedOutcome) { history.add(o) }
    /** Best known kept optimizations for this game+device+similar conditions. */
    fun recommend(game: String?, device: String, tempC: Double?): List<String> =
        history.filter { it.kept && it.game == game && it.device == device }.sortedByDescending { it.fpsStableAfter }.map { it.optimizationId }.distinct()
    fun knownBad(game: String?, device: String): Set<String> = history.filter { !it.kept && it.game == game && it.device == device }.map { it.optimizationId }.toSet()
}
