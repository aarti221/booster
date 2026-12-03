package peakride.android.permissions

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import peakride.core.permissions.PermissionState

/**
 * Reads the real, current permission state of the device. Nothing here is assumed or
 * defaulted to GRANTED: each entry is decided by the actual system query.
 */
object LivePermissions {

    const val KEY_OVERLAY = "overlay"
    const val KEY_USAGE = "usage"
    const val KEY_NOTIFICATIONS = "notifications"
    const val KEY_ACCESSIBILITY = "accessibility"
    const val KEY_PHONE = "phone"
    const val KEY_SHIZUKU = "shizuku"
    const val KEY_ROOT = "root"
    const val KEY_DND = "dnd"
    const val KEY_NOTIFICATION_LISTENER = "notification_listener"

    private val mutable = mutableStateOf<Map<String, PermissionState>>(emptyMap())
    val state: State<Map<String, PermissionState>> = mutable

    fun read(context: Context): Map<String, PermissionState> {
        val app = context.applicationContext
        peakride.android.shizuku.ShizukuManager.verifyService()
        return mapOf(
            KEY_OVERLAY to overlayState(app),
            KEY_USAGE to usageState(app),
            KEY_NOTIFICATIONS to notificationState(app),
            KEY_ACCESSIBILITY to accessibilityState(app),
            KEY_PHONE to permissionState(app, Manifest.permission.READ_PHONE_STATE),
            KEY_SHIZUKU to shizukuState(),
            KEY_ROOT to rootState(),
            KEY_DND to dndState(app),
            KEY_NOTIFICATION_LISTENER to notificationListenerState(app)
        )
    }

    fun publish(result: Map<String, PermissionState>) { mutable.value = result }

    fun refresh(context: Context) {
        publish(read(context))
    }

    fun isGranted(key: String): Boolean = mutable.value[key] == PermissionState.GRANTED

    private fun permissionState(context: Context, perm: String): PermissionState {
        val granted = context.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
        return if (granted) PermissionState.GRANTED else PermissionState.NOT_REQUESTED
    }

    private fun overlayState(context: Context): PermissionState =
        if (Settings.canDrawOverlays(context)) PermissionState.GRANTED else PermissionState.REQUIRES_SETTINGS

    private fun usageState(context: Context): PermissionState = try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        }
        if (mode == AppOpsManager.MODE_ALLOWED) PermissionState.GRANTED else PermissionState.REQUIRES_SETTINGS
    } catch (e: Exception) {
        PermissionState.UNAVAILABLE
    }

    private fun notificationState(context: Context): PermissionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        permissionState(context, Manifest.permission.POST_NOTIFICATIONS)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (mgr.areNotificationsEnabled()) PermissionState.GRANTED else PermissionState.REQUIRES_SETTINGS
    } else {
        PermissionState.UNAVAILABLE
    }

    private fun accessibilityState(context: Context): PermissionState = try {
        val enabled = android.provider.Settings.Secure.getString(
            context.contentResolver,
            android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: ""
        if (enabled.split(':').any { it.startsWith(context.packageName) }) PermissionState.GRANTED else PermissionState.NOT_REQUESTED
    } catch (e: Exception) {
        PermissionState.UNAVAILABLE
    }

    private fun shizukuState(): PermissionState =
        if (peakride.android.shizuku.ShizukuManager.isAvailable) PermissionState.GRANTED
        else PermissionState.UNAVAILABLE


    private fun dndState(context: Context): PermissionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (manager.isNotificationPolicyAccessGranted) PermissionState.GRANTED else PermissionState.REQUIRES_SETTINGS
        }.getOrDefault(PermissionState.UNAVAILABLE)
    } else PermissionState.UNAVAILABLE

    private fun notificationListenerState(context: Context): PermissionState = runCatching {
        val raw = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        if (raw.split(':').any { it.startsWith(context.packageName) }) PermissionState.GRANTED
        else PermissionState.REQUIRES_SETTINGS
    }.getOrDefault(PermissionState.UNAVAILABLE)

    private fun rootState(): PermissionState {
        return try {
            if (peakride.android.shizuku.ShizukuManager.isRoot) PermissionState.GRANTED
            else when (peakride.android.root.RootManager.detect()) {
                peakride.core.entitlement.CapabilityState.SUPPORTED -> PermissionState.GRANTED
                peakride.core.entitlement.CapabilityState.REQUIRE_ROOT -> PermissionState.REQUIRES_ROOT
                peakride.core.entitlement.CapabilityState.REQUIRE_SHIZUKU -> PermissionState.REQUIRES_SHIZUKU
                peakride.core.entitlement.CapabilityState.REQUIRES_PERMISSION -> PermissionState.REQUIRES_SETTINGS
                peakride.core.entitlement.CapabilityState.LIMITED -> PermissionState.GRANTED
                else -> PermissionState.UNAVAILABLE
            }
        } catch (e: Throwable) {
            PermissionState.UNAVAILABLE
        }
    }
}
