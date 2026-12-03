package peakride.android.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import rikka.shizuku.Shizuku
import peakride.android.shell.IPeakShell
import peakride.android.shell.PeakShellService
import peakride.core.entitlement.CapabilityState
import java.util.concurrent.CopyOnWriteArraySet

/** Result of a real shell process executed with Shizuku (shell/root) identity. */
data class ShellResult(val exitCode: Int, val stdout: String, val stderr: String) {
    val ok: Boolean get() = exitCode == 0
    val output: String get() = if (stdout.isNotBlank()) stdout else stderr
}

/**
 * Optional Shizuku backend. Permission and user-service readiness are deliberately
 * represented separately: permission alone never means an elevated command can run.
 */
object ShizukuManager {
    const val REQUEST_CODE = 1001

    private var appContext: Context? = null
    @Volatile private var shellBinder: IBinder? = null
    @Volatile private var bindRequested = false
    private val stateListeners = CopyOnWriteArraySet<() -> Unit>()

    private val shellConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            shellBinder = service?.takeIf { it.isBinderAlive }
            bindRequested = false
            notifyStateChanged()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellBinder = null
            bindRequested = false
            notifyStateChanged()
        }

        override fun onBindingDied(name: ComponentName?) {
            shellBinder = null
            bindRequested = false
            notifyStateChanged()
        }

        override fun onNullBinding(name: ComponentName?) {
            shellBinder = null
            bindRequested = false
            notifyStateChanged()
        }
    }

    /** Permission + Shizuku binder are valid. This does NOT imply the shell is connected. */
    @Volatile var isAvailable: Boolean = false
        private set

    /** UID 0 means Shizuku runs as root; UID 2000 means shell/adb. */
    @Volatile var isRoot: Boolean = false
        private set

    /** Capability matrix only describes operations after a live shell connection. */
    val capabilityMatrix = mutableMapOf<String, CapabilityState>()

    fun addStateListener(listener: () -> Unit) { stateListeners.add(listener) }
    fun removeStateListener(listener: () -> Unit) { stateListeners.remove(listener) }

    private fun notifyStateChanged() {
        stateListeners.forEach { listener -> runCatching { listener() } }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * Re-checks permission/binder and ensures a user-service bind is in flight.
     * Returns permission availability only; callers must check shellReady for commands.
     */
    @Synchronized
    fun verifyService(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || appContext == null) {
            reset()
            return false
        }
        return try {
            val binderAlive = runCatching { Shizuku.getBinder()?.isBinderAlive == true }.getOrDefault(false)
            val granted = binderAlive && runCatching {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            val wasAvailable = isAvailable
            isAvailable = granted
            isRoot = granted && runCatching { Shizuku.getUid() == 0 }.getOrDefault(false)

            if (granted) {
                capabilityMatrix["shizuku.permission"] = CapabilityState.SUPPORTED
                bindShell()
                capabilityMatrix["shizuku.shell"] = if (shellReady) CapabilityState.SUPPORTED else CapabilityState.LIMITED
                capabilityMatrix["telemetry.gfxinfo"] = if (shellReady) CapabilityState.LIMITED else CapabilityState.UNAVAILABLE
                capabilityMatrix["gamemode"] = if (shellReady) CapabilityState.LIMITED else CapabilityState.UNAVAILABLE
                capabilityMatrix["appstandby"] = if (shellReady) CapabilityState.LIMITED else CapabilityState.UNAVAILABLE
            } else {
                shellBinder = null
                bindRequested = false
                capabilityMatrix.clear()
                capabilityMatrix["shizuku.permission"] = CapabilityState.UNAVAILABLE
                capabilityMatrix["shizuku.shell"] = CapabilityState.UNAVAILABLE
            }
            if (wasAvailable != isAvailable) notifyStateChanged()
            isAvailable
        } catch (_: Throwable) {
            reset()
            false
        }
    }

    fun requestPermission() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isShizukuBinderAlive()) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (_: Throwable) { /* Shizuku not installed or not running. */ }
    }

    private fun isShizukuBinderAlive(): Boolean =
        runCatching { Shizuku.getBinder()?.isBinderAlive == true }.getOrDefault(false)

    /** True only when the actual PeakRide user service binder is connected and alive. */
    val shellReady: Boolean
        get() = shellBinder?.isBinderAlive == true

    fun readFrameStats(packageName: String): ShellResult? {
        if (!isValidPackage(packageName) || !isAvailable || !shellReady) return null
        return execute("gfxinfo", packageName)
    }

    /** Typed, allowlisted operations only. No arbitrary shell command input is exposed. */
    fun applyPerformanceOperation(operation: String, packageName: String): ShellResult? {
        if (!isAvailable || !shellReady || !isValidPackage(packageName)) return null
        if (operation !in ALLOWED_OPERATIONS) return null
        return execute(operation, packageName)
    }

    private fun execute(operation: String, argument: String): ShellResult? {
        val binder = shellBinder?.takeIf { it.isBinderAlive } ?: return null
        return try {
            val raw = IPeakShell.Stub.asInterface(binder).diagnostic(operation, argument)
            val parts = raw.split(PeakShellService.SEP, limit = 3)
            ShellResult(parts.getOrNull(0)?.toIntOrNull() ?: -1, parts.getOrNull(1) ?: "", parts.getOrNull(2) ?: "")
        } catch (_: Throwable) {
            shellBinder = null
            bindRequested = false
            notifyStateChanged()
            null
        }
    }

    @Synchronized
    private fun bindShell() {
        val ctx = appContext ?: return
        if (!isAvailable || shellReady || bindRequested) return
        try {
            val args = Shizuku.UserServiceArgs(
                ComponentName(ctx.packageName, PeakShellService::class.java.name)
            ).daemon(false).tag("peakride-shell").version(2)
            bindRequested = true
            Shizuku.bindUserService(args, shellConnection)
        } catch (_: Throwable) {
            bindRequested = false
            shellBinder = null
            notifyStateChanged()
        }
    }

    @Synchronized
    private fun reset() {
        isAvailable = false
        isRoot = false
        shellBinder = null
        bindRequested = false
        capabilityMatrix.clear()
        capabilityMatrix["shizuku.permission"] = CapabilityState.UNAVAILABLE
        capabilityMatrix["shizuku.shell"] = CapabilityState.UNAVAILABLE
        notifyStateChanged()
    }

    private fun isValidPackage(value: String): Boolean = PACKAGE_NAME.matches(value)

    private val PACKAGE_NAME = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    private val ALLOWED_OPERATIONS = setOf(
        "gamemode.performance", "gamemode.standard", "standby.active",
        "standby.working", "compile.speed-profile"
    )
}
