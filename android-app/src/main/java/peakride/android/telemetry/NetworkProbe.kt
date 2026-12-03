package peakride.android.telemetry

import java.net.InetSocketAddress
import java.net.Socket

/** Small real TCP latency probe. It measures internet path health, not a game's server ping. */
object NetworkProbe {
    private var previousMs: Double? = null

    fun sample(): Triple<Double?, Double?, Double?> {
        val start = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 443), 350)
            }
            val ms = (System.nanoTime() - start) / 1_000_000.0
            val jitter = previousMs?.let { kotlin.math.abs(ms - it) }
            previousMs = ms
            Triple(ms, jitter, 0.0)
        } catch (_: Throwable) {
            previousMs = null
            Triple(null, null, 100.0)
        }
    }
}
