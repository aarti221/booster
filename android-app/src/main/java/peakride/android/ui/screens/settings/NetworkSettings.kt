package peakride.android.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import peakride.android.settings.rememberSetting
import peakride.android.telemetry.NetworkDiagnosticReport
import peakride.android.telemetry.NetworkProbe
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
import java.util.Locale

@Composable
fun NetworkSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var monitoring by rememberSetting("network.monitoring", true)
    var alerts by rememberSetting("network.alerts", true)
    var running by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<NetworkDiagnosticReport>>(emptyList()) }
    val connType = remember(context) { NetworkProbe.connectionType(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        GlassPreferenceNotice(
            text = "Ping/jitter/loss are measured from real TCP probes to 1.1.1.1:443. Game-server ping can differ. AETHER does not claim to lower ISP latency."
        )
        Text("Active Transport: $connType", color = Color.AccentPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        GlassSettingToggle("Network Monitoring", "Ping, jitter, packet loss, stability", checked = monitoring, onCheckedChange = { monitoring = it })
        GlassSettingToggle("Gaming Network Alerts", "Ping spike / loss alerts", checked = alerts, onCheckedChange = { alerts = it })
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (running) return@Button
                running = true
                scope.launch {
                    val report = withContext(Dispatchers.IO) { NetworkProbe.runDiagnosticBurst(context, 5) }
                    history = (listOf(report) + history).take(8)
                    running = false
                }
            },
            enabled = !running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (running) "PROBING 1.1.1.1:443..." else "RUN LIVE DIAGNOSTIC (5 PROBES)")
        }
        Spacer(Modifier.height(12.dp))
        GlassSection(title = "Diagnostic History", subtitle = "Real probe results") {
            if (history.isEmpty()) {
                Text("Run a diagnostic to measure latency, jitter, p95 and packet loss.", color = Color.TextSecondary, fontSize = 12.sp)
            } else {
                history.forEach { r ->
                    val s = r.internetSummary
                    val avg = s.averageLatencyMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "Unavailable"
                    val jit = s.jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "Unavailable"
                    val p95 = s.p95LatencyMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "Unavailable"
                    val loss = s.packetLossPercent?.let { String.format(Locale.US, "%.0f%%", it) } ?: "Unavailable"
                    PeakGlassSurface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.08f, cornerRadius = 14f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column {
                            Text("${r.connectionType} · ${r.endpoint}", color = Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Avg: $avg · Jitter: $jit · p95: $p95 · Loss: $loss", color = Color.TextSecondary, fontSize = 11.sp)
                            Text("Traffic: RX ${r.totalRxBytes / (1024 * 1024)} MB · TX ${r.totalTxBytes / (1024 * 1024)} MB", color = Color.TextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(PeakTokens.Spacing.Lg))
        Text("Distinguishes network lag from rendering/CPU/GPU/thermal stutter.", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextSecondary))
    }
}
