package peakride.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import peakride.android.shizuku.ShizukuManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.settings.rememberSetting
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.glass.DeviceStatusStrip
import peakride.android.ui.glass.EmptyState
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.MetricTile
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.glass.PeakGraph
import peakride.android.ui.tokens.PeakTokens
import peakride.core.performance.BottleneckAnalyzer
import peakride.core.thermal.ThermalEngine

/**
 * Device diagnostics. Values come straight from [LiveMetrics]; anything the platform did not
 * report stays "Unavailable". No estimated numbers, no synthetic score.
 */
@Composable
fun PerformanceScreen(modifier: Modifier = Modifier) {
    val t = LiveMetrics.state.value
    val thermal = t.thermalSeverity?.let {
        ThermalEngine.classify(null, null, null, null, false, it).name.replace('_', ' ')
    } ?: NA
    val assessment = BottleneckAnalyzer.analyze(t)
    var rawTelemetry by rememberSetting("advanced.rawTelemetry", false)
    val hasAnyData = t.cpuUtilPercent != null || t.ramTotalBytes != null || t.batteryPercent != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        DeviceStatusStrip(
            items = listOf(
                "SAMPLING" to if (hasAnyData) "LIVE" else "WAITING",
                "FRAME DATA" to if (t.frameDataAvailable) "AVAILABLE" else "UNAVAILABLE",
                "THERMAL" to thermal
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (!hasAnyData) {
            EmptyState(
                title = "WAITING FOR TELEMETRY",
                message = "The device has not returned a reading yet. PeakRide samples on a background " +
                    "thread and publishes only what Android reports — nothing is filled in.",
                actionLabel = null,
                onAction = null
            )
            return@Column
        }

        GlassSection(title = "Live resource use", subtitle = "Read from the platform right now") {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "CPU",
                    value = t.cpuUtilPercent?.let { String.format(java.util.Locale.ROOT, "%.0f", it) } ?: "—",
                    unit = if (t.cpuUtilPercent != null) "%" else null,
                    status = if (t.cpuUtilPercent != null) "Measured" else "Unavailable",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "GPU",
                    value = t.gpuUtilPercent?.let { String.format(java.util.Locale.ROOT, "%.0f", it) } ?: "—",
                    unit = if (t.gpuUtilPercent != null) "%" else null,
                    status = if (t.gpuUtilPercent != null) "Measured" else "Unavailable",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "RAM USED",
                    value = t.ramUsedPercent().removeSuffix("%").let { if (it == NA) "—" else it },
                    unit = if (t.ramUsedPercent() != NA) "%" else null,
                    status = if (t.ramUsedPercent() != NA) "Measured" else "Unavailable",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "STORAGE I/O",
                    value = t.storageIoBytesPerSec?.let {
                        String.format(java.util.Locale.ROOT, "%.1f", it / 1024.0 / 1024.0)
                    } ?: "—",
                    unit = if (t.storageIoBytesPerSec != null) "MB/s" else null,
                    status = if (t.storageIoBytesPerSec != null) "Measured" else "Unavailable",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Thermals & power", subtitle = "Thermal protection is never disabled") {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "BATTERY TEMP",
                    value = t.batteryTempC?.let { String.format(java.util.Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (t.batteryTempC != null) "°C" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "THERMAL STATE",
                    value = thermal,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "BATTERY",
                    value = t.batteryPercent?.let { String.format(java.util.Locale.ROOT, "%.0f", it) } ?: "—",
                    unit = if (t.batteryPercent != null) "%" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "CHARGING",
                    value = t.charging?.let { if (it) "Yes" else "No" } ?: "—",
                    status = if (t.charging != null) "Measured" else "Unavailable",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Frame timing", subtitle = "Requires Shizuku and a detected foreground game") {
            PeakGraph(
                points = emptyList(),
                title = "FPS TIMELINE",
                emptyMessage = "Frame samples appear while a game is detected in the foreground with Shizuku granted."
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "AVERAGE",
                    value = t.fps?.let { String.format(java.util.Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (t.fps != null) "FPS" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "FRAME TIME",
                    value = t.frameTimeMs?.let { String.format(java.util.Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (t.frameTimeMs != null) "ms" else null,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "1% LOW",
                    value = t.frameP1LowMs?.let { String.format(java.util.Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (t.frameP1LowMs != null) "ms" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "0.1% LOW",
                    value = t.frameP01LowMs?.let { String.format(java.util.Locale.ROOT, "%.1f", it) } ?: "—",
                    unit = if (t.frameP01LowMs != null) "ms" else null,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (t.frameDataAvailable) {
                    "Frame timing is read from dumpsys gfxinfo through Shizuku while a detected game is in the foreground."
                } else {
                    "Frame timing needs Shizuku permission and a detected foreground game. Without them it stays " +
                        "Unavailable — PeakRide never estimates frame rates."
                },
                color = PeakTokens.Color.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Display & network", subtitle = "Platform-reported link quality") {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "REFRESH RATE",
                    value = t.refreshRateHz?.let { String.format(java.util.Locale.ROOT, "%.0f", it) } ?: "—",
                    unit = if (t.refreshRateHz != null) "Hz" else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "PING",
                    value = t.pingMs?.let { String.format(java.util.Locale.ROOT, "%.0f", it) } ?: "—",
                    unit = if (t.pingMs != null) "ms" else null,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "PeakRide intelligence", subtitle = "Bottleneck assessment from current telemetry") {
            PeakGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.14f, cornerRadius = 16f),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(15.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(PeakTokens.Color.AccentPrimary, CircleShape)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = assessment.bottleneck.name.replace('_', ' '),
                            color = PeakTokens.Color.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${assessment.confidencePercent}% CONFIDENCE",
                            color = PeakTokens.Color.TextMuted,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (assessment.evidence.isEmpty()) {
                            "No single bottleneck dominates the current sample."
                        } else {
                            assessment.evidence.joinToString(" · ")
                        },
                        color = PeakTokens.Color.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        PeakTerminalPanel()

        if (rawTelemetry) {
            Spacer(modifier = Modifier.height(18.dp))
            GlassSection(
                title = "Raw snapshot",
                subtitle = "Every tracked field, exactly as the sampler returned it"
            ) {
                RawField("fps", t.fps?.toString())
                RawField("frameTimeMs", t.frameTimeMs?.toString())
                RawField("frameP1LowMs", t.frameP1LowMs?.toString())
                RawField("frameP01LowMs", t.frameP01LowMs?.toString())
                RawField("frameDataAvailable", t.frameDataAvailable.toString())
                RawField("cpuUtilPercent", t.cpuUtilPercent?.toString())
                RawField("gpuUtilPercent", t.gpuUtilPercent?.toString())
                RawField("ramUsedBytes", t.ramUsedBytes?.toString())
                RawField("ramTotalBytes", t.ramTotalBytes?.toString())
                RawField("batteryPercent", t.batteryPercent?.toString())
                RawField("batteryTempC", t.batteryTempC?.toString())
                RawField("thermalSeverity", t.thermalSeverity?.toString())
                RawField("refreshRateHz", t.refreshRateHz?.toString())
                RawField("pingMs", t.pingMs?.toString())
                RawField("storageIoBytesPerSec", t.storageIoBytesPerSec?.toString())
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "PeakRide never shows a performance score without measured session data, and never " +
                "disables thermal protection to gain a number.",
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun PeakTerminalPanel() {
    var command by remember { mutableStateOf("help") }
    var output by remember { mutableStateOf("PeakRide Command Core\nRead-only diagnostic shell. Type help to list commands.") }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    GlassSection(title = "Command Core", subtitle = "Shizuku-backed diagnostic terminal · allowlisted commands") {
        Text(
            text = "${if (ShizukuManager.shellReady) "● SHELL CONNECTED" else "○ SHELL NOT CONNECTED"}  ·  ${if (ShizukuManager.isRoot) "ROOT" else "SHELL / APP"}",
            color = if (ShizukuManager.shellReady) PeakTokens.Color.Success else PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Color(0xFF080D14), RoundedCornerShape(12.dp)).padding(12.dp)
        ) {
            Text(
                text = output,
                color = androidx.compose.ui.graphics.Color(0xFF9FE3B1),
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }
        TextField(
            value = command,
            onValueChange = { command = it.take(160) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("peakride@android:~$") }
        )
        Button(
            onClick = {
                if (!running) {
                    running = true
                    val requested = command
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { ShizukuManager.executeTerminalCommand(requested) }
                        output = "> $requested\n$result"
                        running = false
                    }
                }
            },
            enabled = !running,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = PeakTokens.Color.AccentPrimary)
        ) {
            Text(if (running) "RUNNING…" else "EXECUTE DIAGNOSTIC")
        }
        Text(
            text = "This terminal intentionally rejects arbitrary shell scripts and destructive commands. Optimization actions require a separate capability check and confirmation.",
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            lineHeight = 14.sp
        )
    }
}

@Composable
private fun RawField(name: String, value: String?) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value ?: "null",
            color = if (value != null) PeakTokens.Color.TextPrimary else PeakTokens.Color.TextMuted,
            fontSize = 10.sp
        )
    }
}
