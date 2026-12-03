package peakride.windows.hardware

import java.awt.GraphicsEnvironment
import java.io.File
import java.lang.management.ManagementFactory
import peakride.core.capabilities.Capability
import peakride.core.capabilities.DevicePerformanceProfile
import peakride.core.entitlement.CapabilityState

/** Windows hardware scan. Honest UNAVAILABLE where APIs/sensors not accessible. */
object WindowsHardwareScanner {
    fun scan(): DevicePerformanceProfile {
        if (!isWindows()) return DevicePerformanceProfile(os = System.getProperty("os.name", "Unknown"))
        val osBean = ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean
        val totalMemory = osBean?.totalMemorySize?.takeIf { it > 0L }
        val display = readDisplay()
        val storageBytes = runCatching { File.listRoots().sumOf { it.totalSpace.coerceAtLeast(0L) } }
            .getOrNull()?.takeIf { it > 0L }
        val caps = mutableListOf<Capability>()
        caps += Capability("cpu.telemetry", "CPU utilization", if (osBean != null) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE,
            reason = if (osBean != null) "OperatingSystemMXBean system CPU load" else "System CPU load is unavailable")
        caps += Capability("memory.telemetry", "Physical memory", if (totalMemory != null) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE)
        caps += Capability("cpu.control", "CPU control", CapabilityState.LIMITED, reason = "No safe CPU governor control is exposed")
        caps += Capability("gpu.control", "GPU control", CapabilityState.UNAVAILABLE, reason = "No GPU vendor API adapter is connected")
        caps += Capability("thermal.sensors", "Thermal sensors", CapabilityState.UNAVAILABLE, reason = "Thermal sensor APIs are not connected")
        caps += Capability("display.detect", "Display mode detection", if (display != null) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE)
        caps += Capability("display.refresh", "Refresh-rate control", CapabilityState.UNAVAILABLE, reason = "This build detects the current mode but does not change it")
        caps += Capability("vulkan", "Vulkan", CapabilityState.LIMITED, reason = "driver support is not queried in this build")
        caps += Capability("directx", "DirectX telemetry", CapabilityState.LIMITED, reason = "DXGI access may be restricted")
        return DevicePerformanceProfile(
            deviceModel = "Windows Desktop",
            manufacturer = "Unavailable",
            os = "${System.getProperty("os.name", "Windows")} ${System.getProperty("os.version", "")}".trim(),
            cpuArch = System.getProperty("os.arch"),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            gpu = "Unavailable",
            ramTotalBytes = totalMemory,
            storageTotalBytes = storageBytes,
            displayResolution = display?.let { "${it.width} x ${it.height}" } ?: "Unavailable",
            supportedRefreshRates = emptyList(),
            currentRefreshRate = display?.refreshHz,
            thermalCapability = CapabilityState.LIMITED,
            shizuku = CapabilityState.UNAVAILABLE,
            root = CapabilityState.UNAVAILABLE,
            capabilities = caps
        )
    }

    private data class DisplayReading(val width: Int, val height: Int, val refreshHz: Float?)

    private fun readDisplay(): DisplayReading? = runCatching {
        val mode = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.displayMode
        DisplayReading(mode.width, mode.height, mode.refreshRate.takeIf { it > 0 }?.toFloat())
    }.getOrNull()

    private fun isWindows() = System.getProperty("os.name", "").startsWith("Windows", ignoreCase = true)
}
