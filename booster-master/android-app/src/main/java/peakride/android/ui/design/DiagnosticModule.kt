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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color

/**
 * Single diagnostic module row. Value shown only from real reads; unavailable stays unavailable.
 */
@Composable
fun DiagnosticModule(
    name: String,
    value: String,
    status: PeakStatus = PeakStatus.IDLE,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PeakTokens.Color.SurfaceGraphite, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .border(1.dp, PeakTokens.Color.GlassBorder, RoundedCornerShape(PeakTokens.Shape.CornerMd))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = PeakTokens.Type.Caption,
                    color = Color.TextMuted,
                    letterSpacing = 2.sp
                )
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = PeakTokens.Type.Title,
                    color = Color.TextPrimary
                )
            )
        }
        StatusIndicator(status = status)
    }
}
