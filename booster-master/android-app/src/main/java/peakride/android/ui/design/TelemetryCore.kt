package peakride.android.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import peakride.android.ui.screens.celsius
import peakride.android.ui.screens.milliseconds
import peakride.android.ui.screens.percent
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
import peakride.core.telemetry.TelemetrySnapshot

/**
 * Hero telemetry core: glass / metallic surface, layered border, live dial or idle "READY"
 * state, plus the always-present environment chips. No invented numbers.
 */
@Composable
fun TelemetryCore(
    telemetry: TelemetrySnapshot?,
    stateLabel: String,
    gameActive: Boolean,
    targetFps: Double = 60.0,
    modifier: Modifier = Modifier
) {
    val fps = telemetry?.fps
    val frameTimeMs = telemetry?.frameTimeMs
    val batteryPercent = telemetry?.batteryPercent
    val batteryTempC = telemetry?.batteryTempC
    val gpuUtil = telemetry?.gpuUtilPercent
    val cpuUtil = telemetry?.cpuUtilPercent

    val scan = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            scan.animateTo(1f, tween(1800))
            scan.animateTo(0f, tween(1800))
        }
    }
    val scanAlpha = scan.value

    val containerColor = if (gameActive) PeakTokens.Color.SurfaceGraphite else PeakTokens.Color.SurfaceDeep
    val corner = RoundedCornerShape(PeakTokens.Shape.CornerLg)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(corner)
            .background(containerColor, corner)
            .border(1.dp, PeakTokens.Color.GlassBorder, corner)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TELEMETRY CORE",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.TextMuted,
                        letterSpacing = 2.sp
                    ),
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    status = if (gameActive) PeakStatus.ACTIVE else PeakStatus.IDLE,
                    label = stateLabel
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp)
            ) {
                if (gameActive) {
                    Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                            val w = size.width
                            val h = size.height
                            val cx = w / 2f
                            val cy = h / 2f
                            val r = (minOf(w, h) / 2f) - 18f
                            drawCircle(
                                color = PeakTokens.Color.GlassBorder,
                                radius = r,
                                center = Offset(cx, cy),
                                style = Stroke(2f)
                            )
                            val frac = ((fps ?: 0.0) / targetFps).coerceIn(0.0, 1.0).toFloat()
                            val startAngle = Math.PI.toFloat() / 2f
                            val endAngle = Math.PI.toFloat() / 2f - Math.PI.toFloat() * frac
                            val startX = (cx + r * cos(startAngle)).toFloat()
                            val startY = (cy + r * sin(startAngle)).toFloat()
                            val endX = (cx + r * cos(endAngle)).toFloat()
                            val endY = (cy + r * sin(endAngle)).toFloat()
                            drawLine(
                                color = PeakTokens.Color.AccentPrimary,
                                start = Offset(startX, startY),
                                end = Offset(endX, endY),
                                strokeWidth = 5f,
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = PeakTokens.Color.AccentPrimary.copy(alpha = 0.9f),
                                radius = 5f,
                                center = Offset(cx, cy)
                            )
                        }
                        Text(
                            text = if (fps != null) String.format(java.util.Locale.ROOT, "%.0f", fps) else "\u2014",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = PeakTokens.Type.Display,
                                color = Color.TextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "READY",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = PeakTokens.Type.Display,
                                color = Color.AccentPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "WAITING FOR GAME TELEMETRY",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = PeakTokens.Type.Caption,
                                color = Color.TextSecondary,
                                letterSpacing = 1.5.sp
                            )
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TelemetryChip("FRAME TIME", frameTimeMs.milliseconds())
                TelemetryChip("TEMP", batteryTempC.celsius())
                TelemetryChip("BATTERY", batteryPercent.percent())
                TelemetryChip("GPU", gpuUtil.percent())
                TelemetryChip("CPU", cpuUtil.percent())
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(PeakTokens.Color.AccentPrimary.copy(alpha = scanAlpha * 0.35f)),
            contentAlignment = Alignment.Center
        ) {
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = PeakTokens.Type.Caption,
                color = Color.TextMuted,
                letterSpacing = 1.5.sp
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = PeakTokens.Type.Body,
                color = Color.AccentPrimary,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
