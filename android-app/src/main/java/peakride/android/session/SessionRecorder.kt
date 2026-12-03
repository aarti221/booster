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
    private var gamePackage: String? = null
    private var startBatteryPercent: Double? = null
    private val tempsC = mutableListOf<Double>()
    private val cpuUtil = mutableListOf<Double>()
    private val ramPercent = mutableListOf<Double>()
    private var lastSnapshot: TelemetrySnapshot = TelemetrySnapshot()
    private var sampleCount = 0
    private var recordingUsed = false

    val isRecording: Boolean get() = startMs > 0L

    fun markScreenRecordingUsed() {
        if (isRecording) recordingUsed = true
    }

    fun onSample(context: Context, game: GameProfile?, snapshot: TelemetrySnapshot) {
        if (game != null) {
            if (!isRecording) {
                begin(game.name, game.packageOrExecutable, snapshot)
            } else if (game.name != gameName) {
                // Foreground title changed: close the previous session and start a new one.
                finish(context)
                begin(game.name, game.packageOrExecutable, snapshot)
                return
            }
            record(snapshot)
        } else if (isRecording) {
            finish(context)
        }
    }

    private fun begin(name: String, pkg: String, snapshot: TelemetrySnapshot) {
        startMs = System.currentTimeMillis()
        gameName = name
        gamePackage = pkg
        startBatteryPercent = snapshot.batteryPercent
        tempsC.clear()
        cpuUtil.clear()
        ramPercent.clear()
        sampleCount = 0
        recordingUsed = false
        lastSnapshot = snapshot
    }

    private fun record(snapshot: TelemetrySnapshot) {
        lastSnapshot = snapshot
        sampleCount++
        snapshot.batteryTempC?.let { tempsC += it }
        snapshot.cpuTempC?.let { tempsC += it }
        snapshot.cpuUtilPercent?.let { cpuUtil += it }
        if (snapshot.ramUsedBytes != null && snapshot.ramTotalBytes != null && snapshot.ramTotalBytes!! > 0L) {
            ramPercent += (snapshot.ramUsedBytes!! * 100.0 / snapshot.ramTotalBytes!!)
        }
    }

    private fun finish(context: Context) {
        val endMs = System.currentTimeMillis()
        val durationMs = (endMs - startMs).coerceAtLeast(0L)
        val report = buildReport(durationMs, endMs)
        // A session shorter than one sample carries no signal; store nothing rather than noise.
        if (sampleCount > 0) {
            SessionStore.append(context, report)
        }
        reset()
    }

    private fun buildReport(durationMs: Long, endMs: Long): SessionReport {
        val assessment = BottleneckAnalyzer.analyze(lastSnapshot)
        val endBattery = lastSnapshot.batteryPercent
        val consumed = if (startBatteryPercent != null && endBattery != null) {
            (startBatteryPercent!! - endBattery).coerceAtLeast(0.0)
        } else null
        val netText = if (lastSnapshot.pingMs != null) {
            "ping ${String.format("%.0f", lastSnapshot.pingMs)} ms, loss ${String.format("%.0f", lastSnapshot.packetLossPercent ?: 0.0)}%"
        } else "unavailable"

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
            networkQuality = netText,
            primaryBottleneck = assessment.bottleneck.name,
            confidencePercent = assessment.confidencePercent,
            optimizationActions = emptyList(),
            successfulActions = emptyList(),
            rolledBackActions = emptyList(),
            performanceScore = 0,
            frameDataAvailable = false,
            gamePackage = gamePackage,
            startTimeMs = startMs,
            endTimeMs = endMs,
            cpuHistory = cpuUtil.takeLast(120),
            ramHistory = ramPercent.takeLast(120),
            thermalHistory = tempsC.takeLast(120),
            recordingUsed = recordingUsed
        )
    }

    private fun reset() {
        startMs = 0L
        gameName = null
        gamePackage = null
        startBatteryPercent = null
        tempsC.clear()
        cpuUtil.clear()
        ramPercent.clear()
        sampleCount = 0
        recordingUsed = false
        lastSnapshot = TelemetrySnapshot()
    }
}
