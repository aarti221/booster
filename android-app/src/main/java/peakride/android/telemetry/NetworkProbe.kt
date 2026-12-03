package peakride.android.telemetry

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import peakride.core.network.NetworkDiagnostics
import peakride.core.network.NetworkProbeSample
import peakride.core.network.NetworkQualitySummary
import java.net.InetSocketAddress
import java.net.Socket

data class NetworkDiagnosticReport(
    val connectionType: String,
    val internetSummary: NetworkQualitySummary,
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val endpoint: String,
    val timestampMs: Long
)

/** Real TCP latency probe + ConnectivityManager + TrafficStats. */
object NetworkProbe {
    private var previousMs: Double? = null
    private const val DEFAULT_HOST = "1.1.1.1"
    private const val DEFAULT_PORT = 443

    fun sample(): Triple<Double?, Double?, Double?> {
        val start = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(DEFAULT_HOST, DEFAULT_PORT), 350)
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

    fun connectionType(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Unavailable"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val net = cm.activeNetwork ?: return "Disconnected"
            val caps = cm.getNetworkCapabilities(net) ?: return "Disconnected"
            return when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Other"
            }
        }
        @Suppress("DEPRECATION")
        return cm.activeNetworkInfo?.typeName ?: "Unknown"
    }

    fun runDiagnosticBurst(context: Context, count: Int = 5): NetworkDiagnosticReport {
        val samples = (0 until count).map {
            val (lat, _, _) = sample()
            NetworkProbeSample(System.currentTimeMillis(), lat, lat != null)
        }
        val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        return NetworkDiagnosticReport(
            connectionType = connectionType(context),
            internetSummary = NetworkDiagnostics.summarize(samples),
            totalRxBytes = rx,
            totalTxBytes = tx,
            endpoint = "$DEFAULT_HOST:$DEFAULT_PORT",
            timestampMs = System.currentTimeMillis()
        )
    }
}
