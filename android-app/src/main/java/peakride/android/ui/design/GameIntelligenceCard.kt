package peakride.android.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
import peakride.core.games.GameProfile

/**
 * Game intelligence panel: current foreground game or the honest waiting state. Real game
 * metadata only; no invented session measurements.
 */
@Composable
fun GameIntelligenceCard(
    game: GameProfile?,
    performanceLabel: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PeakTokens.Color.SurfaceGlassLight, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .border(1.dp, PeakTokens.Color.GlassBorder, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .padding(16.dp)
    ) {
        Text(
            text = "GAME INTELLIGENCE",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = PeakTokens.Type.Caption,
                color = Color.TextMuted,
                letterSpacing = 2.sp
            ),
            modifier = Modifier.weight(1f)
        )
        if (game == null) {
            StatusPill(status = PeakStatus.IDLE, label = "NO ACTIVE GAME")
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "No active game",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = PeakTokens.Type.Title,
                    color = Color.TextPrimary
                )
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = "Waiting for foreground game...",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = PeakTokens.Type.Caption,
                    color = Color.TextSecondary
                )
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.VideogameAsset,
                    contentDescription = game.name,
                    tint = Color.AccentPrimary,
                    modifier = Modifier.size(40.dp)
                )
                Column {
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
            Spacer(modifier = Modifier.size(8.dp))
            StatusPill(
                status = PeakStatus.ACTIVE,
                label = performanceLabel ?: "ACTIVE SESSION"
            )
            if (game.score != null) {
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = "Performance score ${game.score}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = PeakTokens.Type.Caption,
                        color = Color.TextSecondary
                    )
                )
            }
        }
    }
}
