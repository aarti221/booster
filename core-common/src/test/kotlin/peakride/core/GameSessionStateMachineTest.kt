package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import peakride.core.sessions.*

class GameSessionStateMachineTest {
    @Test fun `normal lifecycle`() {
        val machine = GameSessionStateMachine()
        assertEquals(GameSessionState.GAME_DETECTED, machine.dispatch(SessionEvent.GAME_FOUND))
        assertEquals(GameSessionState.INITIALIZING, machine.dispatch(SessionEvent.BEGIN_INITIALIZATION))
        assertEquals(GameSessionState.ACTIVE, machine.dispatch(SessionEvent.INITIALIZATION_SUCCEEDED))
        assertEquals(GameSessionState.PAUSED, machine.dispatch(SessionEvent.PAUSE))
        assertEquals(GameSessionState.ACTIVE, machine.dispatch(SessionEvent.RESUME))
        assertEquals(GameSessionState.STOPPING, machine.dispatch(SessionEvent.GAME_EXITED))
        assertEquals(GameSessionState.IDLE, machine.dispatch(SessionEvent.CLEANUP_SUCCEEDED))
    }

    @Test fun `cleanup failure enters recoverable error`() {
        val machine = GameSessionStateMachine(GameSessionState.ACTIVE)
        machine.dispatch(SessionEvent.GAME_EXITED)
        assertEquals(GameSessionState.ERROR, machine.dispatch(SessionEvent.CLEANUP_FAILED))
        assertEquals(GameSessionState.IDLE, machine.dispatch(SessionEvent.RECOVERY_SUCCEEDED))
    }

    @Test fun `invalid event does not invent transition`() {
        val machine = GameSessionStateMachine()
        assertEquals(GameSessionState.IDLE, machine.dispatch(SessionEvent.RESUME))
    }
}
