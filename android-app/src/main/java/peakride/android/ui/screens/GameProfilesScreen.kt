package peakride.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
import peakride.core.games.GameProfile
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Composable
fun GameProfilesScreen(modifier: Modifier = Modifier, games: List<GameProfile> = emptyList()) {
    Column(modifier = modifier.fillMaxSize().padding(24.dp)) {
        Text("GAME LIBRARY", style = MaterialTheme.typography.headlineSmall.copy(
            color = Color.AccentPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
        ))
        Spacer(modifier = Modifier.height(PeakTokens.Spacing.Lg))
        if (games.isEmpty()) {
            Text("No games detected yet. Launch a game to create a profile.", style = MaterialTheme.typography.bodyMedium.copy(color = Color.TextSecondary))
        } else {
            games.forEach { game ->
                GameCard(game)
            }
        }
    }
}

@Composable
private fun GameCard(game: GameProfile) {
    val context = LocalContext.current
    var detailsExpanded by remember(game.packageOrExecutable) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
    ) {
        Column {
            Text(text = game.name, style = MaterialTheme.typography.bodyMedium.copy(color = Color.TextPrimary))
            Text(text = game.packageOrExecutable, style = MaterialTheme.typography.bodySmall.copy(color = Color.TextSecondary))
            Text(text = "Profile ${if (game.successfulOptimizations.isNotEmpty()) "Ready" else "Needs Calibration"}", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextMuted))
        }
        Row {
            Button(onClick = {
                val launch = context.packageManager.getLaunchIntentForPackage(game.packageOrExecutable)
                launch?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                if (launch != null) runCatching { context.startActivity(launch) }
            }, enabled = context.packageManager.getLaunchIntentForPackage(game.packageOrExecutable) != null) { Text(text = "PLAY") }
            androidx.compose.material3.TextButton(onClick = { detailsExpanded = !detailsExpanded }) {
                Text(text = if (detailsExpanded) "HIDE" else "DETAILS")
            }
        }
    }
    if (detailsExpanded) {
        Text("Target FPS: ${game.targetFps} · Preferred refresh: ${game.preferredRefreshHz?.let { "${it} Hz" } ?: "Default"}", color = Color.TextSecondary, style = MaterialTheme.typography.bodySmall)
        Text("Recorded average FPS: ${game.averageFps?.let { String.format(java.util.Locale.ROOT, "%.1f", it) } ?: "Not measured"}", color = Color.TextSecondary, style = MaterialTheme.typography.bodySmall)
    }
    }
}
