package peakride.android.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import peakride.android.shell.IPeakShell
import peakride.android.shell.PeakShellService
import peakride.core.entitlement.CapabilityState
import rikka.shizuku.Shizuku

/** Result of a real shell process executed with Shizuku (shell/root) identity. */
data class ShellResult(val exitCode: Int, val stdout: String, val stderr: String) {
    val ok: Boolean get() = exitCode == 0
    val output: String get() = if (stdout.isNotBlank()) stdout else stderr
}

/**
 * Optional Shizuku backend. Everything here is capability-checked and fails closed:
 * if Shizuku is missing, denied or dead, every operation reports unavailable.
 * Shell commands run in Shizuku's user service process, never in the app process.
 */
object ShizukuManager {
    const val REQUEST_CODE = 1001

    private var appContext: Context? = null
    private var shellBinder: IBinder? = null
    @Volatile private var shellBinding: Boolean = false

    private val shellConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            shellBinding = false
            shellBinder = service?.takeIf { it.isBinderAlive }
            synchronized(capabilityMatrix) {
                capabilityMatrix["shizuku.shell"] = if (shellReady) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE
                capabilityMatrix["telemetry.gfxinfo"] = if (shellReady) CapabilityState.LIMITED else CapabilityState.UNAVAILABLE
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellBinder = null
            shellBinding = false
            synchronized(capabilityMatrix) {
                capabilityMatrix["shizuku.shell"] = CapabilityState.UNAVAILABLE
                capabilityMatrix["telemetry.gfxinfo"] = CapabilityState.UNAVAILABLE
            }
        }

        override fun onBindingDied(name: ComponentName?) {
            shellBinder = null
            shellBinding = false
            synchronized(capabilityMatrix) {
                capabilityMatrix["shizuku.shell"] = CapabilityState.UNAVAILABLE
                capabilityMatrix["telemetry.gfxinfo"] = CapabilityState.UNAVAILABLE
            }
        }

        override fun onNullBinding(name: ComponentName?) {
            shellBinder = null
            shellBinding = false
            synchronized(capabilityMatrix) {
                capabilityMatrix["shizuku.shell"] = CapabilityState.UNAVAILABLE
                capabilityMatrix["telemetry.gfxinfo"] = CapabilityState.UNAVAILABLE
            }
        }
    }

    @Volatile
    var isAvailable: Boolean = false
        private set

    /** UID 0 means Shizuku runs as root; UID 2000 means shell/adb. */
    @Volatile
    var isRoot: Boolean = false
        private set

    /** Capability matrix built only after a verified Shizuku connection. */
    val capabilityMatrix = mutableMapOf<String, CapabilityState>()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** Verify binder and permission, then bind the shell user service. */
    @Synchronized
    fun verifyService(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || Shizuku.isPreV11() || appContext == null) {
            reset()
            return false
        }
        return try {
            val granted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            val binderAlive = try { Shizuku.getBinder() != null } catch (t: Throwable) { false }
            isAvailable = granted && binderAlive
            isRoot = isAvailable && Shizuku.getUid() == 0

            capabilityMatrix.clear()
            if (isAvailable) {
                capabilityMatrix["shizuku"] = CapabilityState.SUPPORTED
                capabilityMatrix["shizuku.shell"] = if (shellReady) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE
                // Permission is not proof of a connected user-service. Keep diagnostics unavailable
                // until the Binder callback confirms that the shell service is alive.
                capabilityMatrix["telemetry.gfxinfo"] = if (shellReady) CapabilityState.LIMITED else CapabilityState.UNAVAILABLE
                bindShell()
            } else {
                capabilityMatrix["shizuku"] = CapabilityState.UNAVAILABLE
            }
            isAvailable
        } catch (t: Throwable) {
            reset()
            false
        }
    }

    fun requestPermission() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (t: Throwable) {
            // Shizuku not installed; remain unavailable.
        }
    }

    /** True only when the shell user service is connected and alive. */
    val shellReady: Boolean
        get() = shellBinder?.isBinderAlive == true

    /** Run a strictly allowlisted diagnostic. Null when the verified service is unavailable. */
    fun readFrameStats(packageName: String): ShellResult? {
        if (!Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+").matches(packageName)) return null
        val binder = shellBinder
        if (!isAvailable || binder == null || !binder.isBinderAlive) return null
        return try {
            val raw = IPeakShell.Stub.asInterface(binder).diagnostic("gfxinfo", packageName)
            val parts = raw.split(PeakShellService.SEP, limit = 3)
            ShellResult(
                parts[0].toIntOrNull() ?: -1,
                parts.getOrNull(1) ?: "",
                parts.getOrNull(2) ?: ""
            )
        } catch (t: Throwable) {
            null
        }
    }


    /** Read the currently resumed Android activity through a fixed, read-only dumpsys query. */
    fun readForegroundPackage(): String? {
        val binder = shellBinder
        if (!isAvailable || binder == null || !binder.isBinderAlive) return null
        return try {
            val raw = IPeakShell.Stub.asInterface(binder).diagnostic("foreground", "")
            val parts = raw.split(PeakShellService.SEP, limit = 3)
            if ((parts.firstOrNull()?.toIntOrNull() ?: -1) != 0) return null
            val output = parts.getOrNull(1).orEmpty()
            val patterns = listOf(
                Regex("(?:mResumedActivity|topResumedActivity|ResumedActivity)[^\\n]*?\\b([A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+)/"),
                Regex("ActivityRecord\\{[^}]*?\\b([A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+)/")
            )
            patterns.firstNotNullOfOrNull { pattern -> pattern.find(output)?.groupValues?.getOrNull(1) }
        } catch (_: Throwable) { null }
    }

    /** Read the aggregate CPU counters through Shizuku shell; null if unavailable. */
    fun readCpuStat(): ShellResult? {
        val binder = shellBinder
        if (!isAvailable || binder == null || !binder.isBinderAlive) return null
        return try {
            val raw = IPeakShell.Stub.asInterface(binder).diagnostic("cpu.stat", "")
            val parts = raw.split(PeakShellService.SEP, limit = 3)
            ShellResult(parts[0].toIntOrNull() ?: -1, parts.getOrNull(1) ?: "", parts.getOrNull(2) ?: "")
        } catch (_: Throwable) { null }
    }

    /** Small read-only command vocabulary for PeakRide's embedded terminal. Never accepts shell syntax. */
    fun executeTerminalCommand(input: String): String {
        val parts = input.trim().split(Regex("\\s+"))
        return when (parts.firstOrNull()?.lowercase()) {
            "", "help" -> "Available commands:\nhelp\nstatus\ninspect\ncpu\nforeground\ngfxinfo <package.name>\n\nOnly PeakRide-allowlisted read-only diagnostics are accepted."
            "status" -> "Shizuku permission: ${if (isAvailable) "GRANTED" else "NOT GRANTED"}\nShell service: ${if (shellReady) "CONNECTED" else "NOT CONNECTED"}\nIdentity: ${if (isRoot) "root" else if (isAvailable) "shell (UID 2000)" else "app"}"
            "inspect" -> "MODEL: ${Build.MANUFACTURER} ${Build.MODEL}\nDEVICE: ${Build.DEVICE}\nANDROID: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nABI: ${Build.SUPPORTED_ABIS.joinToString()}\nCPU CORES: ${Runtime.getRuntime().availableProcessors()}\nSHIZUKU: ${if (shellReady) "READY" else "UNAVAILABLE"}"
            "cpu" -> {
                val result = readCpuStat()
                if (result == null) "ERROR: Shizuku shell is not connected."
                else if (!result.ok) "ERROR: ${result.stderr.ifBlank { "Cannot read /proc/stat" }}"
                else result.stdout.lineSequence().firstOrNull { it.startsWith("cpu ") } ?: "ERROR: /proc/stat returned no aggregate CPU row."
            }
            "foreground" -> readForegroundPackage()?.let { "Foreground package: $it" } ?: "No foreground package returned. Check Shizuku shell connection."
            "gfxinfo" -> {
                val pkg = parts.getOrNull(1)
                if (pkg == null || !Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+").matches(pkg)) "Usage: gfxinfo com.example.game"
                else readFrameStats(pkg)?.let { result ->
                    if (result.ok) "${result.stdout.take(7000)}${if (result.stdout.length > 7000) "\n… output truncated …" else ""}"
                    else "ERROR: ${result.stderr.ifBlank { "gfxinfo failed (exit ${result.exitCode})" }}"
                } ?: "ERROR: Shizuku shell unavailable."
            }
            else -> "Unknown command. Type 'help'. Raw shell commands are disabled for device safety."
        }
    }

    /** Execute one PeakRide-owned, parameterized performance operation. No arbitrary shell input. */
    fun applyPerformanceOperation(operation: String, packageName: String): ShellResult? {
        if (!isAvailable || !shellReady || !Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+").matches(packageName)) return null
        if (operation !in setOf("gamemode.performance", "gamemode.standard", "standby.active", "standby.working", "compile.speed-profile")) return null
        return try {
            val binder = shellBinder ?: return null
            val raw = IPeakShell.Stub.asInterface(binder).diagnostic(operation, packageName)
            val parts = raw.split(PeakShellService.SEP, limit = 3)
            ShellResult(parts[0].toIntOrNull() ?: -1, parts.getOrNull(1) ?: "", parts.getOrNull(2) ?: "")
        } catch (_: Throwable) { null }
    }

    private fun bindShell() {
        val ctx = appContext ?: return
        if (shellReady || shellBinding) return
        try {
            shellBinding = true
            val args = Shizuku.UserServiceArgs(
                ComponentName(ctx.packageName, PeakShellService::class.java.name)
            ).daemon(false).tag("peakride-shell").version(1)
            Shizuku.bindUserService(args, shellConnection)
        } catch (t: Throwable) {
            shellBinder = null
            shellBinding = false
        }
    }

    private fun reset() {
        isAvailable = false
        isRoot = false
        shellBinder = null
        shellBinding = false
        capabilityMatrix.clear()
        capabilityMatrix["shizuku"] = CapabilityState.UNAVAILABLE
        capabilityMatrix["shizuku.shell"] = CapabilityState.UNAVAILABLE
        capabilityMatrix["telemetry.gfxinfo"] = CapabilityState.UNAVAILABLE
    }
}
