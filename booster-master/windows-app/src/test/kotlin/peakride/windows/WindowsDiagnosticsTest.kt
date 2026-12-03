package peakride.windows

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import peakride.windows.hardware.WindowsHardwareScanner
import peakride.windows.telemetry.WindowsTelemetryCollector

class WindowsDiagnosticsTest {
    @Test fun `windows profile reads physical memory and logical processors`() {
        val profile = WindowsHardwareScanner.scan()
        if (System.getProperty("os.name", "").startsWith("Windows", ignoreCase = true)) {
            assertEquals(Runtime.getRuntime().availableProcessors(), profile.cpuCores)
            assertNotNull(profile.ramTotalBytes)
            assertTrue(profile.ramTotalBytes!! > 0L)
        }
    }

    @Test fun `windows telemetry uses real values and bounds utilization`() {
        val sample = WindowsTelemetryCollector.snapshot()
        if (System.getProperty("os.name", "").startsWith("Windows", ignoreCase = true)) {
            val totalRam = requireNotNull(sample.ramTotalBytes)
            val ramUsed = sample.ramUsedBytes
            val cpuUtil = sample.cpuUtilPercent
            assertTrue(totalRam > 0L)
            assertTrue(ramUsed == null || ramUsed in 0L..totalRam)
            assertTrue(cpuUtil == null || cpuUtil in 0.0..100.0)
            assertEquals(null, sample.fps) // FPS is unavailable without a verified frame source.
        }
    }
}
