package peakride.android.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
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
    /** Bump whenever IPeakShell or PeakShellService changes so Shizuku restarts the old service. */
    private const val SERVICE_VERSION = 7
    private const val BIND_TIMEOUT_MS = 8000L

    private var appContext: Context? = null
    private var shellBinder: IBinder? = null
    @Volatile private var shellBinding: Boolean = false
    @Volatile private var bindStartedAt: Long = 0L
    private var listenersAdded = false

    /** Bumped whenever the shell service connects or disconnects, so the UI can re-scan capabilities. */
    val shellState = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** Where the last GPU reading came from ("estimate:..." when it is not a real load counter). */
    @Volatile var gpuSource: String? = null

    /** Last reason the Shizuku handshake or shell service failed. Shown in the terminal screen. */
    @Volatile
    var lastError: String? = null
        private set

    private val shellConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            shellBinding = false
            shellBinder = service?.takeIf { it.isBinderAlive }
            if (shellBinder != null) lastError = null
            synchronized(capabilityMatrix) {
                capabilityMatrix["shizuku.shell"] = if (shellReady) CapabilityState.SUPPORTED else CapabilityState.UNAVAILABLE
                capabilityMatrix["telemetry.gfxinfo"] = if (shellReady) CapabilityState.LIMITED else CapabilityState.UNAVAILABLE
            }
            shellState.value = shellState.value + 1
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellBinder = null
            shellBinding = false
            synchronized(capabilityMatrix) {
                capabilityMatrix["shizuku.shell"] = CapabilityState.UNAVAILABLE
                capabilityMatrix["telemetry.gfxinfo"] = CapabilityState.UNAVAILABLE
            }
            shellState.value = shellState.value + 1
        }

        override fun onBindingDied(name: ComponentName?) {
            lastError = "Shell service binding died."
            shellBinder = null
            shellBinding = false
            synchronized(capabilityMatrix) {
                capabilityMatrix["shizuku.shell"] = CapabilityState.UNAVAILABLE
                capabilityMatrix["telemetry.gfxinfo"] = CapabilityState.UNAVAILABLE
            }
        }

        override fun onNullBinding(name: ComponentName?) {
            lastError = "Shell service returned a null binder."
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
        if (listenersAdded) return
        try {
            // Without these, a Shizuku that starts after PeakRide (or a permission granted in the
            // Shizuku app) is never noticed until something else happens to call verifyService().
            Shizuku.addBinderReceivedListenerSticky { verifyService() }
            Shizuku.addBinderDeadListener { reset() }
            Shizuku.addRequestPermissionResultListener { _, _ -> verifyService() }
            listenersAdded = true
        } catch (t: Throwable) {
            lastError = "Shizuku listeners: ${t.message}"
        }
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
            lastError = when {
                !binderAlive -> "Shizuku binder not available. Is the Shizuku service running?"
                !granted -> "Shizuku permission not granted to Nexos."
                else -> lastError
            }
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
            lastError = "verifyService: ${t.message ?: t.javaClass.simpleName}"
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

    /** Block (call off the main thread) until the shell service connects or the timeout passes. */
    fun awaitShell(timeoutMs: Long): Boolean {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (!shellReady && SystemClock.elapsedRealtime() < end) {
            try { Thread.sleep(100) } catch (_: InterruptedException) { break }
        }
        return shellReady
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


    /** GPU busy percentage through the shell service (tries several vendor sources); stdout is "gpu.percent=N" plus "gpu.source=<path>". */
    fun readGpuBusy(): ShellResult? = callDiagnostic("gpu.busy", "")

    /** SurfaceFlinger frame timestamps for a game layer; used when gfxinfo has no data. */
    fun readSurfaceLatency(packageName: String): ShellResult? {
        if (!Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+").matches(packageName)) return null
        return callDiagnostic("sf.latency", packageName)
    }

    /** Frequencies, temperatures and disk counters as "key=value" lines. */
    fun readSensors(): ShellResult? = callDiagnostic("sensors", "")

    /**
     * Apply the performance profile, then ask the system what it actually holds now. A command
     * that exits 0 is not proof the setting stuck, so every line says verified or not.
     */
    fun applyAndVerifyBoost(pkg: String): String {
        if (!shellReady) return "Shell service not connected"
        val parts = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            val set = applyPerformanceOperation("gamemode.performance", pkg)
            val back = callDiagnostic("gamemode.get", pkg)?.output?.trim().orEmpty()
            parts += when {
                set?.ok != true -> {
                    val why = set?.output?.trim().orEmpty()
                    if (why.contains("not supported", ignoreCase = true))
                        "Game Mode: this game doesn't offer Performance mode (Android only allows it for games that opt in)"
                    else if (why.isBlank()) "Game Mode: unavailable on this device"
                    else "Game Mode: not applied (${why.take(60)})"
                }
                back.contains("performance", ignoreCase = true) || Regex("\\b2\\b").containsMatchIn(back) ->
                    "Game Mode: PERFORMANCE (verified)"
                back.isBlank() -> "Game Mode: accepted (could not read back)"
                else -> "Game Mode: accepted, but system reports \"${back.take(40)}\""
            }
        }
        val set = applyPerformanceOperation("standby.active", pkg)
        val bucket = callDiagnostic("standby.get", pkg)?.stdout?.trim()?.toIntOrNull()
        parts += when {
            set?.ok != true -> "Standby: rejected"
            bucket == 10 -> "Standby: ACTIVE (verified)"
            bucket != null -> "Standby: accepted, system reports bucket $bucket"
            else -> "Standby: accepted (could not read back)"
        }
        parts += trimLine(callDiagnostic("bg.trim", ""))
        parts += refreshLockLine()
        return parts.joinToString("\n")
    }

    private fun parseKv(text: String): Map<String, String> =
        text.lines().mapNotNull { line ->
            val i = line.indexOf('=')
            if (i > 0) line.substring(0, i).trim() to line.substring(i + 1).trim() else null
        }.toMap()

    /** Reports how much RAM clearing background processes really freed, measured, not assumed. */
    private fun trimLine(r: ShellResult?): String {
        if (r == null || r.exitCode != 0) return "Background: could not clear (${r?.stderr?.trim()?.take(40).orEmpty()})"
        val kv = parseKv(r.stdout)
        val before = kv["bg.before_kb"]?.toLongOrNull() ?: -1L
        val after = kv["bg.after_kb"]?.toLongOrNull() ?: -1L
        if (before < 0 || after < 0) return "Background: cleared (free RAM could not be measured)"
        val freedMb = (after - before) / 1024
        return if (freedMb >= 20) "Background: cleared, +$freedMb MB free (${after / 1024} MB available)"
        else "Background: already clean (${after / 1024} MB available)"
    }

    private fun refreshLockLine(): String {
        val ctx = appContext ?: return "Refresh: unavailable"
        val display = (ctx.getSystemService(Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager)
            .getDisplay(android.view.Display.DEFAULT_DISPLAY) ?: return "Refresh: unavailable"
        val maxHz = if (Build.VERSION.SDK_INT >= 30) display.supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        else display.refreshRate
        val hz = Math.round(maxHz)
        val r = callDiagnostic("refresh.lock", hz.toString())
        val kv = parseKv(r?.stdout.orEmpty())
        val verified = r?.exitCode == 0 && kv["refresh.min"]?.toFloatOrNull()?.let { Math.round(it) == hz } == true
        return if (verified) "Refresh: floor set to $hz Hz (setting verified; Android picks the rate per app)"
        else "Refresh: this phone did not accept the setting"
    }

    /** Undo what applyAndVerifyBoost changed. Cleared background apps simply start again when needed. */
    fun restoreBoost(pkg: String): String {
        if (!shellReady) return "Shell service not connected"
        val standby = applyPerformanceOperation("standby.working", pkg)?.ok == true
        val refresh = callDiagnostic("refresh.reset", "")?.exitCode == 0
        return "Standby: ${if (standby) "restored" else "not restored"}\nRefresh: ${if (refresh) "back to automatic" else "not reset"}"
    }

    /** Average fps from SurfaceFlinger TimeStats (works where `--latency` was removed). */
    fun readSurfaceFps(packageName: String): ShellResult? {
        if (!Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+").matches(packageName)) return null
        return callDiagnostic("sf.fps", packageName)
    }

    /** Developer terminal. Free-form `sh -c` in the Shizuku service. Null when the service is down. */
    fun runTerminal(command: String): ShellResult? {
        val binder = shellBinder
        if (!isAvailable || binder == null || !binder.isBinderAlive) return null
        return try {
            decode(IPeakShell.Stub.asInterface(binder).execute(command))
        } catch (t: Throwable) {
            lastError = "terminal: ${t.message ?: t.javaClass.simpleName}"
            null
        }
    }

    /** "uid=2000 sdk=36 ..." from the live service, or null if it is not connected. */
    fun serviceInfo(): String? {
        val binder = shellBinder ?: return null
        if (!binder.isBinderAlive) return null
        return try { IPeakShell.Stub.asInterface(binder).info() } catch (_: Throwable) { null }
    }

    /** One-line state for UI: why the shell is or is not ready. */
    fun statusLine(): String = when {
        shellReady -> "SHELL READY"
        isAvailable && shellBinding -> "CONNECTING TO SHELL SERVICE"
        isAvailable -> "PERMISSION OK, SERVICE NOT CONNECTED"
        else -> "SHIZUKU NOT CONNECTED"
    }

    /** Drop the current service and bind a fresh one (use when status stays on CONNECTING). */
    @Synchronized
    fun restartShell() {
        try { userServiceArgs()?.let { Shizuku.unbindUserService(it, shellConnection, true) } } catch (_: Throwable) {}
        shellBinder = null
        shellBinding = false
        lastError = null
        verifyService()
    }

    private fun callDiagnostic(operation: String, argument: String): ShellResult? {
        val binder = shellBinder
        if (!isAvailable || binder == null || !binder.isBinderAlive) return null
        return try {
            decode(IPeakShell.Stub.asInterface(binder).diagnostic(operation, argument))
        } catch (_: Throwable) { null }
    }

    private fun decode(raw: String): ShellResult {
        val parts = raw.split(PeakShellService.SEP, limit = 3)
        return ShellResult(parts[0].toIntOrNull() ?: -1, parts.getOrNull(1) ?: "", parts.getOrNull(2) ?: "")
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

    private fun userServiceArgs(): Shizuku.UserServiceArgs? {
        val ctx = appContext ?: return null
        return Shizuku.UserServiceArgs(ComponentName(ctx.packageName, PeakShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .tag("peakride-shell")
            .version(SERVICE_VERSION)
    }

    private fun bindShell() {
        if (shellReady) return
        // A bind that never calls back (service process crashed on start) used to leave
        // shellBinding stuck at true forever, so it was never retried. Time it out.
        if (shellBinding && SystemClock.elapsedRealtime() - bindStartedAt < BIND_TIMEOUT_MS) return
        val args = userServiceArgs() ?: return
        try {
            if (shellBinding) {
                lastError = "Shell service did not answer in ${BIND_TIMEOUT_MS / 1000}s; retrying."
                try { Shizuku.unbindUserService(args, shellConnection, true) } catch (_: Throwable) {}
            }
            shellBinding = true
            bindStartedAt = SystemClock.elapsedRealtime()
            Shizuku.bindUserService(args, shellConnection)
        } catch (t: Throwable) {
            lastError = "bindUserService: ${t.message ?: t.javaClass.simpleName}"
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
