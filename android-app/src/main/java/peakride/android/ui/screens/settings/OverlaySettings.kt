package peakride.android.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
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
import peakride.android.overlay.PeakRideOverlayService
import peakride.android.entitlement.LocalEntitlementStore
import androidx.compose.ui.platform.LocalContext

@Composable
fun OverlaySettings(modifier: Modifier = Modifier) {
    var overlay by rememberSetting("overlay.overlay", true)
    var fps by rememberSetting("overlay.fps", true)
    var frametime by rememberSetting("overlay.frametime", true)
    var cpu by rememberSetting("overlay.cpu", true)
    var gpu by rememberSetting("overlay.gpu", true)
    var ram by rememberSetting("overlay.ram", true)
    var temp by rememberSetting("overlay.temp", true)
    var refresh by rememberSetting("overlay.refresh", true)
    val context = LocalContext.current
    var running by remember { mutableStateOf(PeakRideOverlayService.isRunning) }
    LaunchedEffect(Unit) {
        while (true) {
            running = PeakRideOverlayService.isRunning
            delay(500)
        }
    }
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        GlassPreferenceNotice(
            text = "Enable the floating Game Space handle, then tap it over a game to open the live HUD. Android requires display-over-other-apps permission."
        )
        SettingRow("Overlay Service", "Start the floating Game Turbo HUD", running) {
            if (it) {
                if (!Settings.canDrawOverlays(context)) {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                } else {
                    ContextCompat.startForegroundService(context, Intent(context, PeakRideOverlayService::class.java))
                }
            } else {
                context.stopService(Intent(context, PeakRideOverlayService::class.java))
            }
        }
        SettingRow("Gaming Overlay", "Lightweight HUD during gameplay", overlay) { overlay = it }
        SettingRow("FPS", "Show frame rate", fps) { fps = it }
        SettingRow("Frame Time", "Show per-frame ms", frametime) { frametime = it }
        SettingRow("CPU", "Show CPU utilization", cpu) { cpu = it }
        SettingRow("GPU", "Show GPU utilization", gpu) { gpu = it }
        SettingRow("RAM", "Show RAM pressure", ram) { ram = it }
        SettingRow("Temperature", "Show battery temperature", temp) { temp = it }
        SettingRow("Refresh rate", "Show display refresh rate", refresh) { refresh = it }
        var compactHud by rememberSetting("overlay.compactHud", false)
        var haptic by rememberSetting("overlay.haptic", true)
        var autoStop by rememberSetting("overlay.autoStopOnExit", true)
        var edge by remember { mutableStateOf(peakride.android.settings.SettingsStore.getString(context, "overlay.panelEdge", "RIGHT")) }
        var refreshMs by remember { mutableStateOf(peakride.android.settings.SettingsStore.getString(context, "overlay.refreshMs", "1000")) }
        SettingRow("Compact HUD Strip", "Show mini telemetry strip when panel is collapsed", compactHud) { compactHud = it }
        SettingRow("Haptic Feedback", "Vibrate on swipe-in / swipe-out gestures", haptic) { haptic = it }
        SettingRow("Auto-stop on Game Exit", "Close overlay automatically when game exits", autoStop) { autoStop = it }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            androidx.compose.material3.OutlinedButton(onClick = {
                edge = if (edge == "RIGHT") "LEFT" else "RIGHT"
                peakride.android.settings.SettingsStore.setString(context, "overlay.panelEdge", edge)
            }, modifier = Modifier.weight(1f)) {
                Text("Dock: $edge", fontSize = 11.sp)
            }
            androidx.compose.material3.OutlinedButton(onClick = {
                refreshMs = when (refreshMs) { "500" -> "1000"; "1000" -> "2000"; else -> "500" }
                peakride.android.settings.SettingsStore.setString(context, "overlay.refreshMs", refreshMs)
            }, modifier = Modifier.weight(1f)) {
                Text("Rate: ${refreshMs}ms", fontSize = 11.sp)
            }
        }
        Spacer(modifier = Modifier.height(PeakTokens.Spacing.Lg))
        Text("Drag the Game Space handle to reposition it. Tap the handle to expand or collapse the live HUD.", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextSecondary))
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
