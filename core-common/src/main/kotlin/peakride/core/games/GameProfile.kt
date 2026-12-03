package peakride.core.games

import peakride.core.performance.Bottleneck

/** Game profile + detection. Unknown stays null; no invented stats. */
data class GameProfile(
    val name: String, val packageOrExecutable: String, val targetFps: Int = 60, val preferredRefreshHz: Float? = null,
    val averageFps: Double? = null, val medianFps: Double? = null, val onePercentLow: Double? = null, val pointOnePercentLow: Double? = null,
    val thermalBehavior: String = "unknown", val primaryBottleneck: Bottleneck? = null, val networkBehavior: String = "unknown",
    val successfulOptimizations: List<String> = emptyList(), val failedOptimizations: List<String> = emptyList(), val score: Int? = null
)

/** Platform backends implement this; graceful when permissions unavailable. */
interface GameDetector {
    fun currentForegroundGame(): GameProfile?   // null = none/unknown; never fabricate
    fun installedGames(): List<GameProfile>     // empty if cannot read; honest
}
