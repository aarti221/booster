package peakride.android.ui.glass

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens.Color as PeakColor
import peakride.android.ui.tokens.PeakTokens
import java.util.Locale

/**
 * Live telemetry graph with smooth interpolation, gradient fill and glow. When no measured
 * samples exist it shows an intentional empty state instead of pretending to have data.
 */
@Composable
fun PeakGraph(
    points: List<Float>,
    modifier: Modifier = Modifier,
    title: String = "LIVE PERFORMANCE",
    unit: String = "FPS",
    accent: Color = PeakColor.AccentPrimary,
    emptyMessage: String = "Telemetry will appear when PeakRide detects an active game.",
    graphHeight: Int = 132
) {
    val current = points.lastOrNull()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(),
                color = PeakColor.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (current != null) String.format(Locale.ROOT, "%.0f", current) else "—",
                color = PeakColor.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(0.dp))
            Text(
                text = " $unit",
                color = PeakColor.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (points.size < 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(graphHeight.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        val cy = size.height / 2f
                        drawLine(
                            color = accent.copy(alpha = 0.20f),
                            start = Offset(0f, cy),
                            end = Offset(size.width, cy),
                            strokeWidth = 1.4f,
                            cap = StrokeCap.Round
                        )
                        for (i in 0..6) {
                            val x = size.width * i / 6f
                            drawCircle(
                                color = accent.copy(alpha = 0.28f),
                                radius = 1.6f,
                                center = Offset(x, cy)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = emptyMessage,
                        color = PeakColor.TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            return@Column
        }

        Box(modifier = Modifier.fillMaxWidth().height(graphHeight.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val padV = h * 0.10f
                val minV = (points.minOrNull() ?: 0f)
                val maxV = (points.maxOrNull() ?: 1f)
                val range = (maxV - minV).coerceAtLeast(1f)
                fun y(v: Float): Float = h - padV - ((v - minV) / range) * (h - padV * 2f)
                val step = w / (points.size - 1).coerceAtLeast(1)

                // Grid
                for (i in 0..3) {
                    val gy = (h / 3f) * i
                    drawLine(
                        color = Color.White.copy(alpha = 0.045f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1f
                    )
                }

                val linePath = Path()
                linePath.moveTo(0f, y(points[0]))
                for (i in 1 until points.size) {
                    val px = (i - 1) * step
                    val py = y(points[i - 1])
                    val cx = i * step
                    val cyv = y(points[i])
                    val mx = (px + cx) / 2f
                    val my = (py + cyv) / 2f
                    linePath.quadraticTo(px, py, mx, my)
                }
                linePath.lineTo((points.size - 1) * step, y(points.last()))

                // Fill under the line.
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.26f),
                            accent.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h
                    )
                )

                drawPath(
                    path = linePath,
                    color = accent.copy(alpha = 0.35f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = linePath,
                    color = accent,
                    style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val lastX = (points.size - 1) * step
                val lastY = y(points.last())
                drawCircle(color = accent.copy(alpha = 0.18f), radius = 9f, center = Offset(lastX, lastY))
                drawCircle(color = accent, radius = 4f, center = Offset(lastX, lastY))
                drawCircle(color = Color.White, radius = 1.6f, center = Offset(lastX, lastY))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "PEAK ${String.format(Locale.ROOT, "%.0f", points.maxOrNull() ?: 0f)}",
                color = PeakColor.Success,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp
            )
            Text(
                text = "MIN ${String.format(Locale.ROOT, "%.0f", points.minOrNull() ?: 0f)}",
                color = PeakColor.Danger,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp
            )
        }
    }
}
