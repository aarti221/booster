package peakride.core.network

import kotlin.math.sqrt

data class NetworkProbeSample(val timestampMs: Long, val latencyMs: Double?, val success: Boolean) {
    init { require(timestampMs >= 0); require(latencyMs == null || latencyMs.isFinite() && latencyMs >= 0) }
}
data class NetworkQualitySummary(val sampleCount: Int, val successCount: Int, val packetLossPercent: Double?, val averageLatencyMs: Double?, val jitterMs: Double?, val p95LatencyMs: Double?)
object NetworkDiagnostics {
    fun summarize(samples: List<NetworkProbeSample>): NetworkQualitySummary {
        if (samples.isEmpty()) return NetworkQualitySummary(0, 0, null, null, null, null)
        val good = samples.filter { it.success && it.latencyMs != null }.mapNotNull { it.latencyMs }.sorted()
        val avg = good.takeIf { it.isNotEmpty() }?.average()
        val diffs = good.zipWithNext { a, b -> b - a }
        val jitter = if (diffs.isEmpty()) null else { val mean = diffs.average(); sqrt(diffs.map { (it - mean) * (it - mean) }.average()) }
        val p95 = good.takeIf { it.isNotEmpty() }?.let { it[((it.size - 1) * .95).toInt()] }
        return NetworkQualitySummary(samples.size, good.size, (samples.size - good.size) * 100.0 / samples.size, avg, jitter, p95)
    }
}
