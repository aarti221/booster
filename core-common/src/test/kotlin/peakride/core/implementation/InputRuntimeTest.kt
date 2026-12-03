package peakride.core.implementation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import peakride.core.input.*

class InputRuntimeTest {
    @Test fun holdBindingReleasesOnKeyUpAndEmergencyRelease() {
        val runtime = MappingRuntime(listOf(InputBinding("W", "UP", BindingMode.HOLD)))
        assertEquals(listOf(InputAction("UP", true)), runtime.keyDown("W"))
        assertEquals(listOf(InputAction("UP", false)), runtime.keyUp("W"))
        runtime.keyDown("W")
        assertEquals(listOf(InputAction("UP", false)), runtime.releaseAll())
    }
    @Test fun modifierCombosAndConflictsAreDetected() {
        val binding = InputBinding("K", "MAP", BindingMode.HOLD, setOf("CTRL"))
        val runtime = MappingRuntime(listOf(binding))
        assertTrue(runtime.keyDown("K").isEmpty())
        assertEquals(listOf(InputAction("MAP", true)), runtime.keyDown("K", setOf("CTRL")))
        assertEquals(listOf(InputAction("MAP", false)), runtime.keyUp("K"))
        assertEquals(1, MappingConflictDetector.detect(listOf(binding, binding)).size)
    }
    @Test fun toggleBindingTogglesAndDeadZoneNormalizes() {
        val runtime = MappingRuntime(listOf(InputBinding("A", "FIRE", BindingMode.TOGGLE)))
        assertEquals(true, runtime.keyDown("A").single().pressed)
        assertEquals(false, runtime.keyDown("A").single().pressed)
        assertEquals(0f, AnalogMath.applyDeadZone(.1f, .2f))
        assertTrue(AnalogMath.applyDeadZone(1f, .2f) > .99f)
    }
}
