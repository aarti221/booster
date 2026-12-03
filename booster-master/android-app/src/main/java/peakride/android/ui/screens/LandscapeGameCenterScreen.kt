package peakride.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.glass.*
import peakride.android.ui.tokens.PeakTokens

/** Dedicated landscape Game Command Center; it is not a rotated portrait dashboard. */
@Composable
fun LandscapeGameCenterScreen(modifier: Modifier = Modifier, onExit: () -> Unit = {}) {
    val t = LiveMetrics.state.value
    val game = LiveMetrics.gameState.value
    var boost by remember { mutableStateOf(false) }
    Row(modifier.fillMaxSize().background(PeakTokens.Color.BackgroundDark).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(190.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("PEAKRIDE", color = PeakTokens.Color.AccentPrimary, fontSize = 20.sp)
            Text("GAME COMMAND CENTER", color = PeakTokens.Color.TextMuted, fontSize = 9.sp, letterSpacing = 1.2.sp)
            GlassButton("EXIT GAME MODE", onClick = onExit, primary = false, modifier = Modifier.fillMaxWidth())
            Text("${game?.name ?: "No game detected"}", color = PeakTokens.Color.TextPrimary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        PeakGlassSurface(spec = GlassSpec(material = GlassMaterial.LIQUID, depth = GlassDepth.HOLOGRAPHIC, glow = .55f), contentPadding = PaddingValues(16.dp), modifier = Modifier.width(300.dp).fillMaxHeight()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                PeakCore(active = boost, value = if (boost) "MAX" else "READY", label = "BOOST", sublabel = game?.name ?: "IDLE", coreSize = 170.dp, reducedMotion = false, quality = EffectQuality.HIGH)
                Spacer(Modifier.height(10.dp))
                GlassButton(if (boost) "BOOST ACTIVE" else "MAX BOOST", { boost = !boost }, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Bolt)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(label = "FPS", value = t.fps?.let { "%.0f".format(it) } ?: "—", unit = "Frame telemetry", modifier = Modifier.weight(1f))
                MetricTile(label = "FRAME", value = t.frameTimeMs?.let { "%.1f ms".format(it) } ?: "—", unit = "Median", modifier = Modifier.weight(1f))
                MetricTile(label = "CPU", value = t.cpuUtilPercent?.let { "%.0f%%".format(it) } ?: "—", unit = "Load", modifier = Modifier.weight(1f))
                MetricTile(label = "TEMP", value = t.batteryTempC?.let { "%.1f°C".format(it) } ?: "—", unit = "Battery", modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                GlassButton("PERFORMANCE", {}, primary = false, modifier = Modifier.weight(1f), icon = Icons.Filled.Speed)
                GlassButton("GYRO CENTER", {}, primary = false, modifier = Modifier.weight(1f), icon = Icons.Filled.Gamepad)
                GlassButton("GAME PROFILE", {}, primary = false, modifier = Modifier.weight(1f))
            }
            GlassSection(title = "Live Game Turbo", subtitle = "Controls are capability-gated; unsupported actions stay disabled") {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                    ToggleCard("DND", true, Modifier.weight(1f))
                    ToggleCard("HIGH REFRESH", true, Modifier.weight(1f))
                    ToggleCard("TOUCH", true, Modifier.weight(1f))
                    ToggleCard("THERMAL", true, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable private fun ToggleCard(title:String, enabled:Boolean, modifier:Modifier) {
    PeakGlassSurface(modifier, GlassSpec(depth=GlassDepth.RAISED, glow=.12f), contentPadding=PaddingValues(10.dp)) {
        Text(title, color=if(enabled) PeakTokens.Color.AccentPrimary else PeakTokens.Color.TextMuted, fontSize=9.sp, letterSpacing=.7.sp)
    }
}
