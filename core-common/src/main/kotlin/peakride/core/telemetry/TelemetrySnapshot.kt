package peakride.core.telemetry

/** All metrics optional; null/Unavailable means not measurable on this device. */
data class TelemetrySnapshot(
    val timestampMs: Long = System.currentTimeMillis(),
    val fps: Double? = null,
    val frameTimeMs: Double? = null,
    /** Real per-frame statistics. Null when gfxinfo cannot be read (no Shizuku / no game). */
    val frameP1LowMs: Double? = null,
    val frameP01LowMs: Double? = null,
    val frameStutterCount: Int? = null,
    val frameDataAvailable: Boolean = false,
    val cpuUtilPercent: Double? = null,
    val gpuUtilPercent: Double? = null,
    val cpuFreqMhz: Double? = null,
    val gpuFreqMhz: Double? = null,
    val ramUsedBytes: Long? = null,
    val ramTotalBytes: Long? = null,
    val batteryPercent: Double? = null,
    val batteryTempC: Double? = null,
    val charging: Boolean? = null,
    val cpuTempC: Double? = null,
    val gpuTempC: Double? = null,
    val skinTempC: Double? = null,
    /** Normalized platform thermal severity: 0 normal, 1 warm, 2 hot, 3+ limiting. */
    val thermalSeverity: Int? = null,
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val packetLossPercent: Double? = null,
    val refreshRateHz: Float? = null,
    val storageIoBytesPerSec: Long? = null,
    val backgroundLoadPercent: Double? = null,
    val touchActive: Boolean = false
)
