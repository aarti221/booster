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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.glass.EmptyState
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens
import peakride.core.report.SessionReport
import java.util.Locale

/** Session history. Scores come from measured frame data; unscored sessions say so. */
@Composable
fun SessionReportsScreen(
    modifier: Modifier = Modifier,
    reports: List<SessionReport> = emptyList(),
    onOpen: (SessionReport) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 20.dp)
    ) {
        if (reports.isEmpty()) {
            EmptyState(
                title = "NO SESSIONS YET",
                message = "PeakRide records a session report only after a detected game has produced " +
                    "measured telemetry. Start a game to begin history.",
                actionLabel = null,
                onAction = null
            )
        } else {
            reports.forEach { report ->
                SessionReportCard(report = report, onOpen = { onOpen(report) })
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SessionReportCard(report: SessionReport, onOpen: () -> Unit) {
    val scored = report.frameDataAvailable && report.performanceScore > 0
    val scoreColor = when {
        !scored -> PeakTokens.Color.TextMuted
        report.performanceScore >= 80 -> PeakTokens.Color.Success
        report.performanceScore >= 55 -> PeakTokens.Color.Warning
        else -> PeakTokens.Color.Danger
    }
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.18f, cornerRadius = 18f),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(15.dp),
        onClick = onOpen
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Insights,
                    contentDescription = null,
                    tint = PeakTokens.Color.AccentPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.size(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.gameName ?: "Unidentified game",
                        color = PeakTokens.Color.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatDuration(report.durationMs),
                        color = PeakTokens.Color.TextMuted,
                        fontSize = 10.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (scored) report.performanceScore.toString() else "—",
                        color = scoreColor,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (scored) "SCORE" else "UNSCORED",
                        color = PeakTokens.Color.TextMuted,
                        fontSize = 8.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SessionStat("AVG", report.averageFps?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—", "FPS")
                SessionStat("1% LOW", report.onePercentLow?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—", "FPS")
                SessionStat("TEMP", report.peakTempC?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—", "°C")
                SessionStat("DROPS", report.majorDrops.toString(), "")
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = report.primaryBottleneck.replace('_', ' '),
                    color = PeakTokens.Color.TextSecondary,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "VIEW",
                    onClick = onOpen,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(0.36f)
                )
            }
        }
    }
}

@Composable
private fun SessionStat(label: String, value: String, unit: String) {
    Column {
        Text(label, color = PeakTokens.Color.TextMuted, fontSize = 8.sp, letterSpacing = 0.8.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (unit.isNotEmpty() && value != "—") {
                Text(" $unit", color = PeakTokens.Color.TextMuted, fontSize = 8.sp)
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000
    if (totalMinutes < 60) return "$totalMinutes min"
    return String.format(Locale.ROOT, "%dh %02dm", totalMinutes / 60, totalMinutes % 60)
}
