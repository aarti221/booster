package peakride.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

private const val HISTORY_SIZE = 60
private val cpuHistory = mutableStateListOf<Float>()
private val gpuHistory = mutableStateListOf<Float>()

private fun MutableList<Float>.pushCapped(v: Float) {
    add(v)
    while (size > HISTORY_SIZE) removeAt(0)
}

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

    // Rolling load history for the CPU/GPU graphs. Only real readings are recorded.
    LaunchedEffect(t.timestampMs) {
        t.cpuUtilPercent?.let { cpuHistory.pushCapped(it.toFloat().coerceIn(0f, 100f)) }
        t.gpuUtilPercent?.let { gpuHistory.pushCapped(it.toFloat().coerceIn(0f, 100f)) }
    }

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

    val gpuSource = ShizukuManager.gpuSource
    val gpuBadge = when {
        t.gpuUtilPercent == null -> "UNAVAILABLE"
        gpuSource?.startsWith("estimate") == true -> "ESTIMATE"
        else -> "MEASURED"
    }
    val shellLine = if (ShizukuManager.shellReady) "SHELL READY" else if (ShizukuManager.isAvailable) "CONNECTING" else "SHELL OFFLINE"
    val overlayLine = if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context)) "OVERLAY OK" else "OVERLAY NEEDS PERMISSION"

    Row(
        modifier
            .fillMaxSize()
            .background(PeakTokens.Color.BackgroundDark)
            .drawBehind {
                drawRect(Brush.radialGradient(
                    listOf(Color(0x2A7FD4FF), Color.Transparent),
                    center = Offset(size.width * 0.78f, 0f), radius = size.width * 0.65f))
                drawRect(Brush.radialGradient(
                    listOf(Color(0x22B18CFF), Color.Transparent),
                    center = Offset(0f, size.height), radius = size.width * 0.45f))
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ── Left rail ─────────────────────────────────────────────────────────
        Column(Modifier.width(172.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("PEAKRIDE", color = PeakTokens.Color.AccentPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("NEXUS / GAME COMMAND", color = PeakTokens.Color.TextMuted, fontSize = 8.sp, letterSpacing = 1.sp, maxLines = 1)
            ActionChip("EXIT GAME MODE", onExit, Modifier.fillMaxWidth().height(34.dp), accent = PeakTokens.Color.Danger)
            Spacer(Modifier.height(2.dp))
            RailLabel("FOREGROUND")
            Text(foregroundGame?.name ?: "Not detected", color = PeakTokens.Color.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            RailLabel("SELECTED GAME")
            Text(selectedGame?.name ?: "Choose from library", color = PeakTokens.Color.AccentPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(scanState, color = PeakTokens.Color.TextMuted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ActionChip("RESCAN LIBRARY", { scanKey++ }, Modifier.fillMaxWidth().height(34.dp))
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(if (ShizukuManager.shellReady) PeakTokens.Color.Success else PeakTokens.Color.Warning))
                Spacer(Modifier.width(6.dp))
                Text(shellLine, color = PeakTokens.Color.TextSecondary, fontSize = 9.sp, letterSpacing = .8.sp, maxLines = 1)
            }
            Text(overlayLine, color = PeakTokens.Color.TextMuted, fontSize = 9.sp, letterSpacing = .8.sp, maxLines = 1)
            ActionChip("GAME LIBRARY", { onNavigate(NavDestination.GAMES) }, Modifier.fillMaxWidth().height(34.dp))
        }

        Spacer(Modifier.width(10.dp))

        // ── Nexus core ────────────────────────────────────────────────────────
        PeakGlassSurface(
            spec = GlassSpec(material = GlassMaterial.LIQUID, depth = GlassDepth.HOLOGRAPHIC, glow = .55f),
            contentPadding = PaddingValues(10.dp), modifier = Modifier.width(236.dp).fillMaxHeight()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
                PeakCore(active = boostBusy, value = if (boostBusy) "RUN" else "READY", label = "NEXUS CORE", sublabel = selectedGame?.name ?: "SELECT A GAME", coreSize = 120.dp, reducedMotion = false, quality = EffectQuality.HIGH)
                Spacer(Modifier.height(6.dp))
                Text(boostState, color = PeakTokens.Color.TextSecondary, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 6, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.weight(1f))
                ActionChip(if (boostBusy) "APPLYING…" else "APPLY PERFORMANCE", {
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
                            val results = withContext(Dispatchers.IO) { ShizukuManager.applyAndVerifyBoost(target.packageOrExecutable) }
                            boostState = results
                            boostBusy = false
                        }
                    }
                }, Modifier.fillMaxWidth().height(40.dp), accent = PeakTokens.Color.AccentPrimary, filled = true, icon = Icons.Filled.Bolt)
                Spacer(Modifier.height(6.dp))
                ActionChip("RESTORE STANDARD MODE", {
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
                }, Modifier.fillMaxWidth().height(34.dp))
            }
        }

        Spacer(Modifier.width(10.dp))

        // ── Live telemetry ────────────────────────────────────────────────────
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LoadPanel(
                title = "CPU", percent = t.cpuUtilPercent, history = cpuHistory.toList(),
                accent = PeakTokens.Color.AccentPrimary, badge = if (t.cpuUtilPercent == null) "UNAVAILABLE" else "SYSTEM LOAD",
                stats = listOfNotNull(
                    t.cpuFreqMhz?.let { "%.0f MHz".format(it) },
                    t.cpuTempC?.let { "%.0f°C".format(it) }
                ),
                modifier = Modifier.fillMaxWidth().height(118.dp)
            )
            LoadPanel(
                title = "GPU", percent = t.gpuUtilPercent, history = gpuHistory.toList(),
                accent = PeakTokens.Color.AccentSecondary, badge = gpuBadge,
                stats = listOfNotNull(
                    t.gpuFreqMhz?.let { "%.0f MHz".format(it) },
                    t.gpuTempC?.let { "%.0f°C".format(it) }
                ),
                modifier = Modifier.fillMaxWidth().height(118.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatChip("FPS", t.fps?.let { "%.0f".format(it) } ?: "—", Modifier.weight(1f))
                StatChip("FRAME", t.frameTimeMs?.let { "%.1f ms".format(it) } ?: "—", Modifier.weight(1f))
                StatChip("BATTERY", t.batteryTempC?.let { "%.1f°C".format(it) } ?: "—", Modifier.weight(1f))
                StatChip("RAM", if (t.ramUsedBytes != null && (t.ramTotalBytes ?: 0L) > 0L) "%.0f%%".format(t.ramUsedBytes!! * 100.0 / t.ramTotalBytes!!) else "—", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (games.isEmpty()) {
                    Text("No games listed yet — tap RESCAN LIBRARY", color = PeakTokens.Color.TextMuted, fontSize = 10.sp, modifier = Modifier.padding(vertical = 18.dp))
                }
                games.forEach { game ->
                    val active = selectedGame?.packageOrExecutable == game.packageOrExecutable
                    PeakGlassSurface(
                        modifier = Modifier.width(138.dp).height(60.dp).clickable { selectedGame = game; boostState = "${game.name} selected" },
                        spec = GlassSpec(depth = if (active) GlassDepth.HOLOGRAPHIC else GlassDepth.RAISED, glow = if (active) .4f else .08f),
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                            Text(game.name, color = if (active) PeakTokens.Color.AccentPrimary else PeakTokens.Color.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (active) "SELECTED" else "TAP TO SELECT", color = PeakTokens.Color.TextMuted, fontSize = 8.sp, maxLines = 1)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ActionChip("PERFORMANCE", { onNavigate(NavDestination.BOOST) }, Modifier.weight(1f).height(36.dp))
                ActionChip("GYRO", onOpenGyro, Modifier.weight(1f).height(36.dp))
                ActionChip("PROFILE", onOpenProfiles, Modifier.weight(1f).height(36.dp))
                ActionChip("LAUNCH", { launchSelectedGame() }, Modifier.weight(1f).height(36.dp), accent = PeakTokens.Color.Success, filled = true, icon = Icons.Filled.Gamepad)
            }
        }
    }
}

@Composable private fun RailLabel(text: String) {
    Text(text, color = PeakTokens.Color.TextMuted, fontSize = 8.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold)
}

/** Single-line glass action button. Never wraps its label, unlike a wrapped multi-word GlassButton. */
@Composable private fun ActionChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = PeakTokens.Color.AccentPrimary,
    filled: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    PeakGlassSurface(
        modifier = modifier,
        spec = GlassSpec(depth = if (filled) GlassDepth.HOLOGRAPHIC else GlassDepth.RAISED, glow = if (filled) .45f else .08f),
        contentPadding = PaddingValues(horizontal = 6.dp),
        onClick = onClick
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text, color = if (filled) accent else PeakTokens.Color.TextPrimary,
                fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .6.sp,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Clip
            )
        }
    }
}

/** Wide rectangular live-load panel: big percentage, load bar, details and a rolling graph. */
@Composable private fun LoadPanel(
    title: String,
    percent: Double?,
    history: List<Float>,
    accent: Color,
    badge: String,
    stats: List<String>,
    modifier: Modifier = Modifier
) {
    val frac by animateFloatAsState(((percent ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f), tween(450), label = "load")
    val tint = when {
        percent == null -> PeakTokens.Color.TextMuted
        percent >= 90.0 -> PeakTokens.Color.Danger
        percent >= 75.0 -> PeakTokens.Color.Warning
        else -> accent
    }
    PeakGlassSurface(modifier, GlassSpec(depth = GlassDepth.RAISED, glow = .2f), contentPadding = PaddingValues(10.dp)) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(124.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(accent))
                    Spacer(Modifier.width(6.dp))
                    Text(title, color = PeakTokens.Color.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(percent?.let { "%.0f".format(it) } ?: "—", color = tint, fontSize = 30.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
                    if (percent != null) Text("%", color = PeakTokens.Color.TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
                }
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x22FFFFFF))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundedCornerShape(3.dp)).background(tint))
                }
                Text(if (stats.isEmpty()) "No sensor data" else stats.joinToString("  ·  "), color = PeakTokens.Color.TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(Color(0x14000000))) {
                LoadGraph(history, accent, Modifier.fillMaxSize())
                Text(badge, color = if (badge == "ESTIMATE") PeakTokens.Color.Warning else PeakTokens.Color.TextMuted, fontSize = 8.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                if (history.size < 2) {
                    Text("Waiting for samples", color = PeakTokens.Color.TextMuted, fontSize = 9.sp, modifier = Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

@Composable private fun LoadGraph(points: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        listOf(0.25f, 0.5f, 0.75f).forEach { drawLine(Color(0x14FFFFFF), Offset(0f, h * it), Offset(w, h * it), 1f) }
        if (points.size < 2) return@Canvas
        val step = w / (HISTORY_SIZE - 1)
        val startX = w - step * (points.size - 1)
        fun y(v: Float) = h - (v.coerceIn(0f, 100f) / 100f) * (h - 6f) - 3f
        val line = Path()
        val fill = Path()
        points.forEachIndexed { i, v ->
            val x = startX + i * step
            if (i == 0) { line.moveTo(x, y(v)); fill.moveTo(x, h); fill.lineTo(x, y(v)) }
            else { line.lineTo(x, y(v)); fill.lineTo(x, y(v)) }
        }
        fill.lineTo(w, h)
        fill.close()
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = .35f), Color.Transparent)))
        drawPath(line, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, 3.5.dp.toPx(), Offset(w, y(points.last())))
    }
}

@Composable private fun StatChip(label: String, value: String, modifier: Modifier = Modifier) {
    PeakGlassSurface(modifier.height(60.dp), GlassSpec(depth = GlassDepth.RAISED, glow = .1f), contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)) {
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
            Text(label, color = PeakTokens.Color.TextMuted, fontSize = 8.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(value, color = PeakTokens.Color.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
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
