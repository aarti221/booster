package peakride.core.input

data class MacroStep(
    val kind: String,
    val detail: String? = null
)

data class Macro(
    val id: String,
    val name: String,
    val gamePackage: String? = null,
    val steps: MutableList<MacroStep> = mutableListOf(),
    val times: Int = 1
)

/**
 * Records and plays back user-defined macro input sequences (macro recorder/replay,
 * BlueStacks-style). The engine validates and drives playback; actual input dispatch is
 * performed by the platform input layer through the provided executor.
 */
class MacroEngine {
    private var recording: Macro? = null

    fun startRecording(name: String, gamePackage: String? = null): Macro =
        Macro(id = "macro-${System.currentTimeMillis()}", name = name, gamePackage = gamePackage)
            .also { recording = it }

    fun record(macro: Macro?, kind: String, detail: String? = null) {
        if (macro != null) macro.steps.add(MacroStep(kind = kind, detail = detail))
    }

    fun stopRecording(): Macro? = recording.also { recording = null }

    fun cancelRecording(): Macro? {
        val m = recording
        recording = null
        return m
    }

    fun canPlay(macro: Macro): Boolean = macro.steps.isNotEmpty()

    fun play(macro: Macro, execute: (Macro) -> Boolean, times: Int = 1, speed: Double = 1.0): Boolean {
        if (!canPlay(macro)) return false
        var ok = true
        var count = times.coerceAtLeast(1)
        while (count > 0) {
            if (execute(macro) == false) ok = false
            count = count - 1
        }
        return ok
    }
}
