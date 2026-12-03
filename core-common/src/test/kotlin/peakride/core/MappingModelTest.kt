package peakride.core

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertEquals
import peakride.core.input.*

class MappingModelTest {
    @Test fun `normalized coordinates are bounded`() {
        assertEquals(0.5f, NormalizedPoint(0.5f, 0.5f).x)
        assertFailsWith<IllegalArgumentException> { NormalizedPoint(1.1f, 0.5f) }
    }

    @Test fun `profile rejects unsafe or malformed imports`() {
        assertFailsWith<IllegalArgumentException> {
            MappingProfile(1, "not a package", "Default", emptyList())
        }
        assertFailsWith<IllegalArgumentException> {
            MappingProfile(99, "com.example.game", "Default", emptyList())
        }
    }

    @Test fun `valid profile accepts normalized mapping`() {
        val element = MappingElement("move", MappingInputKind.KEYBOARD_KEY, "W",
            NormalizedRect(0.1f, 0.1f, 0.4f, 0.4f))
        val profile = MappingProfile(1, "com.example.game", "Default", listOf(element))
        assertEquals(1, profile.elements.size)
    }
}
