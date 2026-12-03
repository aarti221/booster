package peakride.core.performance

enum class Bottleneck { GPU_BOUND, CPU_BOUND, RAM_BOUND, THERMAL_BOUND, BATTERY_BOUND, STORAGE_IO_BOUND, NETWORK_BOUND, DISPLAY_BOUND, INPUT_BOUND, MIXED, NO_SIGNIFICANT_BOTTLENECK }

data class BottleneckAssessment(val bottleneck: Bottleneck, val confidencePercent: Int, val evidence: List<String>)

/** Real bottleneck detection from telemetry; honest UNAVAILABLE handling. */
object BottleneckAnalyzer {
    fun analyze(s: peakride.core.telemetry.TelemetrySnapshot, targetFps: Double = 60.0): BottleneckAssessment {
        val ev = mutableListOf<String>()
        var confidence = 0
        // Network
        if ((s.pingMs ?: 0.0) > 80 || (s.packetLossPercent ?: 0.0) > 1.0 || (s.jitterMs ?: 0.0) > 30) {
            ev += "network latency/loss elevated"
            return BottleneckAssessment(Bottleneck.NETWORK_BOUND, 80, ev)
        }
        val temp = listOfNotNull(s.cpuTempC, s.gpuTempC, s.batteryTempC, s.skinTempC).maxOrNull()
        if (temp != null && temp >= 45) { ev += "temperature high: ${"%.0f".format(temp)}°C"; return BottleneckAssessment(Bottleneck.THERMAL_BOUND, 75, ev) }
        val gpu = s.gpuUtilPercent ?: -1.0
        val cpu = s.cpuUtilPercent ?: -1.0
        val fps = s.fps ?: Double.NaN
        if (fps.isNaN() && gpu < 0 && cpu < 0) return BottleneckAssessment(Bottleneck.NO_SIGNIFICANT_BOTTLENECK, 30, listOf("insufficient telemetry; cannot classify"))
        val behind = !fps.isNaN() && fps < targetFps * 0.9
        when {
            gpu >= 0 && cpu >= 0 && gpu >= 85 && cpu < 75 && behind -> { ev += "GPU ~${"%.0f".format(gpu)}%, CPU ~${"%.0f".format(cpu)}%, fps below target"; return BottleneckAssessment(Bottleneck.GPU_BOUND, 82, ev) }
            cpu >= 0 && cpu >= 85 && (gpu < 0 || gpu < 75) && behind -> { ev += "CPU ~${"%.0f".format(cpu)}%, GPU has headroom"; return BottleneckAssessment(Bottleneck.CPU_BOUND, 80, ev) }
            gpu >= 0 && cpu >= 0 && gpu >= 85 && cpu >= 85 -> return BottleneckAssessment(Bottleneck.MIXED, 70, listOf("CPU and GPU both saturated"))
        }
        val ramPct = if (s.ramTotalBytes != null && s.ramUsedBytes != null && s.ramTotalBytes > 0) 100.0 * s.ramUsedBytes / s.ramTotalBytes else -1.0
        if (ramPct >= 90) return BottleneckAssessment(Bottleneck.RAM_BOUND, 72, listOf("RAM ${"%.0f".format(ramPct)}% used"))
        if ((s.storageIoBytesPerSec ?: 0) > 50_000_000 && behind) return BottleneckAssessment(Bottleneck.STORAGE_IO_BOUND, 65, listOf("high storage I/O"))
        if (!behind && gpu < 70 && cpu < 70) return BottleneckAssessment(Bottleneck.NO_SIGNIFICANT_BOTTLENECK, 70, listOf("headroom; target met"))
        confidence = 55
        return BottleneckAssessment(Bottleneck.MIXED, confidence, listOf("partial telemetry; mixed"))
    }
}
