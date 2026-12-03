package peakride.core.implementation

import kotlin.test.Test
import kotlin.test.assertEquals
import peakride.core.input.*

class MappingEditorTest {
    @Test fun undoRedoRestoresEditorSnapshots() {
        val rect = NormalizedRect(.1f, .1f, .3f, .3f)
        val e = MappingElement("one", MappingInputKind.KEYBOARD_KEY, "W", rect)
        val history = MappingEditorHistory(MappingEditorState(emptyList()))
        history.edit { it.add(e) }
        assertEquals(1, history.current.elements.size)
        history.undo(); assertEquals(0, history.current.elements.size)
        history.redo(); assertEquals(1, history.current.elements.size)
    }
}
