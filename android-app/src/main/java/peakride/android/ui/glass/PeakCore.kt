package peakride.android.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * PeakRide's signature holographic core.
 *
 * One infinite transition drives every layer (rings, scan sweep, particles, breathing) so the
 * cost stays flat. It never invents a value: the caller passes a real measured value or "—".
 */
@Composable
fun PeakCore(
    active: Boolean,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    progress: Float? = null,
    coreSize: Dp = 248.dp,
    accent: Color = PeakTokens.Color.AccentPrimary,
    reducedMotion: Boolean = false,
    quality: EffectQuality = EffectQuality.HIGH
) {
    val transition = rememberInfiniteTransition(label = "peakCore")
    val rawPhaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "peakCorePhase"
    )
    // Reduced motion or LOW quality freezes the core at its still frame.
    val effQuality = GlassPerformance.clamp(quality)
    val intensity = if (active) 1f else 0.45f
    val particleCount = when {
        reducedMotion || effQuality == EffectQuality.LOW -> 0
        effQuality == EffectQuality.MEDIUM -> 4
        else -> 7
    }

    Box(modifier = modifier.size(coreSize), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read in the draw phase: the orb animates without recomposing.
            val phase = if (reducedMotion || effQuality == EffectQuality.LOW) 0f else rawPhaseState.value
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(size.width, size.height) / 2f
            val outerR = radius * 0.92f
            val innerR = radius * 0.70f
            val coreR = radius * 0.46f
            val breathe = 0.96f + 0.04f * sin(phase * 2.0 * PI).toFloat()

            // Ambient glow behind everything.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.16f * intensity),
                        accent.copy(alpha = 0.05f * intensity),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Tick ring.
            val ticks = 48
            for (i in 0 until ticks) {
                val a = (i.toFloat() / ticks) * 2f * PI.toFloat()
                val long = i % 4 == 0
                val r1 = outerR
                val r2 = outerR - (if (long) radius * 0.07f else radius * 0.035f)
                drawLine(
                    color = accent.copy(alpha = (if (long) 0.30f else 0.12f) * intensity),
                    start = Offset(center.x + cos(a) * r1, center.y + sin(a) * r1),
                    end = Offset(center.x + cos(a) * r2, center.y + sin(a) * r2),
                    strokeWidth = if (long) 1.6f else 1f
                )
            }

            // Outer rotating broken ring.
            rotate(degrees = phase * 360f * (if (active) 1.4f else 0.7f)) {
                drawArc(
                    color = accent.copy(alpha = 0.70f * intensity),
                    startAngle = 0f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(center.x - outerR, center.y - outerR),
                    size = androidx.compose.ui.geometry.Size(outerR * 2f, outerR * 2f),
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accent.copy(alpha = 0.28f * intensity),
                    startAngle = 190f,
                    sweepAngle = 36f,
                    useCenter = false,
                    topLeft = Offset(center.x - outerR, center.y - outerR),
                    size = androidx.compose.ui.geometry.Size(outerR * 2f, outerR * 2f),
                    style = Stroke(width = 1.6f, cap = StrokeCap.Round)
                )
            }

            // Inner counter-rotating ring.
            rotate(degrees = -phase * 360f * (if (active) 1.9f else 0.9f)) {
                drawArc(
                    color = accent.copy(alpha = 0.34f * intensity),
                    startAngle = 30f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(center.x - innerR, center.y - innerR),
                    size = androidx.compose.ui.geometry.Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 1.4f, cap = StrokeCap.Round)
                )
            }

            // Static inner ring.
            drawCircle(
                color = accent.copy(alpha = 0.16f * intensity),
                radius = innerR,
                center = center,
                style = Stroke(width = 1f)
            )

            // Radial scan sweep.
            if (!reducedMotion && effQuality != EffectQuality.LOW) {
                rotate(degrees = phase * 360f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                accent.copy(alpha = 0.16f * intensity),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 46f,
                        useCenter = false,
                        topLeft = Offset(center.x - coreR, center.y - coreR),
                        size = androidx.compose.ui.geometry.Size(coreR * 2f, coreR * 2f),
                        style = Stroke(width = coreR * 0.7f)
                    )
                }
            }

            // Core chamber.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.20f * intensity),
                        accent.copy(alpha = 0.05f * intensity),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreR * breathe
                ),
                radius = coreR * breathe,
                center = center
            )
            drawCircle(
                color = accent.copy(alpha = 0.22f * intensity),
                radius = coreR,
                center = center,
                style = Stroke(width = 1.2f)
            )

            // Real progress arc (only when the caller has a measured fraction).
            if (progress != null) {
                val p = progress.coerceIn(0f, 1f)
                drawArc(
                    color = Color.White.copy(alpha = 0.05f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - coreR * 0.86f, center.y - coreR * 0.86f),
                    size = androidx.compose.ui.geometry.Size(coreR * 1.72f, coreR * 1.72f),
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(accent.copy(alpha = 0.5f), accent)
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * p,
                    useCenter = false,
                    topLeft = Offset(center.x - coreR * 0.86f, center.y - coreR * 0.86f),
                    size = androidx.compose.ui.geometry.Size(coreR * 1.72f, coreR * 1.72f),
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                )
            }

            // Orbiting particles.
            for (i in 0 until particleCount) {
                val speed = 0.6f + i * 0.14f
                val angle = (phase * 360f * speed + i * 51f) * (if (active) 1.2f else 0.6f)
                val rad = (PI / 180.0 * angle).toFloat()
                val orbit = outerR * (0.86f + 0.06f * sin(phase * 2f * PI.toFloat() + i))
                val px = center.x + cos(rad) * orbit
                val py = center.y + sin(rad) * orbit
                drawCircle(
                    color = accent.copy(alpha = 0.55f * intensity),
                    radius = 2.2f + (i % 3) * 0.8f,
                    center = Offset(px, py)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                color = if (active) Color.White else PeakTokens.Color.TextSecondary,
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label.uppercase(),
                color = accent.copy(alpha = if (active) 0.95f else 0.6f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.4.sp,
                textAlign = TextAlign.Center
            )
            if (sublabel != null) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = sublabel,
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
