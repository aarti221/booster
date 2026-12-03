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

enum class MappingInputKind { KEYBOARD_KEY, MOUSE_BUTTON, CONTROLLER_BUTTON, ANALOG_STICK, TOUCH_ZONE, AIM_ZONE }

data class MappingElement(
    val id: String,
    val kind: MappingInputKind,
    val binding: String,
    val bounds: NormalizedRect,
    val sensitivity: Float = 1f,
    val deadZone: Float = 0f,
    val enabled: Boolean = true,
    val rotationDeg: Float = 0f,
    val opacity: Float = 0.85f,
    val bindingMode: BindingMode = BindingMode.HOLD,
    val modifiers: Set<String> = emptySet()
) {
    init {
        require(id.isNotBlank())
        require(binding.isNotBlank())
        require(sensitivity.isFinite() && sensitivity in 0f..10f)
        require(deadZone.isFinite() && deadZone in 0f..0.95f)
        require(rotationDeg.isFinite() && rotationDeg in -360f..360f)
        require(opacity.isFinite() && opacity in 0.05f..1f)
    }
}

data class DisplayViewport(
    val widthPx: Int,
    val heightPx: Int,
    val insetLeftPx: Int = 0,
    val insetTopPx: Int = 0,
    val insetRightPx: Int = 0,
    val insetBottomPx: Int = 0
) {
    init {
        require(widthPx > 0 && heightPx > 0)
        require(insetLeftPx >= 0 && insetTopPx >= 0 && insetRightPx >= 0 && insetBottomPx >= 0)
        require(insetLeftPx + insetRightPx < widthPx)
        require(insetTopPx + insetBottomPx < heightPx)
    }
    val usableWidthPx: Int get() = widthPx - insetLeftPx - insetRightPx
    val usableHeightPx: Int get() = heightPx - insetTopPx - insetBottomPx
}

object CoordinateMapper {
    fun toScreenPoint(point: NormalizedPoint, viewport: DisplayViewport): Pair<Float, Float> {
        val x = viewport.insetLeftPx + point.x * viewport.usableWidthPx
        val y = viewport.insetTopPx + point.y * viewport.usableHeightPx
        return x to y
    }
    fun toNormalizedPoint(xPx: Float, yPx: Float, viewport: DisplayViewport): NormalizedPoint {
        val nx = ((xPx - viewport.insetLeftPx) / viewport.usableWidthPx).coerceIn(0f, 1f)
        val ny = ((yPx - viewport.insetTopPx) / viewport.usableHeightPx).coerceIn(0f, 1f)
        return NormalizedPoint(nx, ny)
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
