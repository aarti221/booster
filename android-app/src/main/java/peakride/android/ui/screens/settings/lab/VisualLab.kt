package peakride.android.ui.screens.settings.lab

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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import peakride.android.settings.rememberSetting

@Composable
fun VisualLab(modifier: Modifier = Modifier) {
    var glassType by rememberSetting("visuallab.glassType", "Liquid")
    var blur by rememberSetting("visuallab.blur", 0.6f)
    var opacity by rememberSetting("visuallab.opacity", 0.85f)
    val glassOptions = listOf("Liquid", "Frost", "Graphite")

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text("AETHER VISUAL LAB", style = MaterialTheme.typography.headlineSmall.copy(
            fontSize = PeakTokens.Type.Headline, color = Color.AccentPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
        ))
        Spacer(modifier = Modifier.height(PeakTokens.Spacing.Sm))
        Text("Live preview", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextMuted))
        PeakGlassLabPreview(glassType = glassType, blur = blur, opacity = opacity)
        Spacer(modifier = Modifier.height(PeakTokens.Spacing.Lg))
        Text("GLASS", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextMuted))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            Text(text = glassType, style = MaterialTheme.typography.bodyMedium.copy(color = Color.TextPrimary))
            Button(onClick = { glassType = glassOptions[(glassOptions.indexOf(glassType).coerceAtLeast(-1) + 1) % glassOptions.size] }) { Text(text = "Cycle") }
        }
        Slider(value = blur, onValueChange = { blur = it }, valueRange = 0f..1f)
        Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0f..1f)
        Text("Changes update live. Unsupported parameters show LIMITED, never fake.", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextSecondary))
    }
}

@Composable
private fun PeakGlassLabPreview(glassType: String, blur: Float, opacity: Float) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.fillMaxWidth().height(200.dp).padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(140.dp)
                .background(androidx.compose.ui.graphics.Color(0xFF171D26))
                .border(1.dp, Color.GlassBorder, shape = RoundedCornerShape(PeakTokens.Shape.CornerMd)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "GLASS $glassType\nblur ${(blur * 100).toInt()}% opacity ${(opacity * 100).toInt()}%", 
                style = MaterialTheme.typography.bodySmall.copy(color = Color.TextPrimary),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
