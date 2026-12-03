package peakride.core.sessions

/** Side-effect boundary for service owners; implementations must be idempotent. */
interface SessionResourceController {
    fun loadProfile(gamePackage: String)
    fun startMonitoring()
    fun startOverlay()
    fun startKeymapper()
    fun releaseInputs()
    fun stopOverlay()
    fun stopMonitoring()
    fun stopKeymapper()
}

/** Coordinates only user-enabled services and guarantees best-effort cleanup on every exit path. */
class SessionCoordinator(private val resources: SessionResourceController) {
    private val machine = GameSessionStateMachine()
    private var currentPackage: String? = null
    @Volatile var lastCleanupErrors: List<String> = emptyList()
        private set
    @Synchronized fun state() = machine.state
    @Synchronized fun onGameDetected(gamePackage: String, overlay: Boolean, monitoring: Boolean, keymapper: Boolean) {
        require(gamePackage.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")))
        if (machine.state != GameSessionState.IDLE) stop()
        currentPackage = gamePackage
        machine.dispatch(SessionEvent.GAME_FOUND)
        machine.dispatch(SessionEvent.BEGIN_INITIALIZATION)
        try {
            resources.loadProfile(gamePackage)
            if (monitoring) resources.startMonitoring()
            if (overlay) resources.startOverlay()
            if (keymapper) resources.startKeymapper()
            machine.dispatch(SessionEvent.INITIALIZATION_SUCCEEDED)
        } catch (t: Throwable) {
            cleanup()
            machine.dispatch(SessionEvent.INITIALIZATION_FAILED)
            throw t
        }
    }
    @Synchronized fun pause() { machine.dispatch(SessionEvent.PAUSE); cleanupInputsOnly() }
    @Synchronized fun resume() { machine.dispatch(SessionEvent.RESUME) }
    @Synchronized fun stop() {
        if (machine.state == GameSessionState.IDLE) return
        machine.dispatch(SessionEvent.GAME_EXITED)
        cleanup()
        if (machine.state == GameSessionState.STOPPING) {
            machine.dispatch(if (lastCleanupErrors.isEmpty()) SessionEvent.CLEANUP_SUCCEEDED else SessionEvent.CLEANUP_FAILED)
        }
        currentPackage = null
    }
    private fun cleanupInputsOnly() {
        val errors = mutableListOf<String>()
        runCatching { resources.releaseInputs() }.onFailure { errors += "releaseInputs: ${it.message ?: it::class.java.simpleName}" }
        lastCleanupErrors = errors
    }
    private fun cleanup() {
        // Independent cleanup attempts ensure one failing service does not prevent others.
        val errors = mutableListOf<String>()
        runCatching { resources.releaseInputs() }.onFailure { errors += "releaseInputs: ${it.message ?: it::class.java.simpleName}" }
        runCatching { resources.stopKeymapper() }.onFailure { errors += "stopKeymapper: ${it.message ?: it::class.java.simpleName}" }
        runCatching { resources.stopOverlay() }.onFailure { errors += "stopOverlay: ${it.message ?: it::class.java.simpleName}" }
        runCatching { resources.stopMonitoring() }.onFailure { errors += "stopMonitoring: ${it.message ?: it::class.java.simpleName}" }
        lastCleanupErrors = errors
    }
    @Synchronized fun activePackage(): String? = currentPackage
}
