package peakride.android

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import peakride.core.capabilities.Capability
import peakride.core.capabilities.DevicePerformanceProfile
import peakride.core.entitlement.CapabilityState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Real Android capability scan. Runtime guards; honest UNAVAILABLE; no fabricated data. */
object CapabilityScanner {
    fun scan(context: Context): DevicePerformanceProfile {
        val caps = mutableListOf<Capability>()
        // hardware
        val pm = context.packageManager
        val hasVulkan = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            pm.hasSystemFeature("android.hardware.vulkan.version")
        caps += Capability("graphics.vulkan", "Vulkan", if (hasVulkan) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE)
        caps += Capability("graphics.opengles", "OpenGL ES", CapabilityState.SUPPORTED, Build.VERSION.SDK_INT.toString())
        // Game Mode API (Android 12+/API31); runtime check, never assume
        val gameModeSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        // Permission + binder is not enough: the shell user service must actually be connected.
        // Give a freshly requested bind a few seconds (this runs off the main thread); the UI also
        // re-scans when the service connects, so a slow start corrects itself.
        val shizukuVerified = runCatching {
            peakride.android.shizuku.ShizukuManager.verifyService() &&
                peakride.android.shizuku.ShizukuManager.awaitShell(4000L)
        }.getOrDefault(false)
        caps += Capability("gamemode", "Android Game Mode", if (gameModeSupported && shizukuVerified) CapabilityState.SUPPORTED else if (gameModeSupported) CapabilityState.LIMITED else CapabilityState.UNAVAILABLE, reason = if (shizukuVerified) "verified Shizuku shell backend" else "Game Mode control requires API 31+ plus a verified elevated backend")
        caps += Capability("appstandby", "Active standby bucket", if (shizukuVerified) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE, reason = "requires verified Shizuku/ADB shell")
        // thermal (API 29+)
        val thermalCap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE
        caps += Capability("thermal", "Thermal status", thermalCap, reason = "PowerManager.getCurrentThermalStatus requires API 29+")
        // display
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val display: Display = wm.defaultDisplay
        val metrics = DisplayMetrics(); @Suppress("DEPRECATION") display.getRealMetrics(metrics)
        val resolution = "${metrics.widthPixels} x ${metrics.heightPixels}"
        val rates = mutableListOf<Float>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display.supportedModes?.forEach { rates.add(it.refreshRate) }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION") display.supportedRefreshRates?.forEach { rates.add(it) }
        }
        if (rates.isEmpty()) @Suppress("DEPRECATION") rates.add(display.refreshRate)
        val current = @Suppress("DEPRECATION") display.refreshRate
        val refreshControl = peakride.android.shizuku.ShizukuManager.shellReady && rates.size > 1
        caps += Capability("display.refresh", "Refresh-rate selection",
            if (refreshControl) CapabilityState.SUPPORTED else CapabilityState.LIMITED,
            reason = if (refreshControl) "System refresh-rate floor can be set through the verified Shizuku shell; the result is read back after applying"
            else "Supported modes are detected. Connect Shizuku to set the refresh rate; without it Android decides per app")
        // RAM
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo(); am.getMemoryInfo(memInfo)
        // battery
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val battTempRaw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW); -1
        } else -1
        // Storage (real, from the data partition)
        val storageTotal = runCatching {
            val st = android.os.StatFs(android.os.Environment.getDataDirectory().path)
            st.blockCountLong * st.blockSizeLong
        }.getOrNull()
        val gpuName = readGpuRenderer()
        // Shizuku/root: honest, no fake
        val shizukuState = if (shizukuVerified) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE
        caps += Capability("shizuku", "Shizuku", shizukuState, reason = if (shizukuVerified) "shell service connected" else (peakride.android.shizuku.ShizukuManager.lastError ?: "Shizuku service not connected"))
        val rootState = runCatching { peakride.android.root.RootManager.detect() }
            .getOrDefault(CapabilityState.UNAVAILABLE)
        caps += Capability("root", "Root", rootState, reason = "optional root control backend is not implemented")
        // permissions are separate and verified elsewhere
        return DevicePerformanceProfile(
            deviceModel = Build.MODEL ?: "Unavailable",
            manufacturer = Build.MANUFACTURER ?: "Unavailable",
            os = "Android ${Build.VERSION.RELEASE ?: "?"}",
            apiLevel = Build.VERSION.SDK_INT,
            cpuArch = Build.SUPPORTED_ABIS?.firstOrNull() ?: "Unavailable",
            cpuCores = Runtime.getRuntime().availableProcessors(),
            gpu = gpuName ?: "Unavailable",
            storageTotalBytes = storageTotal,
            ramTotalBytes = memInfo.totalMem,
            displayResolution = resolution,
            supportedRefreshRates = rates.distinct().sorted(),
            currentRefreshRate = current,
            thermalCapability = thermalCap,
            shizuku = shizukuState,
            root = rootState,
            capabilities = caps
        )
    }

    /** Marketing SoC name when the platform exposes it (API 31+), else the board hardware string. */
    fun socName(): String {
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOfNotNull(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
                .filter { it.isNotBlank() && !it.equals("unknown", true) }
                .joinToString(" ")
        } else ""
        return soc.ifBlank { Build.HARDWARE?.takeIf { it.isNotBlank() } ?: "Unavailable" }
    }

    /** Real GPU name from a throw-away offscreen EGL context. Null if the driver refuses. */
    private fun readGpuRenderer(): String? {
        var display: android.opengl.EGLDisplay? = null
        var surface: android.opengl.EGLSurface? = null
        var ctx: android.opengl.EGLContext? = null
        return try {
            display = android.opengl.EGL14.eglGetDisplay(android.opengl.EGL14.EGL_DEFAULT_DISPLAY)
            val ver = IntArray(2)
            if (!android.opengl.EGL14.eglInitialize(display, ver, 0, ver, 1)) return null
            val attribs = intArrayOf(
                android.opengl.EGL14.EGL_RENDERABLE_TYPE, android.opengl.EGL14.EGL_OPENGL_ES2_BIT,
                android.opengl.EGL14.EGL_SURFACE_TYPE, android.opengl.EGL14.EGL_PBUFFER_BIT,
                android.opengl.EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
            val num = IntArray(1)
            android.opengl.EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, num, 0)
            val config = configs[0] ?: return null
            surface = android.opengl.EGL14.eglCreatePbufferSurface(
                display, config, intArrayOf(android.opengl.EGL14.EGL_WIDTH, 1, android.opengl.EGL14.EGL_HEIGHT, 1, android.opengl.EGL14.EGL_NONE), 0
            )
            ctx = android.opengl.EGL14.eglCreateContext(
                display, config, android.opengl.EGL14.EGL_NO_CONTEXT,
                intArrayOf(android.opengl.EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, android.opengl.EGL14.EGL_NONE), 0
            )
            if (!android.opengl.EGL14.eglMakeCurrent(display, surface, surface, ctx)) return null
            android.opengl.GLES20.glGetString(android.opengl.GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching {
                val d = display
                if (d != null) {
                    android.opengl.EGL14.eglMakeCurrent(d, android.opengl.EGL14.EGL_NO_SURFACE, android.opengl.EGL14.EGL_NO_SURFACE, android.opengl.EGL14.EGL_NO_CONTEXT)
                    surface?.let { android.opengl.EGL14.eglDestroySurface(d, it) }
                    ctx?.let { android.opengl.EGL14.eglDestroyContext(d, it) }
                    android.opengl.EGL14.eglTerminate(d)
                }
            }
        }
    }
}
