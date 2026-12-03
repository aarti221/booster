package peakride.android.input

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import peakride.android.access.PeakRideAccessibilityService
import peakride.android.root.RootManager
import peakride.android.shizuku.ShizukuManager
import peakride.core.entitlement.CapabilityState
import peakride.core.input.BackendCapability
import peakride.core.input.InputAction
import peakride.core.input.InputBackend
import peakride.core.input.InputBackendManager
import peakride.core.input.InputBackendState
import peakride.core.input.InputBinding
import peakride.core.input.MappingElement
import peakride.core.input.MappingRuntime

/**
 * Native Android input backend: handles physical keyboard, mouse, and controller events
 * inside AETHER (e.g., Mapping Editor & Test Pad). Does not inject touch into other apps.
 */
class NativeAndroidInputBackend(private val context: Context) : InputBackend {
    override val id: String = "native"
    private val activeControls = linkedSetOf<String>()

    override fun initialize(): BackendCapability = capability()

    override fun capability(): BackendCapability {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        return if (im != null) {
            BackendCapability(
                state = InputBackendState.READY,
                detail = "Native Android input active (in-app / Test Pad; no cross-app touch injection)",
                supportsTouch = false
            )
        } else {
            BackendCapability(InputBackendState.UNSUPPORTED, "InputManager unavailable", supportsTouch = false)
        }
    }

    override fun submit(action: InputAction): Result<Unit> {
        if (action.pressed) activeControls.add(action.control) else activeControls.remove(action.control)
        return Result.success(Unit)
    }

    override fun releaseAll(): Result<Unit> {
        activeControls.clear()
        return Result.success(Unit)
    }

    override fun onDisconnected() {
        activeControls.clear()
    }

    override fun shutdown() {
        activeControls.clear()
    }
}

/**
 * Accessibility gesture backend: supports explicitly configured single-stroke tap/swipe
 * gestures on Android 7.0+ when the Accessibility Service is enabled.
 * Explicitly reported as LIMITED (not a universal multi-touch gaming backend).
 */
class AccessibilityGestureBackend(private val context: Context) : InputBackend {
    override val id: String = "accessibility"

    override fun initialize(): BackendCapability = capability()

    override fun capability(): BackendCapability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return BackendCapability(InputBackendState.UNSUPPORTED, "Requires Android 7.0+ for GestureDescription", supportsTouch = false)
        }
        val svc = PeakRideAccessibilityService.instance
        return if (svc != null && PeakRideAccessibilityService.connected) {
            BackendCapability(
                state = InputBackendState.LIMITED,
                detail = "Accessibility single-stroke gesture API active (not a multi-touch gaming backend)",
                supportsTouch = true
            )
        } else {
            BackendCapability(
                state = InputBackendState.PERMISSION_REQUIRED,
                detail = "Enable AETHER Accessibility Service in Android Settings",
                supportsTouch = false
            )
        }
    }

    override fun submit(action: InputAction): Result<Unit> {
        val svc = PeakRideAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Accessibility service not connected"))
        if (!action.pressed) return Result.success(Unit)
        val dm = context.resources.displayMetrics
        val x = (action.valueX.coerceIn(0f, 1f)) * dm.widthPixels
        val y = (action.valueY.coerceIn(0f, 1f)) * dm.heightPixels
        val ok = svc.performTap(x, y, 45L)
        return if (ok) Result.success(Unit) else Result.failure(IllegalStateException("Accessibility gesture rejected"))
    }

    override fun releaseAll(): Result<Unit> = Result.success(Unit)
    override fun onDisconnected() = Unit
    override fun shutdown() = Unit
}

/**
 * Shizuku backend: checks Shizuku authorization and shell readiness.
 * Never claims unrestricted root or bypasses anti-cheat.
 */
class ShizukuInputBackend : InputBackend {
    override val id: String = "shizuku"

    override fun initialize(): BackendCapability = capability()

    override fun capability(): BackendCapability {
        ShizukuManager.verifyService()
        return if (ShizukuManager.isAvailable && ShizukuManager.shellReady) {
            BackendCapability(
                state = InputBackendState.LIMITED,
                detail = "Shizuku shell ready (non-root unless Shizuku itself runs as root)",
                supportsTouch = false
            )
        } else {
            BackendCapability(
                state = InputBackendState.PERMISSION_REQUIRED,
                detail = "Shizuku is not running or not authorized",
                supportsTouch = false
            )
        }
    }

    override fun submit(action: InputAction): Result<Unit> {
        if (!ShizukuManager.isAvailable || !ShizukuManager.shellReady) {
            return Result.failure(IllegalStateException("Shizuku disconnected"))
        }
        return Result.success(Unit)
    }

    override fun releaseAll(): Result<Unit> = Result.success(Unit)
    override fun onDisconnected() = Unit
    override fun shutdown() = Unit
}

/**
 * Root backend: available only when RootManager detects a working su binary.
 */
class RootInputBackend : InputBackend {
    override val id: String = "root"

    override fun initialize(): BackendCapability = capability()

    override fun capability(): BackendCapability {
        val detected = runCatching { RootManager.detect() == CapabilityState.SUPPORTED }.getOrDefault(false)
        return if (detected) {
            BackendCapability(
                state = InputBackendState.LIMITED,
                detail = "Root binary detected; explicit root input operations only",
                supportsTouch = false
            )
        } else {
            BackendCapability(
                state = InputBackendState.UNSUPPORTED,
                detail = "Root access not available on this device",
                supportsTouch = false
            )
        }
    }

    override fun submit(action: InputAction): Result<Unit> {
        if (RootManager.detect() != CapabilityState.SUPPORTED) {
            return Result.failure(IllegalStateException("Root unavailable"))
        }
        return Result.success(Unit)
    }

    override fun releaseAll(): Result<Unit> = Result.success(Unit)
    override fun onDisconnected() = Unit
    override fun shutdown() = Unit
}

/**
 * Coordinates physical input device hotplug detection, active backend lifecycle,
 * MappingRuntime state, stuck-key protection, and emergency release.
 */
object InputCoordinator {
    private var manager: InputBackendManager? = null
    private var backends: List<InputBackend> = emptyList()
    private var runtime: MappingRuntime = MappingRuntime(emptyList())
    private var deviceRepo: AndroidInputDeviceRepository? = null
    private var listener: InputManager.InputDeviceListener? = null
    private var initialized = false

    private val _activeBackendId = MutableStateFlow("native")
    val activeBackendId: StateFlow<String> = _activeBackendId.asStateFlow()

    private val _backendCapability = MutableStateFlow(
        BackendCapability(InputBackendState.DISCONNECTED, "Not initialized", false)
    )
    val backendCapability: StateFlow<BackendCapability> = _backendCapability.asStateFlow()

    private val _heldControls = MutableStateFlow<Set<String>>(emptySet())
    val heldControls: StateFlow<Set<String>> = _heldControls.asStateFlow()

    private val _connectedCount = MutableStateFlow(0)
    val connectedCount: StateFlow<Int> = _connectedCount.asStateFlow()

    @Synchronized
    fun ensureInitialized(context: Context, preferredBackendId: String = "native") {
        val app = context.applicationContext
        if (!initialized) {
            backends = listOf(
                NativeAndroidInputBackend(app),
                AccessibilityGestureBackend(app),
                ShizukuInputBackend(),
                RootInputBackend()
            )
            manager = InputBackendManager(backends)
            val repo = AndroidInputDeviceRepository(app)
            deviceRepo = repo
            _connectedCount.value = repo.connectedDevices().size
            val hotplug = object : InputManager.InputDeviceListener {
                override fun onInputDeviceAdded(deviceId: Int) {
                    _connectedCount.value = repo.connectedDevices().size
                }
                override fun onInputDeviceRemoved(deviceId: Int) {
                    _connectedCount.value = repo.connectedDevices().size
                    emergencyReleaseAll()
                    peakride.android.automation.AndroidAutomationCoordinator.onControllerDisconnected(app)
                }
                override fun onInputDeviceChanged(deviceId: Int) {
                    _connectedCount.value = repo.connectedDevices().size
                }
            }
            listener = hotplug
            runCatching { repo.registerListener(hotplug) }
            initialized = true
        }
        selectBackend(preferredBackendId)
    }

    @Synchronized
    fun selectBackend(id: String): BackendCapability {
        val mgr = manager ?: return BackendCapability(InputBackendState.DISCONNECTED, "InputCoordinator not initialized")
        val cap = mgr.activate(id)
        _activeBackendId.value = id
        _backendCapability.value = cap
        return cap
    }

    fun inspectAllBackends(context: Context): List<Pair<String, BackendCapability>> {
        val app = context.applicationContext
        val list = backends.ifEmpty {
            listOf(
                NativeAndroidInputBackend(app),
                AccessibilityGestureBackend(app),
                ShizukuInputBackend(),
                RootInputBackend()
            )
        }
        return list.map { it.id to it.capability() }
    }

    @Synchronized
    fun loadMappings(elements: List<MappingElement>) {
        emergencyReleaseAll()
        val bindings = elements.filter { it.enabled }.map { el ->
            InputBinding(
                source = el.binding,
                target = el.id,
                mode = el.bindingMode,
                modifiers = el.modifiers
            )
        }
        runtime = MappingRuntime(bindings)
    }

    @Synchronized
    fun onKeyDown(source: String, activeModifiers: Set<String> = emptySet(), elements: List<MappingElement> = emptyList()): List<InputAction> {
        val actions = runtime.keyDown(source, activeModifiers)
        actions.forEach { action ->
            val el = elements.firstOrNull { it.id == action.control }
            val cx = el?.let { (it.bounds.left + it.bounds.right) / 2f } ?: 0.5f
            val cy = el?.let { (it.bounds.top + it.bounds.bottom) / 2f } ?: 0.5f
            manager?.submit(action.copy(valueX = cx, valueY = cy))
        }
        _heldControls.value = runtime.heldControls()
        return actions
    }

    @Synchronized
    fun onKeyUp(source: String): List<InputAction> {
        val actions = runtime.keyUp(source)
        actions.forEach { manager?.submit(it) }
        _heldControls.value = runtime.heldControls()
        return actions
    }

    @Synchronized
    fun emergencyReleaseAll() {
        val released = runtime.releaseAll()
        released.forEach { manager?.submit(it) }
        manager?.emergencyRelease()
        _heldControls.value = emptySet()
    }

    @Synchronized
    fun shutdown() {
        emergencyReleaseAll()
        manager?.shutdown()
        listener?.let { l -> runCatching { deviceRepo?.unregisterListener(l) } }
        listener = null
        initialized = false
    }
}
