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
                "gamemode.performance" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "performance", argument) }
                "gamemode.standard" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "standard", argument) }
                "standby.active" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "active") }
                "standby.working" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "working_set") }
                "compile.speed-profile" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "package", "compile", "-m", "speed-profile", "-f", argument) }
                else -> return encode(-1, "", "Unsupported diagnostic")
            }
            val process = Runtime.getRuntime().exec(command)
            val exited: Boolean
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                exited = process.waitFor(EXEC_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            } else {
                // Pre-O_MR1 there is no timed wait; fail closed as a timeout.
                exited = false
            }
            if (!exited) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    process.destroyForcibly()
                }
                encode(-1, "", "Command timed out")
            } else {
                val out = process.inputStream.bufferedReader().use { it.readText() }
                val err = process.errorStream.bufferedReader().use { it.readText() }
                encode(process.exitValue(), out, err)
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
