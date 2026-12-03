package peakride.android.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color

/**
 * Premium command header: wordmark, subsystem caption and live status pill.
 * Purely presentational; navigation callbacks stay owned by the caller.
 */
@Composable
fun PeakRideHeader(
    status: PeakStatus = PeakStatus.SYSTEM,
    statusLabel: String = "SYSTEM ONLINE",
    deviceLabel: String? = null,
    modifier: Modifier = Modifier,
    onSettingsClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PeakTokens.Spacing.Md, vertical = PeakTokens.Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = "AETHER",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = PeakTokens.Type.Headline,
                    color = Color.AccentPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 5.sp
                )
            )
            Text(
                text = "PERFORMANCE WITHOUT GUESSWORK.",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = PeakTokens.Type.Caption,
                    color = Color.TextSecondary,
                    letterSpacing = 1.2.sp
                )
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Center) {
            StatusPill(status = status, label = statusLabel)
            if (deviceLabel != null) {
                Text(
                    text = deviceLabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.TextMuted
                    )
                )
            }
        }
        if (onSettingsClick != null) {
            IconButton(onClick = onSettingsClick) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = Color.TextSecondary
                )
            }
        }
    }
}
