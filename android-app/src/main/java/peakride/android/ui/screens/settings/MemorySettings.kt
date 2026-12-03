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
fun MemorySettings(modifier: Modifier = Modifier) {
    var adaptiveMem by rememberSetting("memory.adaptiveMem", true)
    var pressureMon by rememberSetting("memory.pressureMon", true)
    var bgMgmt by rememberSetting("memory.bgMgmt", true)
    var gamePriority by rememberSetting("memory.gamePriority", true)
    var autoClean by rememberSetting("memory.autoClean", false)
    val last = peakride.android.engine.RamCleaner.last.value
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        GlassPreferenceNotice(
            text = "Auto-clean stops background apps through Android's own API (no Shizuku needed). Foreground services such as music are left running. " +
                (last?.let { "Last clean: ${it.packagesSignalled} apps signalled, measured change ${it.freedBytes / 1_048_576} MB available RAM." } ?: "Nothing cleaned yet this session.")
        )
        SettingRow("Auto-clean RAM for games", "On game start, and again when RAM use passes 80%", autoClean) { autoClean = it }
        SettingRow("Adaptive Memory Management", "Physical RAM vs zRAM vs storage", adaptiveMem) { adaptiveMem = it }
        SettingRow("Memory Pressure Monitoring", "Reclaim only when useful", pressureMon) { pressureMon = it }
        SettingRow("Background Workload Management", "Protect important services", bgMgmt) { bgMgmt = it }
        SettingRow("Game Memory Priority", "Prioritize foreground game", gamePriority) { gamePriority = it }
        Spacer(modifier = Modifier.height(PeakTokens.Spacing.Lg))
        Text("Virtual memory/storage is not equivalent to physical RAM. No fake RAM numbers.", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextSecondary))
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
