package peakride.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import peakride.android.gamedetection.AndroidGameDetector
import peakride.android.overlay.PeakRideOverlayService
import peakride.android.shizuku.ShizukuManager
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.glass.*
import peakride.android.ui.nav.NavDestination
import peakride.android.ui.tokens.PeakTokens
import peakride.core.games.GameProfile

/** Landscape-first Game Command Center. Game selection is distinct from foreground detection. */
@Composable
fun LandscapeGameCenterScreen(
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {},
    onNavigate: (NavDestination) -> Unit = {},
    onOpenGyro: () -> Unit = {},
    onOpenProfiles: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = LiveMetrics.state.value
    val foregroundGame = LiveMetrics.gameState.value
    var games by remember { mutableStateOf<List<GameProfile>>(emptyList()) }
    var selectedGame by remember { mutableStateOf<GameProfile?>(null) }
    var scanState by remember { mutableStateOf("Scanning installed games…") }
    var boostState by remember { mutableStateOf("Select a game to prepare its profile") }
    var boostBusy by remember { mutableStateOf(false) }
    var scanKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(scanKey) {
        scanState = "Scanning installed games…"
        val result = withContext(Dispatchers.IO) {
            runCatching { AndroidGameDetector(context.applicationContext).installedGames() }
        }
        games = result.getOrDefault(emptyList())
        scanState = when {
            result.isFailure -> "Game scan failed: ${result.exceptionOrNull()?.javaClass?.simpleName ?: "unknown error"}"
            games.isEmpty() -> "No games found. Check Android app visibility and rescan."
            else -> "${games.size} installed games available"
        }
        if (selectedGame == null) selectedGame = games.firstOrNull()
    }

    fun launchSelectedGame() {
        val target = selectedGame ?: return
        val intent = context.packageManager.getLaunchIntentForPackage(target.packageOrExecutable)
        if (intent == null) {
            boostState = "Android did not provide a launch intent for ${target.name}"
            return
        }
        val overlayAllowed = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context)
        if (overlayAllowed) {
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, PeakRideOverlayService::class.java))
            }.onFailure { boostState = "Game launch ready; overlay could not start: ${it.message}" }
        } else {
            boostState = "Allow display-over-other-apps to enable the in-game HUD"
            runCatching {
                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onSuccess { boostState = "Launching ${target.name}" }
            .onFailure { boostState = "Launch failed: ${it.message ?: "Android blocked launch"}" }
    }

    Row(
        modifier.fillMaxSize().background(PeakTokens.Color.BackgroundDark).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(190.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("PEAKRIDE", color = PeakTokens.Color.AccentPrimary, fontSize = 21.sp, fontWeight = FontWeight.Black)
            Text("NEXUS  /  GAME COMMAND", color = PeakTokens.Color.TextMuted, fontSize = 9.sp, letterSpacing = 1.1.sp)
            GlassButton("EXIT GAME MODE", onClick = onExit, primary = false, modifier = Modifier.fillMaxWidth())
            Text("FOREGROUND", color = PeakTokens.Color.TextMuted, fontSize = 9.sp)
            Text(foregroundGame?.name ?: "Not detected", color = PeakTokens.Color.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("SELECTED GAME", color = PeakTokens.Color.TextMuted, fontSize = 9.sp)
            Text(selectedGame?.name ?: "Choose from library", color = PeakTokens.Color.AccentPrimary, fontSize = 12.sp)
            Text(scanState, color = PeakTokens.Color.TextMuted, fontSize = 9.sp)
            GlassButton("↻  RESCAN LIBRARY", { scanKey++ }, primary = false, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Refresh)
            Spacer(Modifier.weight(1f))
            GlassButton("OPEN GAME LIBRARY", { onNavigate(NavDestination.GAMES) }, primary = false, modifier = Modifier.fillMaxWidth())
        }

        Spacer(Modifier.width(10.dp))
        PeakGlassSurface(
            spec = GlassSpec(material = GlassMaterial.LIQUID, depth = GlassDepth.HOLOGRAPHIC, glow = .55f),
            contentPadding = PaddingValues(14.dp), modifier = Modifier.width(290.dp).fillMaxHeight()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                PeakCore(active = boostBusy, value = if (boostBusy) "RUN" else "READY", label = "NEXUS CORE", sublabel = selectedGame?.name ?: "SELECT A GAME", coreSize = 158.dp, reducedMotion = false, quality = EffectQuality.HIGH)
                Spacer(Modifier.height(8.dp))
                GlassButton(if (boostBusy) "APPLYING…" else "APPLY PERFORMANCE", {
                    val target = selectedGame
                    if (target == null) {
                        boostState = "Select a game first"
                    } else if (!ShizukuManager.isAvailable || !ShizukuManager.shellReady) {
                        ShizukuManager.verifyService()
                        boostState = if (ShizukuManager.isAvailable) "Shizuku permission granted; waiting for shell service" else "Shizuku permission or binder unavailable"
                    } else {
                        boostBusy = true
                        boostState = "Applying supported Android game-mode operations…"
                        // Apply only allowlisted operations; each result is reported honestly.
                        scope.launch {
                            boostBusy = true
                            val results = withContext(Dispatchers.IO) {
                            val gameMode = if (Build.VERSION.SDK_INT >= 31) ShizukuManager.applyPerformanceOperation("gamemode.performance", target.packageOrExecutable) else null
                            val standby = ShizukuManager.applyPerformanceOperation("standby.active", target.packageOrExecutable)
                            buildList {
                                if (Build.VERSION.SDK_INT >= 31) add("Game Mode: ${if (gameMode?.ok == true) "applied" else "unavailable/failed"}")
                                add("Standby: ${if (standby?.ok == true) "applied" else "unavailable/failed"}")
                            }.joinToString(" · ")
                            }
                            boostState = results
                            boostBusy = false
                        }
                    }
                }, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Bolt)
                Spacer(Modifier.height(8.dp))
                Text(boostState, color = PeakTokens.Color.TextMuted, fontSize = 9.sp)
                Spacer(Modifier.weight(1f))
                GlassButton("RESTORE STANDARD MODE", {
                    val target = selectedGame
                    if (target == null || !ShizukuManager.shellReady) boostState = "Select a game and connect Shizuku first"
                    else {
                        boostBusy = true
                        scope.launch {
                            val restored = withContext(Dispatchers.IO) {
                                val gameMode = ShizukuManager.applyPerformanceOperation("gamemode.standard", target.packageOrExecutable)
                                val standby = ShizukuManager.applyPerformanceOperation("standby.working", target.packageOrExecutable)
                                gameMode?.ok == true && standby?.ok == true
                            }
                            boostState = if (restored) "Standard mode and working-set standby restored" else "One or more restore operations were unavailable or failed"
                            boostBusy = false
                        }
                    }
                }, primary = false, modifier = Modifier.fillMaxWidth())
            }
        }

        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(label = "FPS", value = t.fps?.let { "%.0f".format(it) } ?: "—", unit = if (t.frameDataAvailable) "Measured" else "Unavailable", modifier = Modifier.weight(1f))
                MetricTile(label = "FRAME", value = t.frameTimeMs?.let { "%.1f ms".format(it) } ?: "—", unit = "Measured median", modifier = Modifier.weight(1f))
                MetricTile(label = "CPU", value = t.cpuUtilPercent?.let { "%.0f%%".format(it) } ?: "—", unit = "System load", modifier = Modifier.weight(1f))
                MetricTile(label = "TEMP", value = t.batteryTempC?.let { "%.1f°C".format(it) } ?: "—", unit = "Battery sensor", modifier = Modifier.weight(1f))
            }
            Text("YOUR GAME LIBRARY", color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                games.forEach { game ->
                    val active = selectedGame?.packageOrExecutable == game.packageOrExecutable
                    PeakGlassSurface(
                        modifier = Modifier.width(155.dp).height(74.dp).clickable { selectedGame = game; boostState = "${game.name} selected" },
                        spec = GlassSpec(depth = if (active) GlassDepth.HOLOGRAPHIC else GlassDepth.RAISED, glow = if (active) .4f else .08f),
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(game.name, color = if (active) PeakTokens.Color.AccentPrimary else PeakTokens.Color.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                            Text(if (active) "SELECTED PROFILE" else "TAP TO SELECT", color = PeakTokens.Color.TextMuted, fontSize = 8.sp)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassButton("PERFORMANCE", { onNavigate(NavDestination.BOOST) }, primary = false, modifier = Modifier.weight(1f), icon = Icons.Filled.Speed)
                GlassButton("GYRO CENTER", onOpenGyro, primary = false, modifier = Modifier.weight(1f), icon = Icons.Filled.Gamepad)
                GlassButton("GAME PROFILE", onOpenProfiles, primary = false, modifier = Modifier.weight(1f))
                GlassButton("LAUNCH GAME", { launchSelectedGame() }, modifier = Modifier.weight(1f), icon = Icons.Filled.Gamepad)
            }
            GlassSection(title = "NEXUS QUICK STATUS", subtitle = "Hardware restrictions and Android permissions remain in force") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatusPod("SHIZUKU", if (ShizukuManager.shellReady) "SHELL READY" else if (ShizukuManager.isAvailable) "CONNECTING" else "OFFLINE", Modifier.weight(1f))
                    StatusPod("OVERLAY", if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context)) "ALLOWED" else "PERMISSION", Modifier.weight(1f))
                    StatusPod("THERMAL", "PROTECTED", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable private fun StatusPod(title: String, value: String, modifier: Modifier = Modifier) {
    PeakGlassSurface(modifier, GlassSpec(depth = GlassDepth.RAISED, glow = .12f), contentPadding = PaddingValues(9.dp)) {
        Column {
            Text(title, color = PeakTokens.Color.TextMuted, fontSize = 8.sp)
            Text(value, color = PeakTokens.Color.AccentPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}
