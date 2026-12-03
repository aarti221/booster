package peakride.android.ui.screens.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import peakride.android.entitlement.LocalEntitlementStore
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.design.PeakBackground
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassIconButton
import peakride.android.ui.lab.GlassLabScreen
import peakride.android.ui.screens.CapabilityMatrixScreen
import peakride.android.ui.screens.EntitlementDashboard
import peakride.android.ui.screens.MappingEditorScreen
import peakride.android.ui.screens.PermissionCenter
import peakride.android.ui.screens.RedeemCouponScreen
import peakride.android.ui.screens.PremiumCenterScreen
import peakride.android.ui.tokens.PeakTokens
import peakride.core.capabilities.DevicePerformanceProfile

/** Routes the settings hub into the implemented setting screens. */
@Composable
fun SettingsDestination(
    title: String,
    profile: DevicePerformanceProfile,
    onBack: () -> Unit,
    onRedeem: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(modifier = modifier.fillMaxSize()) {
        PeakBackground()
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.Filled.ArrowBack,
                    contentDescription = "Back to settings",
                    onClick = onBack
                )
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.uppercase(),
                        color = PeakTokens.Color.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "AETHER settings",
                        color = PeakTokens.Color.TextMuted,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp
                    )
                }
            }
            when (title) {
                "Premium" -> PremiumCenterScreen(Modifier.weight(1f))
                "ADB & Elevated" -> ADBElevatedSettings(Modifier.weight(1f))
                "Shell Terminal" -> ShellTerminalScreen(Modifier.weight(1f))
                "Gyro Center" -> GyroCenterSettings(Modifier.weight(1f))
                "Account & Profile" -> Column(Modifier.weight(1f)) {
                    GlassButton(
                        text = "REDEEM COUPON",
                        onClick = onRedeem,
                        primary = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    EntitlementDashboard(
                        modifier = Modifier.weight(1f),
                        plan = LocalEntitlementStore.plan(context),
                        owner = LocalEntitlementStore.plan(context) == LocalEntitlementStore.OWNER_PLAN
                    )
                }
                "Device" -> CapabilityMatrixScreen(modifier = Modifier.weight(1f), profile = profile)
                "Adaptive Engine" -> AdaptiveEngineSettings(Modifier.weight(1f))
                "Display & Smoothness" -> DisplaySettings(Modifier.weight(1f))
                "Performance" -> AdvancedSettings(Modifier.weight(1f))
                "Thermal & Battery" -> ThermalBatterySettings(Modifier.weight(1f))
                "Memory" -> MemorySettings(Modifier.weight(1f))
                "Games" -> GamesSettings(Modifier.weight(1f))
                "Overlay" -> OverlaySettings(Modifier.weight(1f))
                "Input" -> InputSettings(Modifier.weight(1f))
                "Mapping Editor" -> MappingEditorScreen(Modifier.weight(1f))
                "Screen Recording" -> RecordingSettings(Modifier.weight(1f))
                "Automation" -> AutomationSettings(Modifier.weight(1f))
                "Network" -> NetworkSettings(Modifier.weight(1f))
                "Call Mode" -> CallModeSettings(Modifier.weight(1f))
                "Visual Lab" -> GlassLabScreen(Modifier.weight(1f))
                "Permissions" -> PermissionCenter(Modifier.weight(1f))
                "Privacy & Security" -> PrivacySecuritySettings(Modifier.weight(1f))
                "Notifications" -> NotificationsSettings(Modifier.weight(1f))
                "Data & Storage" -> DataStorageSettings(Modifier.weight(1f))
                "Advanced" -> AdvancedSettings(Modifier.weight(1f))
                "Update Center" -> UpdateCenterScreen(Modifier.weight(1f))
                "About" -> AboutSettings(Modifier.weight(1f))
                "Redeem Coupon" -> RedeemCouponScreen(
                    modifier = Modifier.weight(1f),
                    onRedeem = { code ->
                        if (LocalEntitlementStore.redeemDevCoupon(context, code)) "Coupon redeemed successfully. OWNER access enabled."
                        else "Invalid or unavailable coupon. No entitlement was changed."
                    }
                )
                else -> Text(
                    text = "This setting is unavailable.",
                    color = PeakTokens.Color.TextMuted,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}
