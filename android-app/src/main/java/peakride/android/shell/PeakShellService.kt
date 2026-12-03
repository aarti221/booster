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
                "bg.trim" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    return trimBackground()
                }
                "refresh.lock" -> {
                    require(Regex("\\d{2,3}").matches(argument)) { "Invalid refresh rate" }
                    return refreshLock(argument)
                }
                "refresh.reset" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    return refreshReset()
                }
                "refresh.get" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    return encode(0, refreshReadback(), "")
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

    /**
     * GPU busy percentage. Tries several sysfs sources (Adreno, Mali, Samsung/MediaTek/devfreq style)
     * in order and returns the first one this device lets the shell read. Reports which one worked
     * ("gpu.source=") or, if none work, why each failed.
     */
    private fun readGpuBusy(): String {
        val tried = StringBuilder()
        for ((path, parser) in gpuSources()) {
            val text = try {
                File(path).readText()
            } catch (t: Throwable) {
                val denied = t.message?.contains("denied", true) == true || t.message?.contains("EACCES") == true
                if (File(path).exists()) tried.append("$path: ${if (denied) "denied" else "unreadable"}\n")
                continue
            }
            val pct = runCatching { parser(text.trim()) }.getOrNull()
            if (pct != null) {
                return encode(0, "gpu.percent=${pct.coerceIn(0, 100)}\ngpu.source=$path", "")
            }
            tried.append("$path: unparseable\n")
        }
        // No real load counter is readable. Fall back to estimates derived from the GPU
        // frequency governor, which scales with load. These are flagged "estimate:" so the UI
        // and logs never present them as a measured counter.
        gpuTimeInStateEstimate()?.let {
            return encode(0, "gpu.percent=$it\ngpu.source=estimate:trans_stat", "")
        }
        gpuFrequencyEstimate()?.let {
            return encode(0, "gpu.percent=$it\ngpu.source=estimate:frequency", "")
        }
        val msg = if (tried.isEmpty()) "No GPU load file found on this device." else "No readable GPU load source:\n$tried"
        return encode(1, "", msg.trim())
    }

    private var prevGpuStat: Map<Long, Long>? = null

    private fun gpuDevfreqDirs(): List<File> {
        val dirs = mutableListOf<File>()
        dirs += File("/sys/class/kgsl/kgsl-3d0/devfreq")
        runCatching {
            File("/sys/class/devfreq").listFiles()
                ?.filter { d -> listOf("gpu", "kgsl", "mali", "g3d").any { d.name.contains(it, true) } }
                ?.let { dirs += it }
        }
        return dirs.filter { it.exists() }
    }

    /**
     * Share of time since the previous call that the GPU spent above its lowest frequency, from
     * devfreq trans_stat (time_in_state). The first call only stores a baseline and returns null.
     */
    private fun gpuTimeInStateEstimate(): Int? {
        for (dir in gpuDevfreqDirs()) {
            val text = runCatching { File(dir, "trans_stat").readText() }.getOrNull() ?: continue
            val now = mutableMapOf<Long, Long>()
            for (line in text.lines()) {
                val m = Regex("^\\*?\\s*(\\d+):(.*)$").find(line.trim()) ?: continue
                val freq = m.groupValues[1].toLongOrNull() ?: continue
                val nums = Regex("\\d+").findAll(m.groupValues[2]).map { it.value.toLongOrNull() ?: 0L }.toList()
                if (nums.isNotEmpty()) now[freq] = nums.last() // last column is time(ms) in that state
            }
            if (now.size < 2) continue
            val prev = prevGpuStat
            prevGpuStat = now
            if (prev == null) return null
            val minFreq = now.keys.min()
            var total = 0L
            var busy = 0L
            for ((f, t) in now) {
                val d = (t - (prev[f] ?: t)).coerceAtLeast(0L)
                total += d
                if (f > minFreq) busy += d
            }
            return if (total > 0L) (busy * 100L / total).toInt().coerceIn(0, 100) else null
        }
        return null
    }

    /** Position of the current GPU frequency between its lowest and highest step, as a percentage. */
    private fun gpuFrequencyEstimate(): Int? {
        val cur = readLong("/sys/class/kgsl/kgsl-3d0/gpuclk")
            ?: readLong("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")
            ?: gpuDevfreqDirs().firstNotNullOfOrNull { readLong(File(it, "cur_freq").path) }
            ?: return null
        val steps = gpuDevfreqDirs().firstNotNullOfOrNull { d ->
            runCatching { File(d, "available_frequencies").readText() }.getOrNull()
                ?.trim()?.split(Regex("\\s+"))?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size >= 2 }
        } ?: runCatching { File("/sys/class/kgsl/kgsl-3d0/gpu_available_frequencies").readText() }.getOrNull()
            ?.trim()?.split(Regex("\\s+"))?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size >= 2 }
        val lo = steps?.min() ?: readLong("/sys/class/kgsl/kgsl-3d0/min_clock_mhz")?.times(1_000_000L) ?: return null
        val hi = steps?.max() ?: readLong("/sys/class/kgsl/kgsl-3d0/max_gpuclk") ?: return null
        if (hi <= lo) return null
        return ((cur - lo) * 100L / (hi - lo)).toInt().coerceIn(0, 100)
    }

    private fun gpuSources(): List<Pair<String, (String) -> Int?>> {
        val firstInt: (String) -> Int? = { Regex("\\d+").find(it)?.value?.toIntOrNull() }
        // "busy total" counters (Adreno gpubusy)
        val ratio: (String) -> Int? = { t ->
            val n = t.split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
            if (n.size >= 2 && n[1] > 0L) (n[0] * 100L / n[1]).toInt() else null
        }
        // devfreq "load" style: "37@600000000Hz"
        val atFreq: (String) -> Int? = { Regex("^(\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() }
        // Mali utilisation is 0..255 on some kernels
        val mali255: (String) -> Int? = { t -> firstInt(t)?.let { if (it > 100) it * 100 / 255 else it } }

        val list = mutableListOf<Pair<String, (String) -> Int?>>()
        // Qualcomm Adreno
        list += "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage" to firstInt
        list += "/sys/class/kgsl/kgsl-3d0/gpubusy" to ratio
        list += "/sys/class/kgsl/kgsl-3d0/devfreq/gpu_load" to firstInt
        list += "/sys/class/kgsl/kgsl-3d0/gpu_load" to firstInt
        // Samsung / generic
        list += "/sys/kernel/gpu/gpu_busy" to firstInt
        list += "/sys/kernel/gpu/gpu_utilization" to firstInt
        // Arm Mali
        list += "/sys/class/misc/mali0/device/utilisation" to mali255
        list += "/sys/class/misc/mali0/device/utilization" to mali255
        list += "/sys/devices/platform/mali/utilisation" to mali255
        list += "/sys/module/mali/parameters/mali_gpu_utilization" to mali255
        // MediaTek / PowerVR
        list += "/sys/kernel/ged/hal/gpu_utilization" to firstInt
        list += "/sys/module/ged/parameters/gpu_loading" to firstInt
        val gpufreqLoading: (String) -> Int? = { t ->
            Regex("loading\\D*(\\d+)", RegexOption.IGNORE_CASE).find(t)?.groupValues?.get(1)?.toIntOrNull()
        }
        list += "/proc/gpufreq/gpufreq_var_dump" to gpufreqLoading
        // Any devfreq node that looks like a GPU
        runCatching {
            File("/sys/class/devfreq").listFiles()
                ?.filter { d -> listOf("gpu", "kgsl", "mali", "g3d").any { d.name.contains(it, true) } }
                ?.forEach { d ->
                    list += File(d, "load").path to atFreq
                    list += File(d, "gpu_load").path to firstInt
                }
        }
        return list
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

        // Whole disks only (sda, not sda1) so partitions are not double counted. UFS phones expose
        // several LUNs (sda..sdf); device-mapper is a fallback because it sits on top of real disks.
        val sectors = runCatching {
            val rows = File("/proc/diskstats").readLines().mapNotNull { line ->
                val p = line.trim().split(Regex("\\s+"))
                if (p.size > 9) p else null
            }
            fun total(match: (String) -> Boolean): Long? =
                rows.filter { match(it[2]) }
                    .takeIf { it.isNotEmpty() }
                    ?.sumOf { (it[5].toLongOrNull() ?: 0L) + (it[9].toLongOrNull() ?: 0L) }
            total { WHOLE_DISK.matches(it) } ?: total { it.startsWith("dm-") }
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

    private fun memAvailKb(): Long = runCatching {
        File("/proc/meminfo").readLines().first { it.startsWith("MemAvailable:") }.filter { it.isDigit() }.toLong()
    }.getOrDefault(-1L)

    /**
     * Ends cached background processes with `am kill-all`. It only touches processes Android
     * already considers safe to kill, so the foreground game and system services stay alive.
     * Available RAM is read before and after so the UI can report what was actually freed.
     */
    private fun trimBackground(): String {
        val before = memAvailKb()
        val r = run(arrayOf("am", "kill-all"), EXEC_TIMEOUT_MS)
        SystemClock.sleep(700)
        val after = memAvailKb()
        return encode(r.exit, "bg.before_kb=$before\nbg.after_kb=$after", r.err)
    }

    private fun refreshReadback(): String {
        fun get(key: String) = run(arrayOf("settings", "get", "system", key), EXEC_TIMEOUT_MS).out.trim()
        return "refresh.min=${get("min_refresh_rate")}\nrefresh.peak=${get("peak_refresh_rate")}"
    }

    /** Sets the system refresh-rate floor and ceiling. Many phones honour these keys; some ignore them. */
    private fun refreshLock(hz: String): String {
        val a = run(arrayOf("settings", "put", "system", "min_refresh_rate", hz), EXEC_TIMEOUT_MS)
        val b = run(arrayOf("settings", "put", "system", "peak_refresh_rate", hz), EXEC_TIMEOUT_MS)
        return encode(if (a.exit == 0 && b.exit == 0) 0 else 1, refreshReadback(), (a.err + b.err).trim())
    }

    private fun refreshReset(): String {
        val a = run(arrayOf("settings", "delete", "system", "min_refresh_rate"), EXEC_TIMEOUT_MS)
        val b = run(arrayOf("settings", "delete", "system", "peak_refresh_rate"), EXEC_TIMEOUT_MS)
        return encode(if (a.exit == 0 && b.exit == 0) 0 else 1, refreshReadback(), (a.err + b.err).trim())
    }

    private fun encode(raw: Raw): String = encode(raw.exit, raw.out, raw.err)

    private fun encode(exit: Int, out: String, err: String): String =
        "$exit$SEP$out$SEP$err"

    companion object {
        const val SEP = "\u0000"
        const val EXEC_TIMEOUT_MS = 5000L
        const val TERMINAL_TIMEOUT_MS = 20000L
        const val MAX_OUTPUT = 64 * 1024
        private val WHOLE_DISK = Regex("sd[a-z]+|mmcblk\\d+|nvme\\d+n\\d+|vd[a-z]+")
        private val PACKAGE_NAME = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    }
}
