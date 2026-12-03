package peakride.android.shell

import android.os.Build
import android.os.Process
import android.os.SystemClock
import java.io.File
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/**
 * Runs only inside Shizuku's user service process, with shell or root identity.
 * It has no access to app-private data. [diagnostic] accepts operation identifiers only;
 * [execute] is the developer-terminal entry point and is only called from the armed terminal UI.
 */
@android.annotation.SuppressLint("NewApi") // Shizuku requires API 24+, waitFor(timeout) needs 26; service runs on the host OS
class PeakShellService : IPeakShell.Stub() {

    private class Raw(val exit: Int, val out: String, val err: String)

    override fun diagnostic(operation: String, argument: String): String {
        return try {
            // Accept operation identifiers, never command text. Validate again in the privileged
            // process because Binder is a trust boundary.
            when (operation) {
                "gpu.busy" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    return readGpuBusy()
                }
                "sf.latency" -> {
                    require(PACKAGE_NAME.matches(argument)) { "Invalid package name" }
                    return surfaceFlingerLatency(argument)
                }
                "sensors" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    return readSensors()
                }
                "sf.fps" -> {
                    require(PACKAGE_NAME.matches(argument)) { "Invalid package name" }
                    return timeStatsFps(argument)
                }
            }
            val command = when (operation) {
                "gfxinfo" -> {
                    require(PACKAGE_NAME.matches(argument)) { "Invalid package name" }
                    arrayOf("dumpsys", "gfxinfo", argument, "framestats")
                }
                "cpu.stat" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    arrayOf("cat", "/proc/stat")
                }
                "gamemode.get" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", argument) }
                "standby.get" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "get-standby-bucket", argument) }
                "gamemode.performance" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "performance", argument) }
                "gamemode.standard" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "standard", argument) }
                "standby.active" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "active") }
                "standby.working" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "working_set") }
                "compile.speed-profile" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "package", "compile", "-m", "speed-profile", "-f", argument) }
                else -> return encode(-1, "", "Unsupported diagnostic")
            }
            encode(run(command, EXEC_TIMEOUT_MS))
        } catch (t: Throwable) {
            encode(-1, "", t.message ?: "Execution failed")
        }
    }

    override fun execute(command: String): String {
        return try {
            encode(run(arrayOf("sh", "-c", command), TERMINAL_TIMEOUT_MS))
        } catch (t: Throwable) {
            encode(-1, "", t.message ?: "Execution failed")
        }
    }

    override fun info(): String =
        "uid=${Process.myUid()} sdk=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE} device=${Build.MANUFACTURER} ${Build.MODEL}"

    /** GPU busy percentage from the Adreno kgsl counters. Shell can read these; normal apps cannot. */
    private fun readGpuBusy(): String {
        val pct = runCatching { File("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage").readText() }.getOrNull()
            ?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }
        if (pct != null) return encode(0, "gpu.percent=$pct", "")

        val pair = runCatching { File("/sys/class/kgsl/kgsl-3d0/gpubusy").readText() }.getOrNull()
            ?.trim()?.split(Regex("\\s+"))?.mapNotNull { it.toLongOrNull() }
        if (pair != null && pair.size >= 2 && pair[1] > 0L) {
            return encode(0, "gpu.percent=${(pair[0] * 100L / pair[1]).coerceIn(0L, 100L)}", "")
        }
        return encode(1, "", "No readable GPU busy counter (kgsl). Blocked by SELinux or not an Adreno GPU.")
    }

    /**
     * Frame timestamps for a game. Games render to a SurfaceView/own surface, so gfxinfo has no
     * data for them; SurfaceFlinger does. Finds the package's layer, then reads its latency table.
     */
    private fun surfaceFlingerLatency(pkg: String): String {
        val list = run(arrayOf("dumpsys", "SurfaceFlinger", "--list"), EXEC_TIMEOUT_MS)
        if (list.exit != 0) return encode(list)
        val layers = list.out.lineSequence().map { layerName(it) }
            .filter { it.contains(pkg) && !it.contains("Background") && !it.startsWith("Bounds") }
            .toList()
        if (layers.isEmpty()) return encode(1, "", "No SurfaceFlinger layer found for $pkg (is the game in the foreground?)")
        // BLAST (Android 12+) layers carry the real timestamps; the plain SurfaceView parent is empty.
        val candidates = (layers.filter { it.startsWith("SurfaceView") && it.contains("BLAST") } +
            layers.filter { it.startsWith("SurfaceView") } + layers).distinct().take(4)
        var last: Raw? = null
        var lastLayer = ""
        for (layer in candidates) {
            val lat = run(arrayOf("dumpsys", "SurfaceFlinger", "--latency", layer), EXEC_TIMEOUT_MS)
            last = lat
            lastLayer = layer
            val rows = lat.out.lineSequence().count { it.trim().split(Regex("\\s+")).size >= 3 }
            if (lat.exit == 0 && rows >= 3) return encode(0, "LAYER=$layer\n${lat.out}", lat.err)
        }
        return encode(last?.exit ?: 1, "LAYER=$lastLayer\n${last?.out.orEmpty()}", last?.err ?: "No latency data")
    }

    /**
     * Android 16 prints layers as "RequestedLayerState{name#id parentId=.. z=..}". Older versions
     * print the bare name. `--latency` needs the bare name, so strip the wrapper.
     */
    private fun readLong(path: String): Long? =
        runCatching { File(path).readText().trim().toLongOrNull() }.getOrNull()

    /**
     * One pass over the sysfs/procfs sensors the shell user can read. Output is "key=value" lines.
     * Only values that were actually read are emitted; nothing is estimated.
     */
    private fun readSensors(): String {
        val out = StringBuilder()

        val freqs = (0 until 16).mapNotNull { readLong("/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq") }
        if (freqs.isNotEmpty()) out.append("cpu.freq.max.khz=${freqs.max()}\n")

        val gpuHz = readLong("/sys/class/kgsl/kgsl-3d0/gpuclk")
            ?: readLong("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")
        if (gpuHz != null && gpuHz > 0L) out.append("gpu.freq.hz=$gpuHz\n")

        var cpuT: Double? = null
        var gpuT: Double? = null
        var skinT: Double? = null
        File("/sys/class/thermal").listFiles()?.filter { it.name.startsWith("thermal_zone") }?.forEach { zone ->
            val type = runCatching { File(zone, "type").readText().trim().lowercase() }.getOrNull() ?: return@forEach
            val raw = readLong("${zone.path}/temp") ?: return@forEach
            val c = if (kotlin.math.abs(raw) >= 1000L) raw / 1000.0 else raw.toDouble()
            if (c < 5.0 || c > 120.0) return@forEach
            when {
                type.contains("gpu") -> gpuT = maxOf(gpuT ?: c, c)
                type.startsWith("cpu") || type.contains("cpuss") || type.contains("cpu-") -> cpuT = maxOf(cpuT ?: c, c)
                type.contains("skin") || type.contains("quiet") || type.contains("case") || type.contains("xo-therm") ->
                    skinT = maxOf(skinT ?: c, c)
            }
        }
        cpuT?.let { out.append("cpu.temp=$it\n") }
        gpuT?.let { out.append("gpu.temp=$it\n") }
        skinT?.let { out.append("skin.temp=$it\n") }

        // Whole-disk sectors read + written (512 B each). The app turns two samples into bytes/s.
        val sectors = runCatching {
            File("/proc/diskstats").readLines().mapNotNull { line ->
                val p = line.trim().split(Regex("\\s+"))
                if (p.size > 9 && p[2] in DISKS) (p[5].toLongOrNull() ?: 0L) + (p[9].toLongOrNull() ?: 0L) else null
            }.sum()
        }.getOrNull()
        if (sectors != null && sectors > 0L) out.append("disk.sectors=$sectors\n")

        return if (out.isEmpty()) encode(1, "", "No sensors readable") else encode(0, out.toString(), "")
    }

    private fun layerName(line: String): String {
        var s = line.trim()
        if (s.startsWith("RequestedLayerState{")) s = s.removePrefix("RequestedLayerState{").removeSuffix("}")
        for (marker in listOf(" parentId=", " relativeParentId=", " z=")) {
            val i = s.indexOf(marker)
            if (i >= 0) s = s.substring(0, i)
        }
        return s.trim()
    }

    private var timeStatsEnabled = false
    private var timeStatsClearedAt = 0L

    /**
     * Fallback for builds where `--latency` is gone: SurfaceFlinger TimeStats counts presented
     * frames per layer. Each call dumps and clears, so frames / elapsed time = average fps.
     * The first call only enables and clears, so it reports "warming up".
     */
    @Synchronized
    private fun timeStatsFps(pkg: String): String {
        val args = arrayOf("dumpsys", "SurfaceFlinger", "--timestats")
        if (!timeStatsEnabled) {
            run(args + "-enable", EXEC_TIMEOUT_MS)
            run(args + arrayOf("-dump", "-clear", "-maxlayers", "50"), EXEC_TIMEOUT_MS)
            timeStatsEnabled = true
            timeStatsClearedAt = SystemClock.elapsedRealtime()
            return encode(1, "", "TimeStats warming up")
        }
        val dump = run(args + arrayOf("-dump", "-clear", "-maxlayers", "50"), EXEC_TIMEOUT_MS)
        val now = SystemClock.elapsedRealtime()
        val seconds = (now - timeStatsClearedAt) / 1000.0
        timeStatsClearedAt = now
        if (dump.exit != 0) return encode(dump)
        val frames = dump.out.split("layerName = ").drop(1)
            .filter { it.lineSequence().first().contains(pkg) }
            .mapNotNull { Regex("totalFrames = (\\d+)").find(it)?.groupValues?.get(1)?.toLongOrNull() }
            .maxOrNull()
            ?: return encode(1, "", "No TimeStats layer for $pkg")
        if (seconds < 0.5) return encode(1, "", "TimeStats interval too short")
        return encode(0, "fps=${frames / seconds}\nseconds=$seconds", "")
    }

    private fun run(command: Array<String>, timeoutMs: Long): Raw {
        val process = Runtime.getRuntime().exec(command)
        // Drain both pipes while the process runs. Waiting before reading can deadlock when
        // the command emits more than the OS pipe buffer (common for dumpsys).
        val stdout = FutureTask<String> { process.inputStream.bufferedReader().use { it.readText() } }
        val stderr = FutureTask<String> { process.errorStream.bufferedReader().use { it.readText() } }
        Thread(stdout, "peakride-shell-stdout").apply { isDaemon = true; start() }
        Thread(stderr, "peakride-shell-stderr").apply { isDaemon = true; start() }
        val exited = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        if (!exited) {
            process.destroy()
            return Raw(-1, "", "Command timed out after ${timeoutMs / 1000}s")
        }
        return Raw(
            process.exitValue(),
            stdout.get(1, TimeUnit.SECONDS).take(MAX_OUTPUT),
            stderr.get(1, TimeUnit.SECONDS).take(MAX_OUTPUT)
        )
    }

    private fun encode(raw: Raw): String = encode(raw.exit, raw.out, raw.err)

    private fun encode(exit: Int, out: String, err: String): String =
        "$exit$SEP$out$SEP$err"

    companion object {
        const val SEP = "\u0000"
        const val EXEC_TIMEOUT_MS = 5000L
        const val TERMINAL_TIMEOUT_MS = 20000L
        const val MAX_OUTPUT = 64 * 1024
        private val DISKS = setOf("sda", "sdb", "mmcblk0", "nvme0n1")
        private val PACKAGE_NAME = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    }
}
