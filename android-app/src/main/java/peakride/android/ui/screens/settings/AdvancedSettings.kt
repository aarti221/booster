package peakride.android.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.settings.rememberSetting
import peakride.android.shizuku.ShizukuManager
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.tokens.PeakTokens

/**
 * Advanced. Only settings that change real behaviour live here — the raw-telemetry switch is read
 * by the diagnostics screen, and the rest is a report of what this build can and cannot reach.
 */
@Composable
fun AdvancedSettings(modifier: Modifier = Modifier) {
    var rawTelemetry by rememberSetting("advanced.rawTelemetry", false)
    val context = LocalContext.current
    val snapshot = LiveMetrics.state.value
    val fields = listOf(
        "fps" to snapshot.fps?.toString(),
        "frameTimeMs" to snapshot.frameTimeMs?.toString(),
        "cpuUtilPercent" to snapshot.cpuUtilPercent?.toString(),
        "gpuUtilPercent" to snapshot.gpuUtilPercent?.toString(),
        "batteryTempC" to snapshot.batteryTempC?.toString(),
        "refreshRateHz" to snapshot.refreshRateHz?.toString(),
        "cpuFreqMhz" to snapshot.cpuFreqMhz?.toString(),
        "gpuFreqMhz" to snapshot.gpuFreqMhz?.toString(),
        "cpuTempC" to snapshot.cpuTempC?.toString(),
        "gpuTempC" to snapshot.gpuTempC?.toString(),
        "skinTempC" to snapshot.skinTempC?.toString(),
        "storageIoBytesPerSec" to snapshot.storageIoBytesPerSec?.toString(),
        "pingMs" to snapshot.pingMs?.toString()
    )
    val presentFields = fields.count { it.second != null }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        GlassSection(title = "Diagnostics", subtitle = "Controls that change what other screens show") {
            GlassSettingToggle(
                title = "Raw telemetry values",
                description = "Adds the raw field list to the Insights → Diagnostics screen. " +
                    "Useful when a reading looks wrong.",
                checked = rawTelemetry,
                onCheckedChange = { rawTelemetry = it },
                icon = Icons.Filled.Speed
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Access", subtitle = "What this build can actually reach") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Elevated shell (Shizuku)",
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = when {
                        ShizukuManager.shellReady && ShizukuManager.isRoot -> "ROOT SHELL"
                        ShizukuManager.shellReady -> "SHELL"
                        ShizukuManager.isAvailable -> "GRANTED, NOT CONNECTED"
                        else -> "NOT GRANTED"
                    },
                    color = when {
                        ShizukuManager.shellReady -> PeakTokens.Color.Success
                        ShizukuManager.isAvailable -> PeakTokens.Color.Warning
                        else -> PeakTokens.Color.TextMuted
                    },
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "Shizuku is optional and never treated as root. Without it, frame-time " +
                    "telemetry and allowlisted shell actions stay unavailable — they are not " +
                    "estimated or approximated.",
                color = PeakTokens.Color.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Telemetry coverage", subtitle = "Fields the device returned just now") {
            Text(
                text = "$presentFields of ${fields.size} tracked fields have a value at this moment.",
                color = PeakTokens.Color.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(7.dp))
            fields.forEach { (name, value) ->
                Row(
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
                        text = value ?: "unavailable",
                        color = if (value != null) PeakTokens.Color.TextPrimary else PeakTokens.Color.TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Not exposed", subtitle = "Deliberately absent rather than simulated") {
            Note(
                icon = Icons.Filled.Build,
                title = "Simulation mode",
                body = "A simulator that fabricates telemetry would undermine every measurement in " +
                    "the app, so this build does not ship one."
            )
            Spacer(modifier = Modifier.height(9.dp))
            Note(
                icon = Icons.Filled.Build,
                title = "Developer overlay",
                body = "The in-game HUD requires the overlay permission and is configured from " +
                    "Settings → Overlay. A separate debug overlay is not needed."
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Package: ${context.packageName}",
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun Note(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PeakTokens.Color.TextMuted,
                modifier = Modifier.padding(end = 8.dp).size(15.dp)
            )
            Text(
                text = title,
                color = PeakTokens.Color.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = body,
            color = PeakTokens.Color.TextSecondary,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}
