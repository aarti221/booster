package peakride.core.input

/** Input injection is deliberately abstract: detection never implies injection capability. */
enum class InputBackendState { READY, LIMITED, PERMISSION_REQUIRED, UNSUPPORTED, DISCONNECTED, ERROR }

data class BackendCapability(val state: InputBackendState, val detail: String, val supportsTouch: Boolean = false)

data class InputAction(val control: String, val pressed: Boolean, val valueX: Float = 0f, val valueY: Float = 0f) {
    init { require(control.isNotBlank()); require(valueX.isFinite() && valueY.isFinite()) }
}

interface InputBackend {
    val id: String
    fun initialize(): BackendCapability
    fun capability(): BackendCapability
    fun submit(action: InputAction): Result<Unit>
    fun releaseAll(): Result<Unit>
    fun onDisconnected()
    fun shutdown()
}

/** Fail-closed backend selector. It never silently falls back to an unsafe injector. */
class InputBackendManager(private val backends: List<InputBackend>) {
    private var active: InputBackend? = null
    @Volatile var lastError: String? = null
        private set
    @Synchronized fun activate(id: String): BackendCapability {
        releaseAndStop()
        val backend = backends.firstOrNull { it.id == id }
            ?: return BackendCapability(InputBackendState.UNSUPPORTED, "Backend not installed")
        val result = runCatching { backend.initialize() }
            .getOrElse { lastError = it.message ?: it::class.java.simpleName; BackendCapability(InputBackendState.ERROR, lastError ?: "Initialization failed") }
        if (result.state == InputBackendState.ERROR) lastError = result.detail
        if (result.state == InputBackendState.READY || result.state == InputBackendState.LIMITED) {
            active = backend
            lastError = null
        }
        return result
    }
    @Synchronized fun submit(action: InputAction): Result<Unit> {
        val result = active?.let { runCatching { it.submit(action).getOrThrow() } }
            ?: Result.failure(IllegalStateException("No active input backend"))
        result.onFailure { lastError = it.message ?: it::class.java.simpleName }
        return result
    }
    @Synchronized fun emergencyRelease(): Result<Unit> {
        val result = active?.releaseAll() ?: Result.success(Unit)
        result.onFailure { lastError = it.message ?: it::class.java.simpleName }
        return result
    }
    @Synchronized fun disconnected() {
        runCatching { active?.onDisconnected() }.onFailure { lastError = it.message ?: it::class.java.simpleName }
        active = null
    }
    @Synchronized fun shutdown() = releaseAndStop()
    private fun releaseAndStop() {
        val errors = mutableListOf<String>()
        active?.let { backend ->
            runCatching { backend.releaseAll().getOrThrow() }.onFailure { errors += "release: ${it.message ?: it::class.java.simpleName}" }
            runCatching { backend.shutdown() }.onFailure { errors += "shutdown: ${it.message ?: it::class.java.simpleName}" }
        }
        active = null
        lastError = errors.takeIf { it.isNotEmpty() }?.joinToString("; ")
    }
}

enum class BindingMode { HOLD, TOGGLE, REPEAT }
data class InputBinding(val source: String, val target: String, val mode: BindingMode, val modifiers: Set<String> = emptySet()) {
    init { require(source.isNotBlank() && target.isNotBlank()); require(source.length <= 64 && target.length <= 64) }
}

/** Pure mapping event reducer. It tracks held virtual controls and always supports panic release. */
class MappingRuntime(bindings: List<InputBinding>) {
    private val bySource = bindings.groupBy { it.source }
    private val held = linkedSetOf<String>()
    private val toggled = linkedSetOf<String>()
    @Synchronized fun keyDown(source: String, activeModifiers: Set<String> = emptySet()): List<InputAction> {
        val out = mutableListOf<InputAction>()
        bySource[source].orEmpty().filter { activeModifiers.containsAll(it.modifiers) }.forEach { b -> when (b.mode) {
            BindingMode.HOLD -> if (held.add(b.target)) out += InputAction(b.target, true)
            BindingMode.TOGGLE -> { if (toggled.remove(b.target)) out += InputAction(b.target, false) else { toggled.add(b.target); out += InputAction(b.target, true) } }
            BindingMode.REPEAT -> out += InputAction(b.target, true)
        } }
        return out
    }
    @Synchronized fun keyUp(source: String): List<InputAction> = bySource[source].orEmpty().filter { it.mode == BindingMode.HOLD }
        .mapNotNull { if (held.remove(it.target)) InputAction(it.target, false) else null }
    @Synchronized fun releaseAll(): List<InputAction> {
        val actions = (held + toggled).map { InputAction(it, false) }
        held.clear(); toggled.clear(); return actions
    }
    @Synchronized fun heldControls(): Set<String> = (held + toggled).toSet()
}

object AnalogMath {
    fun applyDeadZone(value: Float, deadZone: Float): Float {
        require(value.isFinite() && deadZone.isFinite() && deadZone in 0f..0.95f)
        val v = value.coerceIn(-1f, 1f)
        if (kotlin.math.abs(v) <= deadZone) return 0f
        return (kotlin.math.sign(v) * ((kotlin.math.abs(v) - deadZone) / (1f - deadZone))).coerceIn(-1f, 1f)
    }
    fun sensitivity(value: Float, multiplier: Float): Float {
        require(value.isFinite() && multiplier.isFinite() && multiplier in 0f..10f)
        return (value.coerceIn(-1f, 1f) * multiplier).coerceIn(-1f, 1f)
    }
    fun applySensitivityCurve(value: Float, deadZone: Float, multiplier: Float, exponent: Float = 1f): Float {
        require(exponent.isFinite() && exponent in 0.5f..3f)
        val dz = applyDeadZone(value, deadZone)
        val curved = kotlin.math.sign(dz) * Math.pow(kotlin.math.abs(dz).toDouble(), exponent.toDouble()).toFloat()
        return sensitivity(curved, multiplier)
    }
}

object MouseMath {
    fun transformDelta(
        dx: Float,
        dy: Float,
        sensX: Float,
        sensY: Float,
        deadZone: Float = 0f,
        acceleration: Float = 1f,
        smoothing: Float = 0f,
        prevX: Float = 0f,
        prevY: Float = 0f
    ): Pair<Float, Float> {
        require(dx.isFinite() && dy.isFinite() && sensX.isFinite() && sensY.isFinite())
        require(deadZone in 0f..50f && acceleration in 0.5f..3f && smoothing in 0f..0.95f)
        val mag = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (mag <= deadZone) return 0f to 0f
        val accelFactor = Math.pow((mag / 10f).coerceAtLeast(1f).toDouble(), (acceleration - 1f).toDouble()).toFloat()
        val rawX = dx * sensX * accelFactor
        val rawY = dy * sensY * accelFactor
        val outX = prevX * smoothing + rawX * (1f - smoothing)
        val outY = prevY * smoothing + rawY * (1f - smoothing)
        return outX to outY
    }
}


data class MappingConflict(val source: String, val target: String, val reason: String)
object MappingConflictDetector {
    fun detect(bindings: List<InputBinding>): List<MappingConflict> = bindings
        .groupBy { it.source to it.target }
        .filterValues { it.size > 1 }
        .map { (pair, duplicates) -> MappingConflict(pair.first, pair.second, "Duplicate source-to-target binding (${duplicates.size} entries)") }
}
