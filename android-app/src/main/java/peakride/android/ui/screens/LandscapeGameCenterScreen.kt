package peakride.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import peakride.android.gamedetection.AndroidGameDetector
import peakride.android.overlay.PeakRideOverlayService
import peakride.android.settings.SettingsStore
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.glass.*
import peakride.android.ui.tokens.PeakTokens
import peakride.core.games.GameProfile

/** Landscape-first game command center. When PeakRide itself is foreground, show a launchable
 * library instead of claiming that the game underneath is foreground. */
@Composable
fun LandscapeGameCenterScreen(modifier: Modifier = Modifier, onExit: () -> Unit = {}) {
    val context = LocalContext.current
    val t = LiveMetrics.state.value
    val foregroundGame = LiveMetrics.gameState.value
    var boost by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var launchMessage by remember { mutableStateOf<String?>(null) }
    val installedGames by produceState<List<GameProfile>>(emptyList(), refreshKey) {
        value = withContext(Dispatchers.IO) {
            runCatching { AndroidGameDetector(context.applicationContext).installedGames() }.getOrDefault(emptyList())
        }
    }
    val overlayAllowed = remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    Row(modifier.fillMaxSize().background(PeakTokens.Color.BackgroundDark).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(205.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("PEAKRIDE", color = PeakTokens.Color.AccentPrimary, fontSize = 20.sp)
            Text("NEXUS GAME COMMAND CENTER", color = PeakTokens.Color.TextMuted, fontSize = 9.sp, letterSpacing = 1.2.sp)
            GlassButton("EXIT GAME MODE", onClick = onExit, primary = false, modifier = Modifier.fillMaxWidth())
            Text(foregroundGame?.name ?: "GAME LAUNCHER", color = PeakTokens.Color.TextPrimary, fontSize = 13.sp)
            Text(
                if (foregroundGame != null) "Foreground game detected"
                else "Choose a game below to launch. PeakRide cannot see a game behind its own foreground screen.",
                color = PeakTokens.Color.TextMuted, fontSize = 10.sp, lineHeight = 14.sp
            )
            GlassButton("RESCAN LIBRARY  ↻", { refreshKey++ }, primary = false, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Refresh)
            if (!overlayAllowed.value) {
                GlassButton("ENABLE FLOATING HUD", {
                    runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) }
                }, primary = false, modifier = Modifier.fillMaxWidth())
            }
            launchMessage?.let { Text(it, color = PeakTokens.Color.AccentPrimary, fontSize = 10.sp) }
        }
        Spacer(Modifier.width(12.dp))
        PeakGlassSurface(spec = GlassSpec(material = GlassMaterial.LIQUID, depth = GlassDepth.HOLOGRAPHIC, glow = .55f), contentPadding = PaddingValues(16.dp), modifier = Modifier.width(290.dp).fillMaxHeight()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                PeakCore(active = boost, value = if (boost) "MAX" else "READY", label = "BOOST", sublabel = foregroundGame?.name ?: "SELECT GAME", coreSize = 165.dp, reducedMotion = false, quality = EffectQuality.HIGH)
                Spacer(Modifier.height(10.dp))
                GlassButton(if (boost) "BOOST PROFILE ACTIVE" else "ACTIVATE PERFORMANCE PROFILE", { boost = !boost }, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Bolt)
                Spacer(Modifier.height(10.dp))
                Text("Advanced mode: only supported actions should be enabled by the capability engine.", color = PeakTokens.Color.TextMuted, fontSize = 9.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(label = "FPS", value = t.fps?.let { "%.0f".format(it) } ?: "—", unit = if (t.frameDataAvailable) "Measured" else "Needs frame access", modifier = Modifier.weight(1f))
                MetricTile(label = "FRAME", value = t.frameTimeMs?.let { "%.1f ms".format(it) } ?: "—", unit = "Frame time", modifier = Modifier.weight(1f))
                MetricTile(label = "CPU", value = t.cpuUtilPercent?.let { "%.0f%%".format(it) } ?: "—", unit = "System load", modifier = Modifier.weight(1f))
                MetricTile(label = "TEMP", value = t.batteryTempC?.let { "%.1f°C".format(it) } ?: "—", unit = "Battery", modifier = Modifier.weight(1f))
            }
            GlassSection(title = "YOUR GAME LIBRARY", subtitle = "Tap a title to launch it and start your gaming session") {
                if (installedGames.isEmpty()) {
                    Text("No games found yet. Check app visibility permissions or rescan.", color = PeakTokens.Color.TextMuted, fontSize = 11.sp)
                } else {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        installedGames.forEach { game ->
                            PeakGlassSurface(
                                modifier = Modifier.width(150.dp).height(94.dp).clickable {
                                    val intent = context.packageManager.getLaunchIntentForPackage(game.packageOrExecutable)
                                    if (intent == null) launchMessage = "Launch intent unavailable for ${game.name}"
                                    else {
                                        launchMessage = "Launching ${game.name}…"
                                        runCatching {
                                            if (overlayAllowed.value && SettingsStore.getBoolean(context, "overlay.overlay", true)) {
                                                ContextCompat.startForegroundService(context, Intent(context, PeakRideOverlayService::class.java))
                                            }
                                            context.startActivity(intent)
                                        }.onFailure { launchMessage = "Launch failed: ${it.message ?: "Android blocked it"}" }
                                    }
                                },
                                spec = GlassSpec(depth = GlassDepth.RAISED, glow = .18f), contentPadding = PaddingValues(10.dp)
                            ) {
                                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                    Icon(Icons.Filled.Gamepad, contentDescription = null, tint = PeakTokens.Color.AccentPrimary)
                                    Text(game.name, color = PeakTokens.Color.TextPrimary, fontSize = 11.sp, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
            GlassSection(title = "QUICK ACCESS", subtitle = "Open the dedicated controls; unavailable device actions are not simulated") {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassButton("PERFORMANCE", {}, primary = false, modifier = Modifier.weight(1f), icon = Icons.Filled.Speed)
                    GlassButton("GYRO CENTER", {}, primary = false, modifier = Modifier.weight(1f), icon = Icons.Filled.Gamepad)
                    GlassButton("GAME PROFILE", {}, primary = false, modifier = Modifier.weight(1f))
                }
            }
            Text("FPS/frame metrics require Usage Access plus supported frame diagnostics. GPU load is not exposed on many Android devices.", color = PeakTokens.Color.TextMuted, fontSize = 9.sp)
        }
    }
}
