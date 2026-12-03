package peakride.android.capabilities

import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.InputDevice
import peakride.android.root.RootManager
import peakride.android.shizuku.ShizukuManager
import peakride.core.capabilities.*
import peakride.core.entitlement.CapabilityState

/**
 * Device capability inspection based on Android APIs and actual settings state.
 * Hardware/API/permission/operational evidence is kept separate. A projection API
 * being present does not mean the user has granted capture consent.
 */
class DeviceCapabilityEngine(private val context: Context) {
    private val app = context.applicationContext
    private val registry = CapabilityRegistry()

    fun inspect(): DeviceCompatibilityReport {
        val now = System.currentTimeMillis()
        val pm = app.packageManager
        val inputIds = InputDevice.getDeviceIds().toList()
        val devices = inputIds.toList().mapNotNull { InputDevice.getDevice(it) }.filterNot { it.isVirtual }
        val hasKeyboard = devices.any { it.keyboardType != InputDevice.KEYBOARD_TYPE_NONE || hasSource(it, InputDevice.SOURCE_KEYBOARD) }
        val hasMouse = devices.any { hasSource(it, InputDevice.SOURCE_MOUSE) }
        val hasController = devices.any { hasSource(it, InputDevice.SOURCE_GAMEPAD) || hasSource(it, InputDevice.SOURCE_JOYSTICK) }
        val overlay = runCatching { Settings.canDrawOverlays(app) }.getOrDefault(false)
        val accessibility = accessibilityEnabled()
        val shizuku = runCatching { ShizukuManager.verifyService() && ShizukuManager.isAvailable }.getOrDefault(false)
        val root = runCatching { RootManager.detect() == CapabilityState.SUPPORTED }.getOrDefault(false)
        val mediaProjectionApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
        val thermalApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val notificationListener = notificationListenerEnabled()
        val dnd = runCatching {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                (app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).isNotificationPolicyAccessGranted
        }.getOrDefault(false)
        val pip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            pm.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        val network = app.getSystemService(Context.CONNECTIVITY_SERVICE) != null
        val battery = app.getSystemService(Context.BATTERY_SERVICE) != null
        val cpuTelemetry = runCatching { java.io.File("/proc/stat").canRead() }.getOrDefault(false)
        val gpuTelemetry = false // No public Android API guarantees another app's GPU utilization.
        val fpsTelemetry = false // SurfaceFlinger/game frame data is not generally app-readable.

        add("overlay", "Display overlay", true, true, overlay, now, "Settings.canDrawOverlays", if (overlay) emptyList() else listOf("User must grant special app access"), permissionGranted = overlay)
        add("accessibility", "Accessibility service", true, true, accessibility, now, "Secure enabled-service setting", if (accessibility) emptyList() else listOf("Service is optional; gestures remain unavailable until enabled"), permissionGranted = accessibility)
        add("shizuku", "Shizuku service", true, true, shizuku, now, "Shizuku binder verification", if (shizuku) emptyList() else listOf("Shizuku is optional and does not imply root"), permissionGranted = shizuku)
        add("root", "Root access", root, true, root, now, "RootManager detection", if (root) emptyList() else listOf("No root backend available"))
        add("keyboard", "Physical keyboard", hasKeyboard, true, hasKeyboard, now, "InputDevice enumeration", emptyList())
        add("mouse", "Physical mouse", hasMouse, true, hasMouse, now, "InputDevice enumeration", emptyList())
        add("controller", "Game controller", hasController, true, hasController, now, "InputDevice enumeration", emptyList())
        add("cpu_telemetry", "CPU telemetry", cpuTelemetry, true, cpuTelemetry, now, "/proc/stat readability", if (cpuTelemetry) listOf("Readability does not guarantee per-core frequency access") else listOf("CPU load source unavailable"))
        add("gpu_telemetry", "GPU utilization telemetry", false, false, false, now, "No portable public Android utilization API", listOf("GPU utilization is unavailable unless a verified vendor or privileged provider exists"))
        add("fps", "Cross-app FPS", false, false, false, now, "No general public cross-app FPS API", listOf("FPS must remain unavailable unless a trusted frame-stat source is verified"))
        add("thermal", "Thermal status API", thermalApi, thermalApi, thermalApi, now, "PowerManager thermal status API", if (thermalApi) emptyList() else listOf("Requires Android 10+"))
        add("battery", "Battery information", battery, true, battery, now, "BatteryManager service", emptyList())
        add("network", "Network diagnostics", network, true, network, now, "ConnectivityManager service", listOf("Internet ping requires explicit endpoint probes"))
        add("media_projection", "Screen capture", mediaProjectionApi, mediaProjectionApi, false, now, "MediaProjectionManager API", listOf("Fresh user consent is required for each projection session"), permissionGranted = false)
        add("internal_audio", "Internal audio capture", Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q, Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q, false, now, "AudioPlaybackCapture API", listOf("Requires MediaProjection consent and source-app capture policy support"), permissionGranted = false)
        add("dnd", "Do Not Disturb access", Build.VERSION.SDK_INT >= Build.VERSION_CODES.M, true, dnd, now, "NotificationManager policy access", if (dnd) emptyList() else listOf("Special access required"), permissionGranted = dnd)
        add("notification_listener", "Notification listener", true, true, notificationListener, now, "Enabled notification listener services", if (notificationListener) emptyList() else listOf("Not enabled; NEXOS does not read notifications"), permissionGranted = notificationListener)
        add("picture_in_picture", "Picture-in-picture", pip, true, pip, now, "PackageManager feature query", emptyList())
        return registry.snapshot("${Build.MANUFACTURER} ${Build.MODEL}".trim(), Build.VERSION.SDK_INT, now)
    }

    private fun add(id: String, name: String, hardware: Boolean, api: Boolean, operational: Boolean, now: Long, source: String, limitations: List<String>, permissionGranted: Boolean = true) {
        val state = CapabilityStateResolver.resolve(hardware, api, permissionGranted, operational)
        registry.update(DeviceCapability(id, name, state, listOf(
            CapabilityEvidence(CapabilityFacet.HARDWARE, hardware),
            CapabilityEvidence(CapabilityFacet.API, api),
            CapabilityEvidence(CapabilityFacet.PERMISSION, permissionGranted),
            CapabilityEvidence(CapabilityFacet.OPERATIONAL, operational)
        ), source, now, limitations))
    }

    private fun hasSource(device: InputDevice, source: Int) = (device.sources and source) == source

    private fun accessibilityEnabled(): Boolean = runCatching {
        val enabled = Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        enabled.split(':').any { it.contains(app.packageName, ignoreCase = true) }
    }.getOrDefault(false)

    private fun notificationListenerEnabled(): Boolean = runCatching {
        val raw = Settings.Secure.getString(app.contentResolver, "enabled_notification_listeners").orEmpty()
        raw.split(':').any { it.startsWith(app.packageName) }
    }.getOrDefault(false)
}

/** Small diagnostic facade used by UI/view-models; each call takes a fresh snapshot. */
class CapabilityDiagnosticService(context: Context) {
    private val engine = DeviceCapabilityEngine(context)
    fun latestReport(): DeviceCompatibilityReport = engine.inspect()
    fun capability(id: String): DeviceCapability? = latestReport().capability(id)
}
