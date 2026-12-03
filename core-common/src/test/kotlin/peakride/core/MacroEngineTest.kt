package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import peakride.core.input.Macro
import peakride.core.input.MacroEngine
import peakride.core.input.MacroStep

class MacroEngineTest {

    @Test
    fun recordingProducesPlayableMacro() {
        val engine = MacroEngine()
        val macro = engine.startRecording(name = "Test Macro", gamePackage = "com.example.game")
        engine.record(macro, kind = "controller", detail = "btn_a")
        engine.record(macro, kind = "key", detail = "space")
        val saved = engine.stopRecording()!!
        assertTrue(engine.canPlay(saved))
    }

    @Test
    fun emptyMacroCannotPlay() {
        val macro = Macro(id = "m1", name = "Empty")
        assertFalse(MacroEngine().canPlay(macro))
    }

    @Test
    fun playExecutesThroughProvidedHook() {
        val engine = MacroEngine()
        val macro = Macro(id = "m2", name = "M2", steps = mutableListOf(MacroStep(kind = "key", detail = "space")))
        var calls = 0
        val ok = engine.play(macro, execute = { calls++; true }, times = 3)
        assertTrue(ok)
        assertEquals(3, calls)
    }
}
