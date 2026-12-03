package peakride.android.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
import peakride.core.games.GameProfile

/**
 * Premium game launcher card. Real metadata only; unknown stays honest, nothing is invented.
 */
@Composable
fun GameCard(
    game: GameProfile,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PeakTokens.Color.SurfaceGraphite, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .border(1.dp, PeakTokens.Color.GlassBorder, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.VideogameAsset,
                contentDescription = game.name,
                tint = Color.AccentPrimary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.size(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = PeakTokens.Type.Title,
                        color = Color.TextPrimary
                    )
                )
                Text(
                    text = game.packageOrExecutable,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.TextSecondary
                    )
                )
            }
        }
        Spacer(modifier = Modifier.size(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "PROFILE TARGET ${game.targetFps} FPS",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = PeakTokens.Type.Caption,
                    color = Color.TextMuted
                )
            )
            if (game.averageFps != null) {
                Text(
                    text = String.format(java.util.Locale.ROOT, "%.0f FPS AVG", game.averageFps),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.AccentPrimary
                    )
                )
            }
            if (game.score != null) {
                Text(
                    text = "SCORE ${game.score}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.Success
                    )
                )
            }
        }
        if (game.thermalBehavior.isNotBlank() && game.thermalBehavior != "unknown") {
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = "Thermal ${game.thermalBehavior}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = PeakTokens.Type.Caption,
                    color = Color.TextMuted
                )
            )
        }
    }
}
