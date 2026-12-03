package peakride.android.session

import android.content.Context
import peakride.core.games.GameProfile
import peakride.core.performance.BottleneckAnalyzer
import peakride.core.report.SessionReport
import peakride.core.telemetry.TelemetrySnapshot

/**
 * Records a real gaming session: starts when a game reaches the foreground, samples telemetry
 * once per tick, and finishes when the game leaves the foreground.
 *
 * Frame-time metrics stay null (this build cannot observe another app's frames without root),
 * so the resulting report is marked frameDataAvailable = false and is never given a guessed score.
 */
object SessionRecorder {

    private var startMs = 0L
    private var gameName: String? = null
    private var startBatteryPercent: Double? = null
    private val tempsC = mutableListOf<Double>()
    private val cpuUtil = mutableListOf<Double>()
    private var lastSnapshot: TelemetrySnapshot = TelemetrySnapshot()
    private var sampleCount = 0

    val isRecording: Boolean get() = startMs > 0L

    fun onSample(context: Context, game: GameProfile?, snapshot: TelemetrySnapshot) {
        if (game != null) {
            if (!isRecording) {
                begin(game.name, snapshot)
            } else if (game.name != gameName) {
                // Foreground title changed: close the previous session and start a new one.
                finish(context)
                begin(game.name, snapshot)
                return
            }
            record(snapshot)
        } else if (isRecording) {
            finish(context)
        }
    }

    private fun begin(name: String, snapshot: TelemetrySnapshot) {
        startMs = System.currentTimeMillis()
        gameName = name
        startBatteryPercent = snapshot.batteryPercent
        tempsC.clear()
        cpuUtil.clear()
        sampleCount = 0
        lastSnapshot = snapshot
    }

    private fun record(snapshot: TelemetrySnapshot) {
        lastSnapshot = snapshot
        sampleCount++
        snapshot.batteryTempC?.let { tempsC += it }
        snapshot.cpuTempC?.let { tempsC += it }
        snapshot.cpuUtilPercent?.let { cpuUtil += it }
    }

    private fun finish(context: Context) {
        val durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        val report = buildReport(durationMs)
        // A session shorter than one sample carries no signal; store nothing rather than noise.
        if (sampleCount > 0) {
            SessionStore.append(context, report)
        }
        reset()
    }

    private fun buildReport(durationMs: Long): SessionReport {
        val assessment = BottleneckAnalyzer.analyze(lastSnapshot)
        val endBattery = lastSnapshot.batteryPercent
        val consumed = if (startBatteryPercent != null && endBattery != null) {
            (startBatteryPercent!! - endBattery).coerceAtLeast(0.0)
        } else null

        return SessionReport(
            durationMs = durationMs,
            gameName = gameName,
            averageFps = null,
            medianFps = null,
            minFps = null,
            onePercentLow = null,
            pointOnePercentLow = null,
            frameTimeStability = null,
            majorDrops = 0,
            stutterCount = 0,
            timeBelowTargetMs = 0L,
            peakTempC = tempsC.maxOrNull(),
            avgTempC = if (tempsC.isEmpty()) null else tempsC.average(),
            batteryConsumedPercent = consumed,
            networkQuality = "unavailable",
            primaryBottleneck = assessment.bottleneck.name,
            confidencePercent = assessment.confidencePercent,
            optimizationActions = emptyList(),
            successfulActions = emptyList(),
            rolledBackActions = emptyList(),
            performanceScore = 0,
            frameDataAvailable = false
        )
    }

    private fun reset() {
        startMs = 0L
        gameName = null
        startBatteryPercent = null
        tempsC.clear()
        cpuUtil.clear()
        sampleCount = 0
        lastSnapshot = TelemetrySnapshot()
    }
}
