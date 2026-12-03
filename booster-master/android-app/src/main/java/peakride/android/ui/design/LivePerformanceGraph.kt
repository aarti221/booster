package peakride.android.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color

/**
 * Live performance graph: smooth line chart over the real measured FPS window with peak and
 * minimum markers. Empty state stays honest ("No data yet") until real samples exist.
 */
@Composable
fun LivePerformanceGraph(
    points: List<Float>,
    modifier: Modifier = Modifier
) {
    val lineColor = PeakTokens.Color.ChartLine
    val glowColor = PeakTokens.Color.ChartGlow
    val peakColor = PeakTokens.Color.Success
    val minColor = PeakTokens.Color.Danger
    val current = points.lastOrNull() ?: 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(PeakTokens.Color.SurfaceGraphite, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .border(1.dp, PeakTokens.Color.GlassBorder, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE PERFORMANCE",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = PeakTokens.Type.Caption,
                    color = Color.TextMuted,
                    letterSpacing = 2.sp
                ),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (current > 0f) String.format(java.util.Locale.ROOT, "%.0f", current) else "\u2014",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = PeakTokens.Type.Title,
                    color = Color.TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }
        if (points.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No data yet",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.TextMuted
                    )
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                    val w = size.width
                    val h = size.height
                    val maxV = points.maxOrNull() ?: 1f
                    val minV = points.minOrNull() ?: 0f
                    val range = (maxV - minV).coerceAtLeast(1f)
                    fun y(v: Float): Float = h - ((v - minV) / range) * h
                    val maxIdx = points.indices.maxByOrNull { points[it] } ?: 0
                    val minIdx = points.indices.minByOrNull { points[it] } ?: 0
                    var prevX = 0f
                    var prevY = y(points[0])
                    val step = (w / (points.size - 1).coerceAtLeast(1)).coerceAtLeast(1f)
                    for (i in 1 until points.size) {
                        val x = i * step
                        val y = y(points[i])
                        drawLine(
                            color = lineColor,
                            start = Offset(prevX, prevY),
                            end = Offset(x, y),
                            strokeWidth = 2f,
                            cap = StrokeCap.Round
                        )
                        prevX = x
                        prevY = y
                    }
                    drawCircle(
                        color = glowColor,
                        radius = 5f,
                        center = Offset(prevX, prevY)
                    )
                    drawCircle(
                        color = peakColor,
                        radius = 4f,
                        center = Offset(maxIdx * step, y(points[maxIdx]))
                    )
                    drawCircle(
                        color = minColor,
                        radius = 4f,
                        center = Offset(minIdx * step, y(points[minIdx]))
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "PEAK ${String.format(java.util.Locale.ROOT, "%.0f", points.maxOrNull() ?: 0f)}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.Success
                    )
                )
                Text(
                    text = "MIN ${String.format(java.util.Locale.ROOT, "%.0f", points.minOrNull() ?: 0f)}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.Danger
                    )
                )
            }
        }
    }
}
