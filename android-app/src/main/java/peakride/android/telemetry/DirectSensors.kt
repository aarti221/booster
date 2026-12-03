package peakride.android.telemetry

import java.io.File

/**
 * Sensor reads the app can do itself, with no Shizuku and no root. Every function returns null when
 * the device's SELinux policy blocks the file, and nothing is estimated. Shell-backed values, when
 * available, take priority; these only fill the gaps.
 */
object DirectSensors {
    private val WHOLE_DISK = Regex("sd[a-z]+|mmcblk\\d+|nvme\\d+n\\d+|vd[a-z]+")

    private fun text(path: String): String? = runCatching { File(path).readText().trim() }.getOrNull()
    private fun long(path: String): Long? = text(path)?.toLongOrNull()

    fun cpuFreqMhz(): Double? {
        val freqs = (0 until 16).mapNotNull { long("/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq") }
        return freqs.maxOrNull()?.let { it / 1000.0 }
    }

    private fun gpuDevfreqDirs(): List<File> =
        File("/sys/class/devfreq").listFiles()
            ?.filter { it.name.contains("gpu", true) || it.name.contains("mali", true) || it.name.contains("kgsl", true) }
            .orEmpty()

    fun gpuFreqMhz(): Double? {
        val hz = long("/sys/class/kgsl/kgsl-3d0/gpuclk")
            ?: long("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")
            ?: gpuDevfreqDirs().firstNotNullOfOrNull { long("${it.path}/cur_freq") }
        return hz?.takeIf { it > 0L }?.let { it / 1_000_000.0 }
    }

    /** Adreno `gpu_busy_percentage` / `gpubusy`, or Mali/devfreq `load`. */
    fun gpuUtilPercent(): Double? {
        text("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")
            ?.let { Regex("(\\d+)").find(it)?.value?.toDoubleOrNull() }
            ?.let { return it.coerceIn(0.0, 100.0) }
        text("/sys/class/kgsl/kgsl-3d0/gpubusy")?.split(Regex("\\s+"))?.let { p ->
            val busy = p.getOrNull(0)?.toDoubleOrNull()
            val total = p.getOrNull(1)?.toDoubleOrNull()
            if (busy != null && total != null && total > 0.0) return (100.0 * busy / total).coerceIn(0.0, 100.0)
        }
        for (dir in gpuDevfreqDirs()) {
            text("${dir.path}/load")?.let { Regex("^(\\d+)").find(it)?.value?.toDoubleOrNull() }
                ?.let { return it.coerceIn(0.0, 100.0) }
        }
        text("/sys/devices/platform/gpusysfs/gpu_busy")?.toDoubleOrNull()?.let { return it.coerceIn(0.0, 100.0) }
        return null
    }

    data class Temps(val cpu: Double?, val gpu: Double?, val skin: Double?)

    fun temps(): Temps {
        var cpuT: Double? = null
        var gpuT: Double? = null
        var skinT: Double? = null
        File("/sys/class/thermal").listFiles()?.filter { it.name.startsWith("thermal_zone") }?.forEach { zone ->
            val type = text("${zone.path}/type")?.lowercase() ?: return@forEach
            val raw = long("${zone.path}/temp") ?: return@forEach
            val c = if (kotlin.math.abs(raw) >= 1000L) raw / 1000.0 else raw.toDouble()
            if (c < 5.0 || c > 120.0) return@forEach
            when {
                type.contains("gpu") -> gpuT = maxOf(gpuT ?: c, c)
                type.startsWith("cpu") || type.contains("cpuss") || type.contains("cpu-") -> cpuT = maxOf(cpuT ?: c, c)
                type.contains("skin") || type.contains("quiet") || type.contains("case") || type.contains("xo-therm") ->
                    skinT = maxOf(skinT ?: c, c)
            }
        }
        return Temps(cpuT, gpuT, skinT)
    }

    /** Whole-disk sectors read + written; null where /proc/diskstats is not readable by apps. */
    fun diskSectors(): Long? = runCatching {
        val rows = File("/proc/diskstats").readLines().map { it.trim().split(Regex("\\s+")) }.filter { it.size > 9 }
        fun total(match: (String) -> Boolean): Long? =
            rows.filter { match(it[2]) }.takeIf { it.isNotEmpty() }
                ?.sumOf { (it[5].toLongOrNull() ?: 0L) + (it[9].toLongOrNull() ?: 0L) }
        (total { WHOLE_DISK.matches(it) } ?: total { it.startsWith("dm-") })?.takeIf { it > 0L }
    }.getOrNull()
}
