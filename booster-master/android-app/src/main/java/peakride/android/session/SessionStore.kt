package peakride.android.session

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import peakride.core.report.SessionReport

/**
 * Persists finished session reports on-device as JSON. Local only: nothing is uploaded and
 * no account or network access is involved.
 */
object SessionStore {
    private const val PREFS = "peakride_sessions"
    private const val KEY_SESSIONS = "sessions"

    fun append(context: Context, report: SessionReport) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val array = readArray(prefs.getString(KEY_SESSIONS, null))
        array.put(toJson(report))
        prefs.edit().putString(KEY_SESSIONS, array.toString()).apply()
    }

    /** Number of stored reports without deserialising them. */
    fun count(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return readArray(prefs.getString(KEY_SESSIONS, null)).length()
    }

    /** Removes every stored session report. Returns true when the store is empty afterwards. */
    fun clear(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_SESSIONS).apply()
        return count(context) == 0
    }

    fun load(context: Context): List<SessionReport> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val array = readArray(prefs.getString(KEY_SESSIONS, null))
        return (0 until array.length())
            .mapNotNull { index -> runCatching { fromJson(array.getJSONObject(index)) }.getOrNull() }
    }

    private fun readArray(raw: String?): JSONArray =
        if (raw.isNullOrEmpty()) JSONArray() else runCatching { JSONArray(raw) }.getOrDefault(JSONArray())

    private fun toJson(r: SessionReport): JSONObject = JSONObject().apply {
        put("durationMs", r.durationMs)
        put("gameName", r.gameName ?: JSONObject.NULL)
        put("averageFps", r.averageFps ?: JSONObject.NULL)
        put("medianFps", r.medianFps ?: JSONObject.NULL)
        put("minFps", r.minFps ?: JSONObject.NULL)
        put("onePercentLow", r.onePercentLow ?: JSONObject.NULL)
        put("pointOnePercentLow", r.pointOnePercentLow ?: JSONObject.NULL)
        put("frameTimeStability", r.frameTimeStability ?: JSONObject.NULL)
        put("majorDrops", r.majorDrops)
        put("stutterCount", r.stutterCount)
        put("timeBelowTargetMs", r.timeBelowTargetMs)
        put("peakTempC", r.peakTempC ?: JSONObject.NULL)
        put("avgTempC", r.avgTempC ?: JSONObject.NULL)
        put("batteryConsumedPercent", r.batteryConsumedPercent ?: JSONObject.NULL)
        put("networkQuality", r.networkQuality)
        put("primaryBottleneck", r.primaryBottleneck)
        put("confidencePercent", r.confidencePercent)
        put("optimizationActions", JSONArray(r.optimizationActions))
        put("successfulActions", JSONArray(r.successfulActions))
        put("rolledBackActions", JSONArray(r.rolledBackActions))
        put("performanceScore", r.performanceScore)
        put("frameDataAvailable", r.frameDataAvailable)
    }

    private fun fromJson(o: JSONObject): SessionReport = SessionReport(
        durationMs = o.optLong("durationMs"),
        gameName = o.optStringOrNull("gameName"),
        averageFps = o.optDoubleOrNull("averageFps"),
        medianFps = o.optDoubleOrNull("medianFps"),
        minFps = o.optDoubleOrNull("minFps"),
        onePercentLow = o.optDoubleOrNull("onePercentLow"),
        pointOnePercentLow = o.optDoubleOrNull("pointOnePercentLow"),
        frameTimeStability = o.optDoubleOrNull("frameTimeStability"),
        majorDrops = o.optInt("majorDrops"),
        stutterCount = o.optInt("stutterCount"),
        timeBelowTargetMs = o.optLong("timeBelowTargetMs"),
        peakTempC = o.optDoubleOrNull("peakTempC"),
        avgTempC = o.optDoubleOrNull("avgTempC"),
        batteryConsumedPercent = o.optDoubleOrNull("batteryConsumedPercent"),
        networkQuality = o.optString("networkQuality", "unavailable"),
        primaryBottleneck = o.optString("primaryBottleneck", "unknown"),
        confidencePercent = o.optInt("confidencePercent"),
        optimizationActions = o.optStringList("optimizationActions"),
        successfulActions = o.optStringList("successfulActions"),
        rolledBackActions = o.optStringList("rolledBackActions"),
        performanceScore = o.optInt("performanceScore"),
        frameDataAvailable = o.optBoolean("frameDataAvailable", false)
    )

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).ifBlank { null }

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }

    private fun JSONObject.optStringList(key: String): List<String> {
        val array = optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optString(it).ifBlank { null } }
    }
}
