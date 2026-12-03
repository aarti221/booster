package peakride.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.glass.EmptyState
import peakride.android.ui.glass.MetricTile
import peakride.android.ui.glass.PeakCore
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.glass.PeakGraph
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.tokens.PeakTokens
import peakride.core.report.SessionReport
import java.util.Locale

/**
 * Full session report. Every number is a measured field from [SessionReport]; a field the engine
 * never measured renders as "Unavailable" instead of a zero, and a session without frame data
 * says so explicitly.
 */
@Composable
fun FullSessionReport(modifier: Modifier = Modifier, report: SessionReport? = null) {
    val r = report
    if (r == null) {
        Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
            EmptyState(
                title = "NO REPORT SELECTED",
                message = "Open a session from the history list to see its measured breakdown."
            )
        }
        return
    }

    val scored = r.frameDataAvailable && r.performanceScore > 0
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        PeakGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.22f, cornerRadius = 22f),
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PeakCore(
                        active = scored,
                        value = if (scored) r.performanceScore.toString() else "—",
                        label = if (scored) "SCORE" else "UNSCORED",
                        sublabel = r.gameName ?: "Unidentified game",
                        coreSize = 112.dp,
                        reducedMotion = true,
                        quality = peakride.android.ui.glass.EffectQuality.LOW
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatDuration(r.durationMs),
                            color = PeakTokens.Color.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SESSION LENGTH",
                            color = PeakTokens.Color.TextMuted,
                            fontSize = 8.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (scored) {
                        "Score is computed from measured frame data for this session."
                    } else {
                        "No frame-time measurement was captured for this session, so no score is shown."
                    },
                    color = PeakTokens.Color.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Frame timing", subtitle = "Measured during the session") {
            PeakGraph(
                points = emptyList(),
                title = "FPS TIMELINE",
                emptyMessage = "Per-frame samples are not retained after the session ends. Only the measured summary below is stored."
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "AVERAGE",
                    value = r.averageFps?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (r.averageFps != null) "FPS" else null,
                    status = if (r.averageFps != null) "Measured" else "Unavailable",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "MEDIAN",
                    value = r.medianFps?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (r.medianFps != null) "FPS" else null,
                    status = if (r.medianFps != null) "Measured" else "Unavailable",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "1% LOW",
                    value = r.onePercentLow?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (r.onePercentLow != null) "FPS" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "0.1% LOW",
                    value = r.pointOnePercentLow?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (r.pointOnePercentLow != null) "FPS" else null,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "MIN",
                    value = r.minFps?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (r.minFps != null) "FPS" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "MAJOR DROPS",
                    value = r.majorDrops.toString(),
                    status = "Measured",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "STUTTERS",
                    value = r.stutterCount.toString(),
                    status = "Measured",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "BELOW TARGET",
                    value = formatDuration(r.timeBelowTargetMs),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Thermals & power", subtitle = "Peak and average from the session window") {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "PEAK TEMP",
                    value = r.peakTempC?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (r.peakTempC != null) "°C" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "AVG TEMP",
                    value = r.avgTempC?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (r.avgTempC != null) "°C" else null,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "BATTERY USED",
                    value = r.batteryConsumedPercent?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (r.batteryConsumedPercent != null) "%" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "NETWORK",
                    value = r.networkQuality.replace('_', ' ').uppercase(Locale.ROOT),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Analysis", subtitle = "Bottleneck assessment from the recorded telemetry") {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "BOTTLENECK",
                    value = r.primaryBottleneck.replace('_', ' '),
                    modifier = Modifier.weight(1.4f)
                )
                MetricTile(
                    label = "CONFIDENCE",
                    value = "${r.confidencePercent}",
                    unit = "%",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            MetricTile(
                label = "FRAME DATA",
                value = if (r.frameDataAvailable) "Available" else "Unavailable",
                status = if (r.frameDataAvailable) "Measured" else "Needs Shizuku + a detected game",
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Actions", subtitle = "What the engine attempted and what was kept") {
            ActionList(
                label = "ATTEMPTED",
                items = r.optimizationActions,
                emptyText = "No optimization action was attempted in this session."
            )
            Spacer(modifier = Modifier.height(10.dp))
            ActionList(
                label = "KEPT",
                items = r.successfulActions,
                emptyText = "No action was kept."
            )
            Spacer(modifier = Modifier.height(10.dp))
            ActionList(
                label = "ROLLED BACK",
                items = r.rolledBackActions,
                emptyText = "Nothing was rolled back."
            )
        }
    }
}

@Composable
private fun ActionList(label: String, items: List<String>, emptyText: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = PeakTokens.Color.TextMuted,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (items.isEmpty()) {
            Text(
                text = emptyText,
                color = PeakTokens.Color.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        } else {
            items.forEach { item ->
                Text(
                    text = "· ${item.replace('_', ' ')}",
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000
    if (totalMinutes < 1) {
        val seconds = durationMs / 1000
        return "${seconds}s"
    }
    if (totalMinutes < 60) return "${totalMinutes}m"
    return String.format(Locale.ROOT, "%dh %02dm", totalMinutes / 60, totalMinutes % 60)
}
