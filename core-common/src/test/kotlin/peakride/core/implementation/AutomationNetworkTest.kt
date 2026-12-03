package peakride.core.implementation

import kotlin.test.Test
import kotlin.test.assertEquals
import peakride.core.automation.*
import peakride.core.network.*

class AutomationNetworkTest {
    @Test fun rulesAreAllowListedAndCanBeDisabled() {
        val engine = AutomationEngine(listOf(AutomationRule("release", AutomationTrigger.CONTROLLER_DISCONNECTED, AutomationAction.RELEASE_INPUTS)))
        assertEquals(1, engine.evaluate(AutomationEvent(AutomationTrigger.CONTROLLER_DISCONNECTED, timestampMs = 1)).size)
        engine.setEnabled("release", false)
        assertEquals(0, engine.evaluate(AutomationEvent(AutomationTrigger.CONTROLLER_DISCONNECTED, timestampMs = 2)).size)
    }
    @Test fun packetLossAndLatencyUseOnlySamples() {
        val result = NetworkDiagnostics.summarize(listOf(NetworkProbeSample(1, 10.0, true), NetworkProbeSample(2, null, false)))
        assertEquals(50.0, result.packetLossPercent)
        assertEquals(10.0, result.averageLatencyMs)
    }
}
