package peakride.core.report

data class SessionReport(
    val durationMs: Long, val gameName: String?, val averageFps: Double?, val medianFps: Double?, val minFps: Double?,
    val onePercentLow: Double?, val pointOnePercentLow: Double?, val frameTimeStability: Double?, val majorDrops: Int, val stutterCount: Int,
    val timeBelowTargetMs: Long, val peakTempC: Double?, val avgTempC: Double?, val batteryConsumedPercent: Double?,
    val networkQuality: String, val primaryBottleneck: String, val confidencePercent: Int,
    val optimizationActions: List<String>, val successfulActions: List<String>, val rolledBackActions: List<String>, val performanceScore: Int,
    /** False when no frame-time measurement existed for this session; frame fields are then
     *  null/zero and the score is 0 (unscored) rather than a guessed number. */
    val frameDataAvailable: Boolean = false,
    val gamePackage: String? = null,
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val cpuHistory: List<Double> = emptyList(),
    val ramHistory: List<Double> = emptyList(),
    val thermalHistory: List<Double> = emptyList(),
    val recordingUsed: Boolean = false
)
