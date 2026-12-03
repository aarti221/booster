package peakride.windows.telemetry

import java.lang.management.ManagementFactory
import peakride.windows.hardware.WindowsHardwareScanner
import peakride.core.telemetry.TelemetrySnapshot

/** Windows telemetry collector; null where WMI/PDH/DXGI not accessible. */
object WindowsTelemetryCollector {
    private val profile by lazy(LazyThreadSafetyMode.PUBLICATION) { WindowsHardwareScanner.scan() }

    fun snapshot(): TelemetrySnapshot {
        val isWindows = System.getProperty("os.name", "").startsWith("Windows", ignoreCase = true)
        if (!isWindows) return TelemetrySnapshot()
        val bean = ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean
        val totalMemory = bean?.totalMemorySize?.takeIf { it > 0L }
        val freeMemory = bean?.freeMemorySize?.takeIf { it >= 0L }
        val cpuLoad = bean?.cpuLoad?.takeIf { it >= 0.0 }?.times(100.0)?.coerceIn(0.0, 100.0)
        return TelemetrySnapshot(
            cpuUtilPercent = cpuLoad,
            gpuUtilPercent = null,
            ramUsedBytes = if (totalMemory != null && freeMemory != null) (totalMemory - freeMemory).coerceAtLeast(0L) else null,
            ramTotalBytes = totalMemory,
            batteryPercent = null,
            pingMs = null,
            packetLossPercent = null,
            refreshRateHz = profile.currentRefreshRate
        )
    }
}
