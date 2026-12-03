package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import peakride.core.network.NetworkCause
import peakride.core.network.NetworkEngine

class NetworkEngineTest {

    @Test
    fun classifiesNetworkCauseWhenFramesStableButLatencyBad() {
        assertEquals(
            NetworkCause.NETWORK,
            NetworkEngine.cause(pingMs = 150.0, jitterMs = 20.0, packetLoss = 0.0, fpsStable = true)
        )
    }

    @Test
    fun classifiesRenderingCauseWhenFramesUnstableAndNetworkFine() {
        assertEquals(
            NetworkCause.RENDERING,
            NetworkEngine.cause(pingMs = 20.0, jitterMs = 5.0, packetLoss = 0.0, fpsStable = false)
        )
    }
}
