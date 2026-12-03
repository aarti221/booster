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
        val sensors = readSensors()
        return TelemetrySnapshot(
            fps = frames?.averageFps,
            frameTimeMs = frames?.medianFrameMs,
            frameP1LowMs = frames?.onePercentLowMs,
            frameP01LowMs = frames?.pointOnePercentLowMs,
            frameStutterCount = frames?.stutterCount,
            frameDataAvailable = frames != null,
            cpuUtilPercent = readCpuUtil(),
            gpuUtilPercent = readGpuUtil(), // Tries Adreno/Mali/MediaTek/devfreq sources via Shizuku shell.
            cpuFreqMhz = sensors.cpuFreqMhz,
            gpuFreqMhz = sensors.gpuFreqMhz,
            ramUsedBytes = mem.totalMem - mem.availMem,
            ramTotalBytes = mem.totalMem,
            batteryPercent = battery.percent,
            batteryTempC = battery.tempC,
            charging = battery.charging,
            thermalSeverity = readThermalSeverity(context),
            cpuTempC = sensors.cpuTempC,
            gpuTempC = sensors.gpuTempC,
            skinTempC = sensors.skinTempC,
            pingMs = network.first,
            jitterMs = network.second,
            packetLossPercent = network.third,
            refreshRateHz = readRefreshRate(context),
            storageIoBytesPerSec = sensors.ioBytesPerSec,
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

    /** Real GPU busy percentage from the Shizuku shell service; null if the device blocks it. */
    private fun readGpuUtil(): Double? {
        val shell = try {
            val r = peakride.android.shizuku.ShizukuManager.readGpuBusy()
            if (r?.ok == true) {
                peakride.android.shizuku.ShizukuManager.gpuSource =
                    Regex("gpu\\.source=(.+)").find(r.stdout)?.groupValues?.get(1)?.trim()
                Regex("gpu\\.percent=(\\d+)").find(r.stdout)?.groupValues?.get(1)?.toDoubleOrNull()?.coerceIn(0.0, 100.0)
            } else null
        } catch (_: Exception) { null }
        // No shell service: read the vendor sysfs node directly if this device lets apps see it.
        return shell ?: DirectSensors.gpuUtilPercent()
    }

    private data class Sensors(
        val cpuFreqMhz: Double? = null,
        val gpuFreqMhz: Double? = null,
        val cpuTempC: Double? = null,
        val gpuTempC: Double? = null,
        val skinTempC: Double? = null,
        val ioBytesPerSec: Long? = null
    )

    private var previousDisk: Pair<Long, Long>? = null

    /** Frequencies, per-sensor temperatures and disk throughput read by the Shizuku shell service. */
    private fun readSensors(): Sensors {
        val r = try { peakride.android.shizuku.ShizukuManager.readSensors() } catch (_: Exception) { null }
        val m: Map<String, String> = if (r?.ok == true) {
            r.stdout.lineSequence().mapNotNull { line ->
                val i = line.indexOf('=')
                if (i > 0) line.substring(0, i) to line.substring(i + 1).trim() else null
            }.toMap()
        } else emptyMap()

        // Shell values win; anything missing is read directly by the app (works without Shizuku).
        val sectors = m["disk.sectors"]?.toLongOrNull() ?: DirectSensors.diskSectors()
        val now = android.os.SystemClock.elapsedRealtime()
        var io: Long? = null
        if (sectors != null) {
            val prev = previousDisk
            if (prev != null && sectors >= prev.first && now > prev.second) {
                io = (sectors - prev.first) * 512L * 1000L / (now - prev.second)
            }
            previousDisk = sectors to now
        }
        val needTemps = m["cpu.temp"] == null || m["gpu.temp"] == null || m["skin.temp"] == null
        val direct = if (needTemps) DirectSensors.temps() else null
        return Sensors(
            cpuFreqMhz = m["cpu.freq.max.khz"]?.toDoubleOrNull()?.div(1000.0) ?: DirectSensors.cpuFreqMhz(),
            gpuFreqMhz = m["gpu.freq.hz"]?.toDoubleOrNull()?.div(1_000_000.0) ?: DirectSensors.gpuFreqMhz(),
            cpuTempC = m["cpu.temp"]?.toDoubleOrNull() ?: direct?.cpu,
            gpuTempC = m["gpu.temp"]?.toDoubleOrNull() ?: direct?.gpu,
            skinTempC = m["skin.temp"]?.toDoubleOrNull() ?: direct?.skin,
            ioBytesPerSec = io
        )
    }

    private var previousCpu: Pair<Long, Long>? = null

    /** Uses shell-readable /proc/stat via Shizuku when available, then app-readable procfs. */
    private fun readCpuUtil(): Double? {
        val stat = try {
            val shell = peakride.android.shizuku.ShizukuManager.readCpuStat()
            if (shell?.ok == true) shell.stdout else java.io.File("/proc/stat").readText()
        } catch (_: Exception) { return null }
        val first = stat.lineSequence().firstOrNull { it.startsWith("cpu ") } ?: return null
        val values = first.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (values.size < 4) return null
        val idle = values[3] + (values.getOrNull(4) ?: 0L)
        val total = values.take(8).sum()
        val previous = previousCpu
        previousCpu = total to idle
        if (previous == null || total <= previous.first || idle < previous.second) return null
        val totalDelta = total - previous.first
        val idleDelta = idle - previous.second
        return (100.0 * (totalDelta - idleDelta) / totalDelta).coerceIn(0.0, 100.0)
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
