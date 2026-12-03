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
fun GamesSettings(modifier: Modifier = Modifier) {
    var autodetect by rememberSetting("games.autodetect", true)
    var autostart by rememberSetting("games.autostart", true)
    var autoload by rememberSetting("games.autoload", true)
    var record by rememberSetting("games.record", true)
    var launchAnim by rememberSetting("games.launchAnim", true)
    var launchSound by rememberSetting("games.launchSound", true)
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        GlassPreferenceNotice(
            text = "Detection, launching and the cinematic lock-on sequence are live. Per-game optimization is capability-gated and only applied when the backend verifies it."
        )
        SettingRow("Auto-detect games", "Package/activity/process detection", autodetect) { autodetect = it }
        SettingRow("Auto-start Adaptive Engine", "Activates on game launch", autostart) { autostart = it }
        SettingRow("Auto-load game profile", "Loads learned profile", autoload) { autoload = it }
        SettingRow("Auto-record sessions", "Records performance history", record) { record = it }
        SettingRow("Launch animation", "LOCK → GO → LIVE cinematic sequence", launchAnim) { launchAnim = it }
        SettingRow("Launch sound", "Original PeakRide power-up whoosh", launchSound) { launchSound = it }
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
