package peakride.android.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import peakride.android.settings.rememberSetting

@Composable
fun DisplaySettings(modifier: Modifier = Modifier) {
    var smoothness by rememberSetting("display.smoothness", true)
    var adaptiveRefresh by rememberSetting("display.adaptiveRefresh", true)
    var adaptiveRendering by rememberSetting("display.adaptiveRendering", true)
    var touchResp by rememberSetting("display.touchResp", true)
    var framePacing by rememberSetting("display.framePacing", true)
    var animationOpt by rememberSetting("display.animationOpt", true)
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        GlassPreferenceNotice(
            text = "Refresh rate, resolution and frame-pacing control require platform APIs this build does not call. Peaks and refresh rate you see elsewhere are measured, not set here."
        )
        SettingRow("Smoothness Engine", "Predictable frame pacing & input latency", smoothness) { smoothness = it }
        SettingRow("Adaptive Refresh Rate", "Only supported rates; hysteresis applied", adaptiveRefresh) { adaptiveRefresh = it }
        SettingRow("Adaptive Rendering", "Workload-aware resolution where APIs permit", adaptiveRendering) { adaptiveRendering = it }
        SettingRow("Touch Responsiveness", "Prioritize input during touch-heavy gameplay", touchResp) { touchResp = it }
        SettingRow("Frame Pacing Optimization", "Stabilize frame-time variance", framePacing) { framePacing = it }
        SettingRow("Animation Optimization", "Reduce unnecessary animation work", animationOpt) { animationOpt = it }
    }
}

@Composable
private fun SettingRow(title: String, desc: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    GlassSettingToggle(
        title = title,
        description = desc,
        checked = checked,
        onCheckedChange = onChecked
    )
}
