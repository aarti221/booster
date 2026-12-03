package peakride.android.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.permissions.LivePermissions
import peakride.core.permissions.PermissionState
import peakride.core.permissions.PermissionCatalog
import peakride.android.shizuku.ShizukuManager
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens

private data class PermissionRow(val key: String, val name: String, val why: String)

private val permissionRows = listOf(
    PermissionRow(LivePermissions.KEY_OVERLAY, "Overlay", "Gaming HUD metrics overlay"),
    PermissionRow(LivePermissions.KEY_USAGE, "Usage Access", "Foreground game detection"),
    PermissionRow(LivePermissions.KEY_NOTIFICATIONS, "Notifications", "Session, thermal and performance alerts"),
    PermissionRow(LivePermissions.KEY_ACCESSIBILITY, "Accessibility", "Optional features only"),
    PermissionRow(LivePermissions.KEY_PHONE, "Phone", "Gaming Call Mode only"),
    PermissionRow(LivePermissions.KEY_SHIZUKU, "Shizuku", "Advanced system controls"),
    PermissionRow(LivePermissions.KEY_ROOT, "Root", "Advanced controls; optional"),
    PermissionRow(LivePermissions.KEY_DND, "Do Not Disturb access", "Optional quiet-mode integration"),
    PermissionRow(LivePermissions.KEY_NOTIFICATION_LISTENER, "Notification listener", "Optional notification-aware features")
)

/**
 * Permissions Center. Every state is read from the system right now; the buttons open the real
 * Android settings screens, and nothing is displayed as granted until the system reports it.
 */
@Composable
fun PermissionCenter(modifier: Modifier = Modifier) {
    val states = LivePermissions.state.value
    val context = LocalContext.current
    val shizukuState = states[LivePermissions.KEY_SHIZUKU] ?: PermissionState.UNAVAILABLE

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 20.dp)
    ) {
        GlassSection(title = "Shizuku", subtitle = "Optional shell identity · never treated as root") {
            PeakGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                spec = GlassSpec(
                    depth = GlassDepth.FLOATING,
                    glow = if (shizukuState == PermissionState.GRANTED) 0.45f else 0.20f,
                    cornerRadius = 18f
                ),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(
                                    if (shizukuState == PermissionState.GRANTED) PeakTokens.Color.Success
                                    else PeakTokens.Color.Warning,
                                    CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = shizukuState.name.replace('_', ' '),
                            color = if (shizukuState == PermissionState.GRANTED) PeakTokens.Color.Success else PeakTokens.Color.Warning,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (ShizukuManager.isAvailable) {
                            "Shizuku granted${if (ShizukuManager.isRoot) " (root)" else " (shell)"}. " +
                                "Real frame data is readable through a read-only diagnostic, and no " +
                                "performance control action is enabled by Shizuku."
                        } else {
                            "Grant Shizuku to read real frame-time telemetry through a read-only diagnostic. " +
                                "AETHER works without it."
                        },
                        color = PeakTokens.Color.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                    if (shizukuState != PermissionState.GRANTED) {
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassButton(
                            text = "GRANT SHIZUKU",
                            onClick = {
                                ShizukuManager.requestPermission()
                                LiveMetrics.onShizukuChanged()
                                LivePermissions.refresh(context)
                            },
                            primary = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "System permissions", subtitle = "Read live from Android · tap to open the real setting") {
            permissionRows.forEach { row ->
                val state = states[row.key] ?: PermissionState.NOT_REQUESTED
                PermissionModule(
                    name = row.name,
                    why = row.why,
                    state = state,
                    onOpenSettings = { openSettingsFor(context, row.key) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        GlassSection(title = "Permission guidance", subtitle = "Why access is requested and what happens if declined") {
            PermissionCatalog.entries.forEach { descriptor ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                    Text(descriptor.title, color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("WHY: ${descriptor.purpose}", color = PeakTokens.Color.TextSecondary, fontSize = 10.sp, lineHeight = 14.sp)
                    Text("ENABLE: ${descriptor.enableInstructions}", color = PeakTokens.Color.TextMuted, fontSize = 9.sp, lineHeight = 13.sp)
                    Text("VERIFY: ${descriptor.verification}", color = PeakTokens.Color.TextMuted, fontSize = 9.sp, lineHeight = 13.sp)
                    Text("IF DECLINED: ${descriptor.declinedBehavior}", color = PeakTokens.Color.Warning, fontSize = 9.sp, lineHeight = 13.sp)
                }
            }
        }

        if (states.isEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Permission state is still loading…",
                color = PeakTokens.Color.TextMuted,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "AETHER never shows a permission as granted unless Android reports it. " +
                "Unavailable permissions stay unavailable.",
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun PermissionModule(
    name: String,
    why: String,
    state: PermissionState,
    onOpenSettings: () -> Unit
) {
    val stateColor = when (state) {
        PermissionState.GRANTED -> PeakTokens.Color.Success
        PermissionState.DENIED -> PeakTokens.Color.Danger
        PermissionState.UNAVAILABLE -> PeakTokens.Color.TextMuted
        else -> PeakTokens.Color.Warning
    }
    val canOpen = state != PermissionState.GRANTED && state != PermissionState.UNAVAILABLE
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.12f, cornerRadius = 16f),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(14.dp),
        onClick = if (canOpen) onOpenSettings else null
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = stateColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = name,
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(stateColor, CircleShape)
                )
                Spacer(modifier = Modifier.size(5.dp))
                Text(
                    text = state.name.replace('_', ' '),
                    color = stateColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = why,
                color = PeakTokens.Color.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
            if (canOpen) {
                Spacer(modifier = Modifier.height(10.dp))
                GlassButton(
                    text = "OPEN SETTINGS",
                    onClick = onOpenSettings,
                    primary = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun openSettingsFor(context: Context, key: String) {
    val intent = when (key) {
        LivePermissions.KEY_OVERLAY ->
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        LivePermissions.KEY_USAGE -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        LivePermissions.KEY_NOTIFICATIONS ->
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        LivePermissions.KEY_ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        LivePermissions.KEY_DND -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        LivePermissions.KEY_NOTIFICATION_LISTENER -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        LivePermissions.KEY_SHIZUKU -> Intent("moe.shizuku.manager.permission.API_V23")
            .setPackage("moe.shizuku.manager")
        LivePermissions.KEY_ROOT ->
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
