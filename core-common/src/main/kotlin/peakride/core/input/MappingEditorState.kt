package peakride.core.input

import java.util.ArrayDeque

/** Immutable editor state; callers persist only after explicit save. */
data class MappingEditorState(val elements: List<MappingElement>, val selectedId: String? = null) {
    fun add(element: MappingElement) = copy(elements = elements + element, selectedId = element.id)
    fun remove(id: String) = copy(elements = elements.filterNot { it.id == id }, selectedId = selectedId?.takeUnless { it == id })
    fun update(element: MappingElement) = copy(elements = elements.map { if (it.id == element.id) element else it })
    fun duplicate(id: String, newId: String): MappingEditorState {
        require(newId.isNotBlank() && elements.none { it.id == newId })
        val original = elements.firstOrNull { it.id == id } ?: return this
        return add(original.copy(id = newId))
    }
}

class MappingEditorHistory(initial: MappingEditorState) {
    private val undo = ArrayDeque<MappingEditorState>()
    private val redo = ArrayDeque<MappingEditorState>()
    var current: MappingEditorState = initial; private set
    fun edit(transform: (MappingEditorState) -> MappingEditorState) {
        val next = transform(current); if (next == current) return
        undo.addLast(current); if (undo.size > 100) undo.removeFirst(); current = next; redo.clear()
    }
    fun undo(): MappingEditorState { if (undo.isNotEmpty()) { redo.addLast(current); current = undo.removeLast() }; return current }
    fun redo(): MappingEditorState { if (redo.isNotEmpty()) { undo.addLast(current); current = redo.removeLast() }; return current }
    fun canUndo() = undo.isNotEmpty()
    fun canRedo() = redo.isNotEmpty()
}
