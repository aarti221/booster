package peakride.android.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color

/**
 * Performance advisor: PEAKRIDE INTELLIGENCE panel with diagnosis, confidence and a derived
 * recommendation. Recommendations are derived from the assessed bottleneck only; insufficient
 * telemetry never produces a diagnosis.
 */
@Composable
fun PerformanceAdvisorCard(
    bottleneck: String,
    confidence: Int,
    evidence: List<String>,
    insufficient: Boolean,
    onViewDetails: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PeakTokens.Color.SurfaceGlassLight, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .border(1.dp, PeakTokens.Color.GlassBorder, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .padding(16.dp)
    ) {
        Text(
            text = "PEAKRIDE INTELLIGENCE",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = PeakTokens.Type.Caption,
                color = Color.TextMuted,
                letterSpacing = 2.sp
            )
        )
        StatusPill(
            status = if (insufficient) PeakStatus.ANALYZING else PeakStatus.OPTIMAL,
            label = if (insufficient) "ANALYZING PERFORMANCE" else "DIAGNOSIS READY"
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = if (insufficient) "Insufficient telemetry" else bottleneck.replace('_', ' '),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = PeakTokens.Type.Title,
                color = Color.TextPrimary
            )
        )
        Spacer(modifier = Modifier.size(4.dp))
        Text(
            text = if (insufficient) {
                "PeakRide needs more measured game telemetry before it can diagnose a bottleneck."
            } else {
                "Confidence ${confidence}% · ${evidence.joinToString(" · ")}"
            },
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = PeakTokens.Type.Caption,
                color = Color.TextSecondary
            )
        )
        if (!insufficient) {
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = recommendation(bottleneck),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = PeakTokens.Type.Caption,
                    color = Color.AccentPrimary
                )
            )
        }
        Spacer(modifier = Modifier.size(8.dp))
        Button(onClick = onViewDetails) {
            Text(text = "VIEW DETAILS")
        }
    }
}

private fun recommendation(bottleneck: String): String = when (bottleneck) {
    "GPU_BOUND" -> "GPU headroom detected. Increasing graphics quality may be possible."
    "CPU_BOUND" -> "CPU headroom detected. Reducing background load may improve sustained frame rate."
    "THERMAL_BOUND" -> "Thermal control engaged. Reducing sustained load before further optimization."
    "RAM_BOUND" -> "Memory pressure detected. Closing background workloads may help."
    "BATTERY_BOUND" -> "Battery pressure detected. Performance may be limited by power budget."
    "NETWORK_BOUND" -> "Network latency or loss elevated. Reducing quality may stabilize frame pacing."
    "DISPLAY_BOUND" -> "Display pipeline limited. Refresh or resolution changes may help."
    "STORAGE_IO_BOUND" -> "Storage I/O pressure detected. Game loading and stutter may relate."
    "INPUT_BOUND" -> "Input-driven pacing detected. Optimizing input sampling may help."
    "MIXED" -> "Mixed bottleneck profile; prioritize the dominant component."
    else -> "No significant bottleneck detected. Keep monitoring."
}
