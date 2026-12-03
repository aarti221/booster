package peakride.android.shell

import android.os.Build
import android.os.Process
import java.io.File
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/**
 * Runs only inside Shizuku's user service process, with shell or root identity.
 * It has no access to app-private data. [diagnostic] accepts operation identifiers only;
 * [execute] is the developer-terminal entry point and is only called from the armed terminal UI.
 */
@android.annotation.SuppressLint("NewApi") // Shizuku requires API 24+, waitFor(timeout) needs 26; service runs on the host OS
class PeakShellService : IPeakShell.Stub() {

    private class Raw(val exit: Int, val out: String, val err: String)

    override fun diagnostic(operation: String, argument: String): String {
        return try {
            // Accept operation identifiers, never command text. Validate again in the privileged
            // process because Binder is a trust boundary.
            when (operation) {
                "gpu.busy" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    return readGpuBusy()
                }
                "sf.latency" -> {
                    require(PACKAGE_NAME.matches(argument)) { "Invalid package name" }
                    return surfaceFlingerLatency(argument)
                }
            }
            val command = when (operation) {
                "gfxinfo" -> {
                    require(PACKAGE_NAME.matches(argument)) { "Invalid package name" }
                    arrayOf("dumpsys", "gfxinfo", argument, "framestats")
                }
                "cpu.stat" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    arrayOf("cat", "/proc/stat")
                }
                "gamemode.performance" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "performance", argument) }
                "gamemode.standard" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "standard", argument) }
                "standby.active" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "active") }
                "standby.working" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "working_set") }
                "compile.speed-profile" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "package", "compile", "-m", "speed-profile", "-f", argument) }
                else -> return encode(-1, "", "Unsupported diagnostic")
            }
            encode(run(command, EXEC_TIMEOUT_MS))
        } catch (t: Throwable) {
            encode(-1, "", t.message ?: "Execution failed")
        }
    }

    override fun execute(command: String): String {
        return try {
            encode(run(arrayOf("sh", "-c", command), TERMINAL_TIMEOUT_MS))
        } catch (t: Throwable) {
            encode(-1, "", t.message ?: "Execution failed")
        }
    }

    override fun info(): String =
        "uid=${Process.myUid()} sdk=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE} device=${Build.MANUFACTURER} ${Build.MODEL}"

    /** GPU busy percentage from the Adreno kgsl counters. Shell can read these; normal apps cannot. */
    private fun readGpuBusy(): String {
        val pct = runCatching { File("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage").readText() }.getOrNull()
            ?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }
        if (pct != null) return encode(0, "gpu.percent=$pct", "")

        val pair = runCatching { File("/sys/class/kgsl/kgsl-3d0/gpubusy").readText() }.getOrNull()
            ?.trim()?.split(Regex("\\s+"))?.mapNotNull { it.toLongOrNull() }
        if (pair != null && pair.size >= 2 && pair[1] > 0L) {
            return encode(0, "gpu.percent=${(pair[0] * 100L / pair[1]).coerceIn(0L, 100L)}", "")
        }
        return encode(1, "", "No readable GPU busy counter (kgsl). Blocked by SELinux or not an Adreno GPU.")
    }

    /**
     * Frame timestamps for a game. Games render to a SurfaceView/own surface, so gfxinfo has no
     * data for them; SurfaceFlinger does. Finds the package's layer, then reads its latency table.
     */
    private fun surfaceFlingerLatency(pkg: String): String {
        val list = run(arrayOf("dumpsys", "SurfaceFlinger", "--list"), EXEC_TIMEOUT_MS)
        if (list.exit != 0) return encode(list)
        val layers = list.out.lineSequence().map { it.trim() }.filter { it.contains(pkg) }.toList()
        val layer = layers.firstOrNull { it.startsWith("SurfaceView") && !it.contains("Background") }
            ?: layers.firstOrNull { !it.contains("Background") && !it.startsWith("Bounds") }
            ?: return encode(1, "", "No SurfaceFlinger layer found for $pkg (is the game in the foreground?)")
        val lat = run(arrayOf("dumpsys", "SurfaceFlinger", "--latency", layer), EXEC_TIMEOUT_MS)
        return encode(lat.exit, "LAYER=$layer\n${lat.out}", lat.err)
    }

    private fun run(command: Array<String>, timeoutMs: Long): Raw {
        val process = Runtime.getRuntime().exec(command)
        // Drain both pipes while the process runs. Waiting before reading can deadlock when
        // the command emits more than the OS pipe buffer (common for dumpsys).
        val stdout = FutureTask<String> { process.inputStream.bufferedReader().use { it.readText() } }
        val stderr = FutureTask<String> { process.errorStream.bufferedReader().use { it.readText() } }
        Thread(stdout, "peakride-shell-stdout").apply { isDaemon = true; start() }
        Thread(stderr, "peakride-shell-stderr").apply { isDaemon = true; start() }
        val exited = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        if (!exited) {
            process.destroy()
            return Raw(-1, "", "Command timed out after ${timeoutMs / 1000}s")
        }
        return Raw(
            process.exitValue(),
            stdout.get(1, TimeUnit.SECONDS).take(MAX_OUTPUT),
            stderr.get(1, TimeUnit.SECONDS).take(MAX_OUTPUT)
        )
    }

    private fun encode(raw: Raw): String = encode(raw.exit, raw.out, raw.err)

    private fun encode(exit: Int, out: String, err: String): String =
        "$exit$SEP$out$SEP$err"

    companion object {
        const val SEP = "\u0000"
        const val EXEC_TIMEOUT_MS = 5000L
        const val TERMINAL_TIMEOUT_MS = 20000L
        const val MAX_OUTPUT = 64 * 1024
        private val PACKAGE_NAME = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    }
}
