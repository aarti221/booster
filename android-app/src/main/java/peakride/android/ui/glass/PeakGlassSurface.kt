package peakride.android.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import peakride.android.ui.tokens.PeakTokens
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private val GlassTint = Color(0xFF0E1622)
private val GlassTintLift = Color(0xFF1B2635)
private val GlassWhite = Color(0xFFFFFFFF)

/**
 * The single glass renderer used by all PeakRide surfaces.
 *
 * Two materials:
 *  - LIQUID: layered gradient, travelling light sweep, moving reflection, stronger edge glow.
 *  - FROSTY: calmer diffusion, optional procedural grain, low-contrast border.
 *
 * Depth controls shadow/glow intensity so nothing glows by accident. All effects are drawn on
 * Canvas / draw phase only and respect reduced-motion and effect quality. No fabricated blur is
 * claimed: [ResolvedGlass.diffusion] is a layered light approximation, never called blur.
 */
@Composable
fun PeakGlassSurface(
    modifier: Modifier = Modifier,
    spec: GlassSpec? = null,
    shape: Shape? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val global = LocalGlassConfig.current
    val glass = global.resolve(spec)
    val resolvedShape = shape ?: RoundedCornerShape(glass.cornerRadius.dp)

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale = if (pressed && glass.animation > 0.05f) 0.985f else 1f

    val depthLevel = glass.depth.level
    val elevation: Dp = when (depthLevel) {
        0 -> 0.dp
        1 -> (2f + glass.shadow * 3f).dp
        2 -> (5f + glass.shadow * 6f).dp
        3 -> (9f + glass.shadow * 10f).dp
        else -> (13f + glass.shadow * 14f).dp
    }
    val glowStrength = (glass.glow * (0.35f + depthLevel * 0.16f)).coerceIn(0f, 0.9f)

    val fillBrush = glassFill(glass)
    val borderBrush = glassBorder(glass)
    val borderWidth = (0.6f + glass.border * 1.2f).dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = elevation,
                shape = resolvedShape,
                clip = false,
                ambientColor = PeakTokens.Color.AccentPrimary.copy(alpha = 0.12f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .clip(resolvedShape)
            .background(fillBrush, resolvedShape)
            .border(borderWidth, borderBrush, resolvedShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
    ) {
        // Inner top highlight: sells the glass edge without any heavy effect.
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val highlightHeight = size.height * 0.45f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                GlassWhite.copy(alpha = 0.05f + glass.border * 0.06f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = highlightHeight
                        )
                    )
                }
        )

        // Soft depth vignette near the bottom edge.
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.04f + glass.density * 0.08f)
                            ),
                            startY = size.height * 0.55f,
                            endY = size.height
                        )
                    )
                }
        )

        if (glowStrength > 0.02f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (size.width > 0f && size.height > 0f) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        PeakTokens.Color.AccentPrimary.copy(alpha = glowStrength * 0.10f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.5f, 0f),
                                    radius = (size.width * 0.75f).coerceAtLeast(1f)
                                )
                            )
                        }
                    }
            )
        }

        if (glass.material == GlassMaterial.LIQUID &&
            glass.reflection > 0.02f &&
            glass.animation > 0.05f &&
            !glass.reducedMotion &&
            glass.quality != EffectQuality.LOW
        ) {
            LiquidSweep(glass)
        }

        if (glass.material == GlassMaterial.FROSTY &&
            glass.grain > 0.02f &&
            glass.quality != EffectQuality.LOW
        ) {
            GrainOverlay(glass)
        }

        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
private fun BoxScope.LiquidSweep(glass: ResolvedGlass) {
    val duration = (7200 - (glass.animation * 3600)).toInt().coerceAtLeast(2200)
    val transition = rememberInfiniteTransition(label = "glassSweep")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glassSweepPhase"
    )
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawBehind {
                val band = size.width * (0.22f + glass.reflection * 0.26f)
                val travel = size.width + band * 2f
                val startX = -band + travel * phase
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            GlassWhite.copy(alpha = 0.035f + glass.reflection * 0.07f),
                            PeakTokens.Color.AccentPrimary.copy(alpha = 0.03f + glass.reflection * 0.05f),
                            Color.Transparent
                        ),
                        start = Offset(startX, 0f),
                        end = Offset(startX + band, size.height)
                    )
                )
            }
    )
}

@Composable
private fun BoxScope.GrainOverlay(glass: ResolvedGlass) {
    val density = LocalDensity.current
    val points = remember(glass.grain > 0.35f) {
        val random = Random(7)
        val count = if (glass.grain > 0.35f) 140 else 80
        List(count) {
            Offset(random.nextFloat(), random.nextFloat())
        }
    }
    val dotSize = with(density) { 1.1.dp.toPx() }
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawBehind {
                val alpha = (glass.grain * 0.10f).coerceIn(0f, 0.09f)
                points.forEach { p ->
                    drawCircle(
                        color = GlassWhite.copy(alpha = alpha),
                        radius = dotSize,
                        center = Offset(p.x * size.width, p.y * size.height)
                    )
                }
            }
    )
}

private fun glassFill(glass: ResolvedGlass): Brush {
    val surfaceAlpha = ((0.035f + glass.density * 0.22f) * (1.12f - glass.transparency * 0.62f))
        .coerceIn(0.02f, 0.36f)
    val top = GlassTintLift.copy(alpha = surfaceAlpha * 0.92f)
    val bottom = GlassTint.copy(alpha = surfaceAlpha)
    return if (glass.material == GlassMaterial.LIQUID) {
        Brush.linearGradient(
            colors = listOf(
                top,
                PeakTokens.Color.AccentPrimary.copy(alpha = surfaceAlpha * 0.22f * glass.reflection),
                bottom
            ),
            start = Offset(0f, 0f),
            end = Offset(2200f, 2200f)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                top.copy(alpha = surfaceAlpha * 0.85f),
                bottom
            )
        )
    }
}

private fun glassBorder(glass: ResolvedGlass): Brush {
    val base = 0.06f + glass.border * 0.22f
    val accent = glass.glow * 0.30f
    return Brush.linearGradient(
        colors = listOf(
            GlassWhite.copy(alpha = base),
            PeakTokens.Color.AccentPrimary.copy(alpha = accent.coerceIn(0f, 0.4f)),
            GlassWhite.copy(alpha = base * 0.55f)
        )
    )
}

/** Shared depth-aware ambient glow used behind hero elements. */
@Composable
fun GlassGlow(
    modifier: Modifier = Modifier,
    color: Color = PeakTokens.Color.AccentPrimary,
    intensity: Float = 0.18f
) {
    val transition = rememberInfiniteTransition(label = "glassGlow")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glassGlowPhase"
    )
    val breathe = 0.75f + 0.25f * sin(phase * Math.PI.toFloat() * 2f)
    Box(
        modifier = modifier.drawBehind {
            if (size.width > 0f && size.height > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = (intensity * breathe).coerceIn(0f, 0.4f)),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = ((maxOf(size.width, size.height) / 2f) * 1.2f).coerceAtLeast(1f)
                    )
                )
            }
        }
    )
}

/** Small helper for deterministic pseudo-random values without allocating per frame. */
internal fun pseudoNoise(seed: Int): Float = abs(sin(seed * 12.9898f) * 43758.5453f) % 1f
