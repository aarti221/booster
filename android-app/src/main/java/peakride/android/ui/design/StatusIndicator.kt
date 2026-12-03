package peakride.android.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color

/** Internal visual states surfaced by the PeakRide design system. Not user-facing mode names. */
enum class PeakStatus {
    SYSTEM, IDLE, ACTIVE, OPTIMAL, WARNING, CRITICAL, ANALYZING
}

@Composable
fun StatusIndicator(
    status: PeakStatus,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    val color = when (status) {
        PeakStatus.SYSTEM -> Color.AccentPrimary
        PeakStatus.IDLE -> Color.Neutral
        PeakStatus.ACTIVE -> Color.AccentPrimary
        PeakStatus.OPTIMAL -> Color.Success
        PeakStatus.WARNING -> Color.Warning
        PeakStatus.CRITICAL -> Color.Danger
        PeakStatus.ANALYZING -> Color.AccentSecondary
    }
    val pulse = status != PeakStatus.IDLE && status != PeakStatus.SYSTEM
    val anim = remember { Animatable(1f) }
    LaunchedEffect(status) {
        anim.animateTo(if (pulse) 0.35f else 1f, tween(if (pulse) 1100 else 400))
        if (pulse) {
            anim.animateTo(1f, tween(1100))
        }
    }
    val alpha = anim.value
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(color.copy(alpha = alpha))
    )
}

@Composable
fun StatusPill(
    status: PeakStatus,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusIndicator(status = status)
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = PeakTokens.Type.Caption,
                color = Color.TextSecondary,
                letterSpacing = 1.5.sp
            )
        )
    }
}
