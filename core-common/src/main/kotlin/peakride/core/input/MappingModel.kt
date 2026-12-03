package peakride.core.input

/** Normalized coordinates are independent of device resolution and display density. */
data class NormalizedPoint(val x: Float, val y: Float) {
    init {
        require(x.isFinite() && y.isFinite())
        require(x in 0f..1f && y in 0f..1f)
    }
}

data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    init {
        require(listOf(left, top, right, bottom).all { it.isFinite() })
        require(left in 0f..1f && top in 0f..1f)
        require(right in 0f..1f && bottom in 0f..1f)
        require(right > left && bottom > top)
    }
}

enum class MappingInputKind { KEYBOARD_KEY, MOUSE_BUTTON, CONTROLLER_BUTTON, ANALOG_STICK, TOUCH_ZONE }

data class MappingElement(
    val id: String,
    val kind: MappingInputKind,
    val binding: String,
    val bounds: NormalizedRect,
    val sensitivity: Float = 1f,
    val deadZone: Float = 0f,
    val enabled: Boolean = true
) {
    init {
        require(id.isNotBlank())
        require(binding.isNotBlank())
        require(sensitivity.isFinite() && sensitivity in 0f..10f)
        require(deadZone.isFinite() && deadZone in 0f..0.95f)
    }
}

/** Validates untrusted imported profiles before they reach runtime code. */
data class MappingProfile(
    val schemaVersion: Int,
    val gamePackage: String,
    val name: String,
    val elements: List<MappingElement>
) {
    init {
        require(schemaVersion == CURRENT_SCHEMA_VERSION) { "Unsupported mapping schema version" }
        require(gamePackage.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) {
            "Invalid game package"
        }
        require(name.isNotBlank() && name.length <= 80)
        require(elements.size <= MAX_ELEMENTS)
        require(elements.map { it.id }.distinct().size == elements.size) { "Duplicate mapping element IDs" }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_ELEMENTS = 128
    }
}

data class InputDeviceDescriptor(
    val id: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val isKeyboard: Boolean,
    val isMouse: Boolean,
    val isGamepad: Boolean,
    val sources: Int
) {
    init {
        require(id >= 0)
        require(name.isNotBlank())
    }
}
