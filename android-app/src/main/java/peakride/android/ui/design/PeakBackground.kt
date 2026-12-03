package peakride.android.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import peakride.android.ui.tokens.PeakTokens

/**
 * Ambient dark AMOLED backdrop: near-black vertical gradient, extremely subtle technical grid
 * and a faint radial glow behind the upper telemetry area. Static and cheap; never distracts.
 */
@Composable
fun PeakBackground(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(
                    PeakTokens.Color.BackgroundDark,
                    PeakTokens.Color.BackgroundDarkVariant,
                    PeakTokens.Color.BackgroundDark
                )
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val step = 56f
            var y = step
            while (y < height) {
                drawLine(
                    color = Color.White.copy(alpha = 0.035f),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1f
                )
                y += step
            }
            var x = step
            while (x < width) {
                drawLine(
                    color = Color.White.copy(alpha = 0.035f),
                    start = Offset(x, 0f),
                    end = Offset(x, height),
                    strokeWidth = 1f
                )
                x += step
            }
            val centerX = width / 2f
            val centerY = height * 0.32f
            drawCircle(
                color = PeakTokens.Color.AccentPrimary.copy(alpha = 0.05f),
                radius = minOf(width, height) / 2.4f,
                center = Offset(centerX, centerY)
            )
        }
    }
}
