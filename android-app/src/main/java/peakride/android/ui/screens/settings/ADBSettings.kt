package peakride.android.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.settings.SettingsStore
import peakride.android.shizuku.ShizukuManager
import peakride.android.ui.glass.*
import peakride.android.ui.tokens.PeakTokens

@Composable
fun ADBElevatedSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var session by remember { mutableStateOf(SettingsStore.getBoolean(context, "elevated.session", false)) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        GlassSection(title = "Elevated Session", subtitle = "OFF after app/device restart") {
            GlassToggle(checked = session && ShizukuManager.isAvailable, onCheckedChange = { checked ->
                session = checked
                SettingsStore.setBoolean(context, "elevated.session", checked)
            }, title = "Use Shizuku when verified", description = "PeakRide does not require Shizuku for normal operation")
            Spacer(Modifier.height(8.dp))
            Text(
                "Shizuku: ${when { ShizukuManager.shellReady -> "SHELL CONNECTED"; ShizukuManager.isAvailable -> "PERMISSION GRANTED · CONNECTING"; else -> "NOT CONNECTED" }}",
                color = if (ShizukuManager.shellReady) PeakTokens.Color.Success else PeakTokens.Color.Warning,
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.height(14.dp))
        GlassSection(title = "ADB commands", subtitle = "Copy these commands to Wireless Debugging / ADB") {
            listOf(
                "adb shell settings put game_overlay <GAME_PACKAGE> mode=2,fps=120",
                "adb shell cmd game mode performance <GAME_PACKAGE>",
                "adb shell am force-stop <GAME_PACKAGE>",
                "adb shell dumpsys gfxinfo <GAME_PACKAGE> framestats"
            ).forEach { cmd ->
                PeakGlassSurface(spec = GlassSpec(depth = GlassDepth.RAISED), contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth(), onClick = { clipboard.setText(AnnotatedString(cmd)) }) {
                    Text(cmd, color = PeakTokens.Color.TextPrimary, fontSize = 10.sp)
                }
                Spacer(Modifier.height(7.dp))
            }
            GlassButton(text = "OPEN WIRELESS DEBUGGING", onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } }, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(14.dp))
        GlassSection(title = "Safety", subtitle = "PeakRide fail-closed rules") {
            Text("Unsupported commands are not executed. Thermal protection, SELinux and hardware trip points are never disabled. Shizuku + ADB may coexist, but Elevated Session remains user-controlled.", color = PeakTokens.Color.TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}
