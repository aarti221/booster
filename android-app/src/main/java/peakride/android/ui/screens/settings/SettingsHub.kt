package peakride.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.design.PeakBackground
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassMaterial
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.LocalGlassController
import peakride.android.ui.glass.PeakCore
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.nav.ZoneHeader
import peakride.android.ui.tokens.PeakTokens
import java.util.Locale

private data class SettingModule(
    val key: String,
    val display: String,
    val description: String,
    val icon: ImageVector,
    val state: String
)

/**
 * Settings hub. Each entry is an individual glass module with its own icon, description and
 * state; nothing is a single-line row and every module opens the real screen behind [key].
 */
@Composable
fun SettingsHub(modifier: Modifier = Modifier, onOpenCategory: (String) -> Unit = {}) {
    val controller = LocalGlassController.current
    val config = controller?.config
    val modules = listOf(
        SettingModule("Account & Profile", "Account & Profile", "Plan, entitlements and coupon redemption", Icons.Filled.Person, "OPEN"),
        SettingModule("Premium", "Premium", "Rewarded access, plans and entitlement status", Icons.Filled.Star, "OPEN"),
        SettingModule("ADB & Elevated", "ADB & Elevated", "Wireless debugging, Shizuku and verified elevated session", Icons.Filled.Terminal, "OPEN"),
        SettingModule("Shell Terminal", "Shell Terminal", "Run commands through the Shizuku shell service and see why telemetry is unavailable", Icons.Filled.Terminal, "OPEN"),
        SettingModule("Gyro Center", "Gyro Center", "Live sensor, sensitivity and per-game controls", Icons.Filled.ScreenRotation, "OPEN"),
        SettingModule("Device", "Device", "Processor, GPU, RAM, display and battery report", Icons.Filled.Smartphone, "OPEN"),
        SettingModule("Adaptive Engine", "Adaptive Engine", "Bottleneck detection, transactions and rollback", Icons.Filled.Tune, "OPEN"),
        SettingModule("Display & Smoothness", "Display & Smoothness", "Refresh rate, frame pacing and animation cost", Icons.Filled.Speed, "OPEN"),
        SettingModule("Performance", "Performance", "CPU, GPU and I/O actions with capability status", Icons.Filled.Bolt, "OPEN"),
        SettingModule("Thermal & Battery", "Thermal & Battery", "Thermal protection and battery-aware behaviour", Icons.Filled.Thermostat, "OPEN"),
        SettingModule("Memory", "Memory", "RAM and zRAM awareness, background workload", Icons.Filled.Memory, "OPEN"),
        SettingModule("Games", "Games", "Detection, profiles and launch optimisation", Icons.Filled.SportsEsports, "OPEN"),
        SettingModule("Overlay", "Overlay", "Gaming Swipe Panel, HUD metrics, edge dock and opacity", Icons.Filled.Gamepad, "OPEN"),
        SettingModule("Input", "Input", "Controller, keyboard, mouse and input backends", Icons.Filled.Gamepad, "OPEN"),
        SettingModule("Mapping Editor", "Mapping Editor", "Normalized control layout editor, test pad and JSON profiles", Icons.Filled.Tune, "OPEN"),
        SettingModule("Screen Recording", "Screen Recording", "MediaProjection screenshot, video recording and audio", Icons.Filled.Bolt, "OPEN"),
        SettingModule("Automation", "Automation", "Safe rule-based game session and thermal triggers", Icons.Filled.Tune, "OPEN"),
        SettingModule("Network", "Network", "Ping, jitter, packet loss and live diagnostics", Icons.Filled.Wifi, "OPEN"),
        SettingModule("Call Mode", "Call Mode", "Gaming call handling, opt-in only", Icons.Filled.Call, "OPEN"),
        SettingModule("Visual Lab", "Glass Lab", "Material, density, depth, motion and presets", Icons.Filled.Palette, "OPEN"),
        SettingModule("Permissions", "Permissions", "Overlay, usage access, notifications, Shizuku, root", Icons.Filled.Security, "REVIEW"),
        SettingModule("Privacy & Security", "Privacy & Security", "Local telemetry, crash reports and data export", Icons.Filled.Security, "OPEN"),
        SettingModule("Notifications", "Notifications", "Performance, thermal and session alerts", Icons.Filled.Notifications, "OPEN"),
        SettingModule("Data & Storage", "Data & Storage", "Cache, export, history and reset", Icons.Filled.Storage, "OPEN"),
        SettingModule("Advanced", "Advanced", "Capability matrix, simulation, debug telemetry", Icons.Filled.Build, "OPEN"),
        SettingModule("Update Center", "Update Center", "Stable, Beta and Developer release channels", Icons.Filled.SystemUpdate, "CHECK"),
        SettingModule("About", "About", "Version, licences, privacy, terms, changelog", Icons.Filled.Info, "OPEN")
    )

    Box(modifier = modifier.fillMaxSize()) {
        PeakBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 112.dp)
        ) {
            ZoneHeader(title = "Settings", subtitle = "Real controls · every module opens a working screen")

            Spacer(modifier = Modifier.height(16.dp))

            // Glass Lab hero.
            PeakGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                spec = GlassSpec(
                    material = GlassMaterial.LIQUID,
                    depth = GlassDepth.HOLOGRAPHIC,
                    glow = 0.45f,
                    cornerRadius = 24f
                ),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PeakCore(
                            active = true,
                            value = "${((config?.density ?: 0.55f) * 100f).toInt()}",
                            label = "GLASS",
                            sublabel = config?.material?.let {
                                if (it == GlassMaterial.LIQUID) "Liquid" else "Frosty"
                            } ?: "Material",
                            coreSize = 96.dp,
                            quality = config?.quality ?: peakride.android.ui.glass.EffectQuality.HIGH,
                            reducedMotion = config?.reducedMotion ?: false
                        )
                        Spacer(modifier = Modifier.size(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GLASS LAB",
                                color = PeakTokens.Color.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Shape every surface, then keep it across restarts.",
                                color = PeakTokens.Color.TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            GlassButton(
                                text = "OPEN GLASS LAB",
                                onClick = { onOpenCategory("Visual Lab") },
                                primary = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                modules.forEach { module ->
                    SettingModuleCard(module = module, onClick = { onOpenCategory(module.key) })
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Appearance is stored locally. Nothing on this screen changes a measured value.",
                color = PeakTokens.Color.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun SettingModuleCard(module: SettingModule, onClick: () -> Unit) {
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.RAISED, cornerRadius = 18f, glow = 0.16f),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        PeakTokens.Color.AccentPrimary.copy(alpha = 0.10f),
                        RoundedCornerShape(13.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = module.icon,
                    contentDescription = null,
                    tint = PeakTokens.Color.AccentPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = module.display,
                        color = PeakTokens.Color.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(
                                if (module.state == "REVIEW") PeakTokens.Color.Warning
                                else PeakTokens.Color.Success,
                                CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = module.state.uppercase(Locale.ROOT),
                        color = if (module.state == "REVIEW") PeakTokens.Color.Warning else PeakTokens.Color.TextMuted,
                        fontSize = 8.sp,
                        letterSpacing = 0.8.sp
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = module.description,
                    color = PeakTokens.Color.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            Spacer(modifier = Modifier.size(6.dp))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "Open ${module.display}",
                tint = PeakTokens.Color.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
