package peakride.core.sessions

enum class GameSessionState {
    IDLE, GAME_DETECTED, INITIALIZING, ACTIVE, PAUSED, STOPPING, ERROR
}

enum class SessionEvent {
    GAME_FOUND, BEGIN_INITIALIZATION, INITIALIZATION_SUCCEEDED, INITIALIZATION_FAILED,
    PAUSE, RESUME, GAME_EXITED, CLEANUP_SUCCEEDED, CLEANUP_FAILED,
    RECOVERY_SUCCEEDED, RESET
}

data class SessionTransition(
    val from: GameSessionState,
    val event: SessionEvent,
    val to: GameSessionState
)

/** Pure state machine. Side effects (services, overlay, mappings) belong to an owner/coordinator. */
class GameSessionStateMachine(initial: GameSessionState = GameSessionState.IDLE) {
    var state: GameSessionState = initial
        private set

    fun dispatch(event: SessionEvent): GameSessionState {
        state = transition(state, event)
        return state
    }

    companion object {
        fun transition(state: GameSessionState, event: SessionEvent): GameSessionState = when (state) {
            GameSessionState.IDLE -> when (event) {
                SessionEvent.GAME_FOUND -> GameSessionState.GAME_DETECTED
                else -> state
            }
            GameSessionState.GAME_DETECTED -> when (event) {
                SessionEvent.GAME_FOUND -> state
                SessionEvent.BEGIN_INITIALIZATION -> GameSessionState.INITIALIZING
                SessionEvent.RESET -> GameSessionState.IDLE
                SessionEvent.GAME_EXITED -> GameSessionState.STOPPING
                SessionEvent.INITIALIZATION_SUCCEEDED -> GameSessionState.ACTIVE
                SessionEvent.INITIALIZATION_FAILED -> GameSessionState.ERROR
                else -> state
            }
            GameSessionState.INITIALIZING -> when (event) {
                SessionEvent.INITIALIZATION_SUCCEEDED -> GameSessionState.ACTIVE
                SessionEvent.INITIALIZATION_FAILED -> GameSessionState.ERROR
                SessionEvent.GAME_EXITED -> GameSessionState.STOPPING
                else -> state
            }
            GameSessionState.ACTIVE -> when (event) {
                SessionEvent.PAUSE -> GameSessionState.PAUSED
                SessionEvent.GAME_EXITED -> GameSessionState.STOPPING
                SessionEvent.INITIALIZATION_FAILED -> GameSessionState.ERROR
                else -> state
            }
            GameSessionState.PAUSED -> when (event) {
                SessionEvent.RESUME -> GameSessionState.ACTIVE
                SessionEvent.GAME_EXITED -> GameSessionState.STOPPING
                SessionEvent.INITIALIZATION_FAILED -> GameSessionState.ERROR
                else -> state
            }
            GameSessionState.STOPPING -> when (event) {
                SessionEvent.CLEANUP_SUCCEEDED, SessionEvent.RESET -> GameSessionState.IDLE
                SessionEvent.CLEANUP_FAILED -> GameSessionState.ERROR
                else -> state
            }
            GameSessionState.ERROR -> when (event) {
                SessionEvent.RECOVERY_SUCCEEDED, SessionEvent.RESET -> GameSessionState.IDLE
                SessionEvent.GAME_EXITED -> GameSessionState.STOPPING
                else -> state
            }
        }
    }
}
