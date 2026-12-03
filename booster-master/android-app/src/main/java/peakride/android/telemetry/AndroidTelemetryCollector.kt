package peakride.android.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.view.WindowManager
import androidx.compose.runtime.mutableStateOf
import peakride.core.telemetry.TelemetrySnapshot

/**
 * Collects real Android telemetry. Every field is either read from a real system API or left
 * null so the UI can render "Unavailable". Nothing here is invented, interpolated or estimated.
 */
object AndroidTelemetryCollector {

    fun snapshot(context: Context, gamePackage: String? = null): TelemetrySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mem)

        val battery = readBattery(context)
        val network = NetworkProbe.sample()
        // Frame data comes only from a real gfxinfo read through Shizuku. No estimates.
        val frames = FrameStatsCollector.collect(gamePackage)
        return TelemetrySnapshot(
            fps = frames?.averageFps,
            frameTimeMs = frames?.medianFrameMs,
            frameP1LowMs = frames?.onePercentLowMs,
            frameP01LowMs = frames?.pointOnePercentLowMs,
            frameStutterCount = frames?.stutterCount,
            frameDataAvailable = frames != null,
            cpuUtilPercent = readCpuUtil(),
            gpuUtilPercent = null, // GPU load is not exposed to unprivileged apps.
            cpuFreqMhz = null,
            gpuFreqMhz = null,
            ramUsedBytes = mem.totalMem - mem.availMem,
            ramTotalBytes = mem.totalMem,
            batteryPercent = battery.percent,
            batteryTempC = battery.tempC,
            charging = battery.charging,
            thermalSeverity = readThermalSeverity(context),
            cpuTempC = null,  // Per-sensor temps need privileged access.
            gpuTempC = null,
            skinTempC = null,
            pingMs = network.first,
            jitterMs = network.second,
            packetLossPercent = network.third,
            refreshRateHz = readRefreshRate(context),
            storageIoBytesPerSec = null,
            backgroundLoadPercent = null,
            touchActive = false
        )
    }

    /** Maps Android's public thermal statuses to a stable shared 0..6 severity scale. */
    private fun readThermalSeverity(context: Context): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
            when (power.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> 0
                PowerManager.THERMAL_STATUS_LIGHT -> 1
                PowerManager.THERMAL_STATUS_MODERATE -> 2
                PowerManager.THERMAL_STATUS_SEVERE -> 3
                PowerManager.THERMAL_STATUS_CRITICAL -> 4
                PowerManager.THERMAL_STATUS_EMERGENCY -> 5
                PowerManager.THERMAL_STATUS_SHUTDOWN -> 6
                else -> null
            }
        } catch (_: RuntimeException) {
            null
        }
    }

    private data class BatteryReading(
        val percent: Double?,
        val tempC: Double?,
        val charging: Boolean?
    )

    private fun readBattery(context: Context): BatteryReading {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return BatteryReading(null, null, null)
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val percent = if (level >= 0 && scale > 0) level * 100.0 / scale else null
            val tempC = if (tempTenths > 0) tempTenths / 10.0 else null
            val charging = when (status) {
                BatteryManager.BATTERY_STATUS_CHARGING,
                BatteryManager.BATTERY_STATUS_FULL -> true
                BatteryManager.BATTERY_STATUS_DISCHARGING -> false
                else -> null
            }
            BatteryReading(percent, tempC, charging)
        } catch (e: SecurityException) {
            BatteryReading(null, null, null)
        }
    }

    private fun readRefreshRate(context: Context): Float? = try {
        @Suppress("DEPRECATION")
        val display = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
        val hz = display?.refreshRate
        if (hz != null && hz > 0f) hz else null
    } catch (e: Exception) {
        null
    }

    private var previousCpu: Pair<Long, Long>? = null

    /** Current utilisation from the delta between two /proc/stat reads, not a boot average. */
    private fun readCpuUtil(): Double? {
        return try {
            val first = java.io.File("/proc/stat").readLines().firstOrNull { it.startsWith("cpu ") }
                ?: return null
            val p = first.substring(4).trim().split(Regex("\\s+")).map { it.toLong() }
            if (p.size < 4) return null
            val active = p[0] + p[1] + p[2] + (p.getOrNull(5) ?: 0L) // user+nice+system+steal
            val idle = p[3] + (p.getOrNull(4) ?: 0L)                  // idle+iowait
            val total = active + idle
            val prev = previousCpu
            previousCpu = total to idle
            if (prev == null || total <= prev.first) return null
            val deltaTotal = total - prev.first
            val deltaIdle = idle - prev.second
            (100.0 * (deltaTotal - deltaIdle) / deltaTotal).coerceIn(0.0, 100.0)
        } catch (e: Exception) {
            null
        }
    }
}

/** Single source of truth for the live metrics the UI renders. Refreshed from real readings only. */
object LiveMetrics {
    private val mutable = mutableStateOf<TelemetrySnapshot>(TelemetrySnapshot())
    val state: androidx.compose.runtime.State<TelemetrySnapshot> = mutable

    private val mutableGame = mutableStateOf<peakride.core.games.GameProfile?>(null)
    val gameState: androidx.compose.runtime.State<peakride.core.games.GameProfile?> = mutableGame

    private var detector: peakride.android.gamedetection.AndroidGameDetector? = null

    data class Reading(val telemetry: TelemetrySnapshot, val game: peakride.core.games.GameProfile?)

    /** Performs system calls on the caller's worker thread. */
    fun read(context: Context): Reading {
        val app = context.applicationContext
        if (detector == null) detector = peakride.android.gamedetection.AndroidGameDetector(app)
        // Returns null when Usage Access is not granted or the foreground app is not a game.
        val game = detector?.currentForegroundGame()
        return Reading(AndroidTelemetryCollector.snapshot(app, game?.packageOrExecutable), game)
    }

    /** Publish the completed read on the main thread. */
    fun publish(reading: Reading) {
        mutableGame.value = reading.game
        mutable.value = reading.telemetry
    }

    fun refresh(context: Context) = publish(read(context))

    /** Call after Shizuku permission changes so frame data becomes available immediately. */
    fun onShizukuChanged() {
        peakride.android.shizuku.ShizukuManager.verifyService()
    }
}
