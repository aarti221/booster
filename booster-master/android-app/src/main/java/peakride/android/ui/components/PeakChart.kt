package peakride.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Glass line chart for FPS/frame-time/timeline. Honest empty state. */
@Composable
fun PeakChart(
    modifier: Modifier = Modifier,
    title: String = "FPS",
    points: List<Float> = emptyList(),
    color: androidx.compose.ui.graphics.Color = Color.ChartLine
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .background(Color.SurfaceBright, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .border(1.dp, Color.GlassBorder, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .padding(16.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.bodySmall.copy(color = Color.TextMuted))
        if (points.isEmpty()) {
            Text(text = "No data yet", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextMuted))
        } else {
            Canvas(
                modifier = Modifier.fillMaxWidth().height(140.dp)
            ) {
                val w = size.width
                val h = size.height
                val max = points.maxOrNull() ?: 1f
                val step = w / (points.size - 1).coerceAtLeast(1)
                var prevX = 0f
                var prevY = h - (points[0] / max) * h
                for (i in 1 until points.size) {
                    val x = i * step
                    val y = h - (points[i] / max) * h
                    drawLine(
                        color = color,
                        start = Offset(prevX, prevY),
                        end = Offset(x, y),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round
                    )
                    prevX = x
                    prevY = y
                }
                for (i in points.indices) {
                    val x = i * step
                    val y = h - (points[i] / max) * h
                    drawCircle(
                        color = color,
                        center = Offset(x, y),
                        radius = 3f
                    )
                }
            }
        }
    }
}
