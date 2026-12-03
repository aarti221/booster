package peakride.android.ui.screens

import android.media.MediaPlayer
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ContentScale
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import peakride.android.gamedetection.AndroidGameDetector
import peakride.android.settings.SettingsStore
import peakride.android.ui.design.PeakBackground
import peakride.android.ui.glass.EffectQuality
import peakride.android.ui.glass.EmptyState
import peakride.android.ui.glass.ErrorState
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassIconButton
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.LocalGlassConfig
import peakride.android.ui.glass.PeakCore
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.nav.ZoneHeader
import peakride.android.ui.tokens.PeakTokens
import peakride.core.games.GameProfile
import java.util.Locale
import kotlin.math.abs

/**
 * Game library. Detection is the real [AndroidGameDetector] result; tapping a title plays a
 * short lock-on sequence and then launches the game through its real launch intent. Failures
 * are reported with the actual reason, never hidden.
 */
@Composable
fun GamesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val glass = LocalGlassConfig.current
    var refreshToken by remember { mutableIntStateOf(0) }
    // Scanning reads many APKs, so it runs off the main thread and never blocks composition.
    val games by produceState<List<GameProfile>>(initialValue = emptyList(), context, refreshToken) {
        value = withContext(Dispatchers.IO) {
            runCatching { AndroidGameDetector(context).installedGames() }.getOrDefault(emptyList())
        }
    }

    var lockTarget by remember { mutableStateOf<GameProfile?>(null) }
    var lockStage by remember { mutableStateOf(0) } // 0 scanning, 1 launching, 2 done
    var launchError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lockTarget) {
        val target = lockTarget ?: return@LaunchedEffect
        val launchAnim = SettingsStore.getBoolean(context, "games.launchAnim", true)
        val launchSound = SettingsStore.getBoolean(context, "games.launchSound", true)
        val player = if (launchAnim && launchSound) runCatching { MediaPlayer.create(context, peakride.android.R.raw.peakride_launch_whoosh) }.getOrNull() else null
        player?.start()
        try {
        lockStage = 0
        launchError = null
        if (launchAnim) delay(950)
        val intent = context.packageManager.getLaunchIntentForPackage(target.packageOrExecutable)
        if (intent == null) {
            launchError = "Android did not expose a launch intent for this package."
            return@LaunchedEffect
        }
        lockStage = 1
        if (launchAnim) delay(420)
        val started = runCatching { context.startActivity(intent) }.isSuccess
        if (!started) {
            launchError = "Android blocked the launch. Check that the game is still installed."
            return@LaunchedEffect
        }
        lockStage = 2
        if (launchAnim) delay(900)
        lockTarget = null
        } finally {
            player?.setOnCompletionListener { it.release() }
            if (player != null && !player.isPlaying) player.release()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        PeakBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 108.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZoneHeader(
                    title = "Games",
                    subtitle = "${games.size} titles reported by the system",
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    icon = Icons.Filled.Refresh,
                    contentDescription = "Rescan installed games",
                    onClick = { refreshToken += 1 }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (games.isEmpty()) {
                EmptyState(
                    title = "NO GAMES DETECTED",
                    message = "PeakRide only lists titles Android reports as games. If a game is installed but " +
                        "missing, it simply does not expose a game category on this build.",
                    actionLabel = "SCAN AGAIN",
                    onAction = { refreshToken += 1 }
                )
            } else {
                games.forEach { game ->
                    GlassGameCard(
                        game = game,
                        onLaunch = {
                            lockTarget = game
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tapping a title locks on, then opens the game with its own launch intent.",
                color = PeakTokens.Color.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }

        // Cinematic lock-on overlay.
        AnimatedVisibility(
            visible = lockTarget != null,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260)),
            exit = fadeOut(tween(240)) + scaleOut(targetScale = 1.02f, animationSpec = tween(240))
        ) {
            val target = lockTarget
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                if (target != null) {
                    LockOnPanel(
                        game = target,
                        stage = lockStage,
                        error = launchError,
                        reducedMotion = glass.reducedMotion,
                        quality = glass.quality,
                        onDismiss = { lockTarget = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassGameCard(game: GameProfile, onLaunch: () -> Unit) {
    val accent = gameAccent(game.packageOrExecutable)
    val context = LocalContext.current
    val appIcon = remember(game.packageOrExecutable) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(game.packageOrExecutable)
            val width = drawable.intrinsicWidth.coerceAtLeast(96)
            val height = drawable.intrinsicHeight.coerceAtLeast(96)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                drawable.setBounds(0, 0, width, height)
                drawable.draw(Canvas(bitmap))
            }.asImageBitmap()
        }.getOrNull()
    }
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.18f, cornerRadius = 20f),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(14.dp),
        onClick = onLaunch
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.10f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = "${game.name} icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.name,
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = game.packageOrExecutable,
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "TARGET ${game.targetFps} FPS · ${game.primaryBottleneck?.name?.replace('_', ' ') ?: "NO PROFILE YET"}",
                    color = PeakTokens.Color.TextSecondary,
                    fontSize = 9.sp,
                    letterSpacing = 0.7.sp
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Launch ${game.name}",
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun LockOnPanel(
    game: GameProfile,
    stage: Int,
    error: String?,
    reducedMotion: Boolean,
    quality: EffectQuality,
    onDismiss: () -> Unit
) {
    PeakGlassSurface(
        modifier = Modifier.padding(28.dp),
        spec = GlassSpec(
            material = peakride.android.ui.glass.GlassMaterial.LIQUID,
            depth = GlassDepth.HOLOGRAPHIC,
            glow = 0.65f,
            cornerRadius = 26f
        ),
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (error == null) {
                PeakCore(
                    active = true,
                    value = if (stage >= 2) "LIVE" else if (stage == 1) "GO" else "LOCK",
                    label = if (stage >= 2) "LAUNCHED" else "TARGET LOCK",
                    sublabel = game.name,
                    coreSize = 210.dp,
                    reducedMotion = reducedMotion,
                    quality = quality
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = when (stage) {
                        0 -> "LOCKING ON"
                        1 -> "OPENING ${game.name.uppercase(Locale.ROOT)}"
                        else -> "SESSION STARTED"
                    },
                    color = PeakTokens.Color.AccentPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = game.packageOrExecutable,
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                GlassButton(
                    text = "CANCEL",
                    onClick = onDismiss,
                    primary = false,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                ErrorState(
                    title = "LAUNCH BLOCKED",
                    why = error,
                    actionLabel = "CLOSE",
                    onAction = onDismiss
                )
            }
        }
    }
}

/** Deterministic accent from the real package id; no fabricated artwork. */
private fun gameAccent(packageName: String): Color {
    val palettes = listOf(
        PeakTokens.Color.AccentPrimary,
        PeakTokens.Color.AccentSecondary,
        PeakTokens.Color.Success,
        PeakTokens.Color.Warning
    )
    val index = abs(packageName.hashCode()) % palettes.size
    return palettes[index]
}
