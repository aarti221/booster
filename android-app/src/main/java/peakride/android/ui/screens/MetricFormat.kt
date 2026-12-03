package peakride.android.ui.screens

import peakride.core.telemetry.TelemetrySnapshot

/** Shared metric formatting. Every fallback is "Unavailable"; nothing is estimated. */
internal const val NA = "Unavailable"

internal fun Double?.percent(): String =
    this?.let { String.format(java.util.Locale.ROOT, "%.0f%%", it) } ?: NA

internal fun Double?.celsius(): String =
    this?.let { String.format(java.util.Locale.ROOT, "%.1f\u00b0C", it) } ?: NA

internal fun Float?.hertz(): String =
    this?.let { String.format(java.util.Locale.ROOT, "%.0f Hz", it) } ?: NA

internal fun Double?.milliseconds(): String =
    this?.let { String.format(java.util.Locale.ROOT, "%.1f ms", it) } ?: NA

internal fun Double?.fps(): String =
    this?.let { String.format(java.util.Locale.ROOT, "%.1f FPS", it) } ?: NA

internal fun TelemetrySnapshot.ramUsedPercent(): String {
    val total = ramTotalBytes ?: return NA
    val used = ramUsedBytes ?: return NA
    if (total <= 0L) return NA
    return String.format(java.util.Locale.ROOT, "%.0f%%", 100.0 * used / total)
}
