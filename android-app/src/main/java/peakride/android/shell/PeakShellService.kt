package peakride.android.shell

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Runs only inside Shizuku's user-service process, with shell or root identity.
 * Accepts operation identifiers only; arbitrary shell text is never accepted.
 */
class PeakShellService : IPeakShell.Stub() {
    override fun diagnostic(operation: String, argument: String): String {
        return try {
            val command = when (operation) {
                "identity" -> arrayOf("id")
                "gfxinfo" -> {
                    require(PACKAGE_NAME.matches(argument)) { "Invalid package name" }
                    arrayOf("dumpsys", "gfxinfo", argument, "framestats")
                }
                "gamemode.performance" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "performance", argument) }
                "gamemode.standard" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "game", "mode", "standard", argument) }
                "standby.active" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "active") }
                "standby.working" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("am", "set-standby-bucket", argument, "working_set") }
                "compile.speed-profile" -> { require(PACKAGE_NAME.matches(argument)); arrayOf("cmd", "package", "compile", "-m", "speed-profile", "-f", argument) }
                else -> return encode(-1, "", "Unsupported operation")
            }

            // Drain output concurrently with process wait. Waiting first can deadlock when
            // dumpsys gfxinfo fills the pipe buffer. The worker is bounded by a timeout.
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = IO.submit<String> { process.inputStream.bufferedReader().use { it.readText() } }
            val waiter = IO.submit<Int> { process.waitFor() }
            val exitCode = try {
                waiter.get(EXEC_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            } catch (_: java.util.concurrent.TimeoutException) {
                process.destroy()
                runCatching { waiter.get(500, TimeUnit.MILLISECONDS) }
                return encode(-1, "", "Command timed out after ${EXEC_TIMEOUT_MS}ms")
            }
            val text = runCatching { output.get(750, TimeUnit.MILLISECONDS) }
                .getOrElse { "Output collection failed: ${it.message ?: "unknown error"}" }
            encode(exitCode, text, "")
        } catch (t: Throwable) {
            encode(-1, "", t.message ?: "Execution failed")
        }
    }

    private fun encode(exit: Int, out: String, err: String): String = "$exit$SEP$out$SEP$err"

    companion object {
        const val SEP = "\u0000"
        const val EXEC_TIMEOUT_MS = 5000L
        private val PACKAGE_NAME = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
        private val IO = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "PeakRideShellIO").apply { isDaemon = true }
        }
    }
}
