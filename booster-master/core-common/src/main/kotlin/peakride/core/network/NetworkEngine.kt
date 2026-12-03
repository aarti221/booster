package peakride.core.network

/** Network telemetry; null=Unavailable; do not confuse lag with rendering stutter. */
data class NetworkTelemetry(val pingMs: Double?, val jitterMs: Double?, val packetLossPercent: Double?, val stable: Boolean?)
enum class NetworkCause { RENDERING, NETWORK, CPU, GPU, THERMAL, UNKNOWN }

object NetworkEngine {
    fun cause(pingMs: Double?, jitterMs: Double?, packetLoss: Double?, fpsStable: Boolean): NetworkCause {
        val netBad = (pingMs ?: 0.0) > 80 || (jitterMs ?: 0.0) > 30 || (packetLoss ?: 0.0) > 1.0
        return when { netBad && fpsStable -> NetworkCause.NETWORK; !fpsStable && !netBad -> NetworkCause.RENDERING; netBad -> NetworkCause.NETWORK; else -> NetworkCause.UNKNOWN }
    }
}
