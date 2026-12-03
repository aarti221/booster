package peakride.android.shell

import android.os.Build
import java.util.concurrent.TimeUnit

/**
 * Runs only inside Shizuku's user service process, with shell or root identity.
 * It has no access to app-private data and executes no command that was not
 * explicitly supplied by the catalog in the app process.
 */
class PeakShellService : IPeakShell.Stub() {
    override fun diagnostic(operation: String, argument: String): String {
        return try {
            // Accept operation identifiers, never command text. Validate again in the privileged
            // process because Binder is a trust boundary.
            val command = when (operation) {
                "gfxinfo" -> {
                    require(PACKAGE_NAME.matches(argument)) { "Invalid package name" }
                    arrayOf("dumpsys", "gfxinfo", argument, "framestats")
                }
                "cpu.stat" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    arrayOf("cat", "/proc/stat")
                }
                "foreground" -> {
                    require(argument.isEmpty()) { "Unexpected argument" }
                    arrayOf("dumpsys", "activity", "activities")
                }
                "gamemode.performance" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "performance", argument) }
                "gamemode.standard" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "standard", argument) }
                "standby.active" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "active") }
                "standby.working" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "working_set") }
                "compile.speed-profile" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "package", "compile", "-m", "speed-profile", "-f", argument) }
                else -> return encode(-1, "", "Unsupported diagnostic")
            }
            val process = Runtime.getRuntime().exec(command)
            // Drain both pipes while the process runs. Waiting before reading can deadlock when
            // dumpsys emits more than the OS pipe buffer (common for gfxinfo framestats).
            val stdout = java.util.concurrent.FutureTask<String> { process.inputStream.bufferedReader().use { it.readText() } }
            val stderr = java.util.concurrent.FutureTask<String> { process.errorStream.bufferedReader().use { it.readText() } }
            Thread(stdout, "peakride-shell-stdout").apply { isDaemon = true; start() }
            Thread(stderr, "peakride-shell-stderr").apply { isDaemon = true; start() }
            val exited = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1)
                process.waitFor(EXEC_TIMEOUT_MS, TimeUnit.MILLISECONDS) else false
            if (!exited) {
                process.destroy()
                encode(-1, "", "Command timed out")
            } else {
                encode(process.exitValue(), stdout.get(1, TimeUnit.SECONDS), stderr.get(1, TimeUnit.SECONDS))
            }
        } catch (t: Throwable) {
            encode(-1, "", t.message ?: "Execution failed")
        }
    }

    private fun encode(exit: Int, out: String, err: String): String =
        "$exit$SEP$out$SEP$err"

    companion object {
        const val SEP = "\u0000"
        const val EXEC_TIMEOUT_MS = 5000L
        private val PACKAGE_NAME = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    }
}
