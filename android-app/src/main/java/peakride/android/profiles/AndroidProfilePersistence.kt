package peakride.android.profiles

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import peakride.core.input.BindingMode
import peakride.core.input.MappingElement
import peakride.core.input.MappingInputKind
import peakride.core.input.NormalizedRect
import peakride.core.profiles.GameProfileDocument
import peakride.core.profiles.ProfilePersistence

/** Local-only profile persistence. Writes one validated JSON snapshot atomically via commit(). */
class AndroidProfilePersistence(context: Context) : ProfilePersistence {
    private val prefs = context.applicationContext.getSharedPreferences("nexos_game_profiles_v1", Context.MODE_PRIVATE)
    @Synchronized override fun readAll(): List<GameProfileDocument> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrElse { return emptyList() }
        return (0 until array.length()).mapNotNull { index ->
            runCatching { decode(array.getJSONObject(index)).migrated() }.getOrNull()?.takeIf { it.validate().isEmpty() }
        }
    }
    @Synchronized override fun writeAll(profiles: List<GameProfileDocument>) {
        require(profiles.all { it.validate().isEmpty() }) { "Refusing to persist invalid AETHER profile" }
        val encoded = JSONArray().apply { profiles.forEach { put(encode(it)) } }.toString()
        check(prefs.edit().putString(KEY, encoded).commit()) { "Profile write failed" }
    }
    fun findForPackage(gamePackage: String): GameProfileDocument? =
        readAll().firstOrNull { it.gamePackage == gamePackage }
    fun exportProfile(profile: GameProfileDocument): String {
        require(profile.validate().isEmpty())
        return encode(profile).toString()
    }
    fun importProfile(json: String): GameProfileDocument {
        require(json.length <= MAX_IMPORT_CHARS) { "Profile file is too large" }
        val profile = decode(JSONObject(json)).migrated()
        require(profile.validate().isEmpty()) { profile.validate().joinToString() }
        return profile
    }
    private fun encode(p: GameProfileDocument) = JSONObject().apply {
        put("schemaVersion", p.schemaVersion); put("gamePackage", p.gamePackage); put("profileName", p.profileName)
        put("backendId", p.backendId ?: JSONObject.NULL); put("overlayEnabled", p.overlayEnabled); put("monitoringEnabled", p.monitoringEnabled)
        put("keymapperEnabled", p.keymapperEnabled)
        put("sensitivity", p.sensitivity.toDouble())
        put("deadZone", p.deadZone.toDouble())
        put("cursorSpeed", p.cursorSpeed.toDouble())
        put("overlayOpacity", p.overlayOpacity.toDouble())
        put("panelEdge", p.panelEdge)
        put("createdAtMs", p.createdAtMs); put("updatedAtMs", p.updatedAtMs)
        put("mappings", JSONArray().apply { p.mappings.forEach { e -> put(JSONObject().apply {
            put("id", e.id); put("kind", e.kind.name); put("binding", e.binding)
            put("left", e.bounds.left.toDouble()); put("top", e.bounds.top.toDouble()); put("right", e.bounds.right.toDouble()); put("bottom", e.bounds.bottom.toDouble())
            put("sensitivity", e.sensitivity.toDouble()); put("deadZone", e.deadZone.toDouble()); put("enabled", e.enabled)
            put("rotationDeg", e.rotationDeg.toDouble()); put("opacity", e.opacity.toDouble())
            put("bindingMode", e.bindingMode.name)
            put("modifiers", JSONArray().apply { e.modifiers.forEach { put(it) } })
        }) } })
    }
    private fun decode(o: JSONObject): GameProfileDocument {
        val array = o.optJSONArray("mappings") ?: JSONArray()
        require(array.length() <= 128) { "Too many mappings" }
        val mappings = (0 until array.length()).map { i ->
            val e = array.getJSONObject(i)
            val modsJson = e.optJSONArray("modifiers")
            val mods = if (modsJson != null) (0 until modsJson.length()).mapNotNull { modsJson.optString(it).takeIf(String::isNotBlank) }.toSet() else emptySet()
            MappingElement(
                id = e.getString("id"), kind = MappingInputKind.valueOf(e.getString("kind")), binding = e.getString("binding"),
                bounds = NormalizedRect(e.getDouble("left").toFloat(), e.getDouble("top").toFloat(), e.getDouble("right").toFloat(), e.getDouble("bottom").toFloat()),
                sensitivity = e.optDouble("sensitivity", 1.0).toFloat(), deadZone = e.optDouble("deadZone", 0.0).toFloat(), enabled = e.optBoolean("enabled", true),
                rotationDeg = e.optDouble("rotationDeg", 0.0).toFloat(), opacity = e.optDouble("opacity", 0.85).toFloat(),
                bindingMode = runCatching { BindingMode.valueOf(e.optString("bindingMode", "HOLD")) }.getOrDefault(BindingMode.HOLD),
                modifiers = mods
            )
        }
        return GameProfileDocument(
            schemaVersion = o.getInt("schemaVersion"), gamePackage = o.getString("gamePackage"), profileName = o.getString("profileName"),
            mappings = mappings, backendId = if (o.isNull("backendId")) null else o.optString("backendId"),
            overlayEnabled = o.optBoolean("overlayEnabled", true), monitoringEnabled = o.optBoolean("monitoringEnabled", true),
            keymapperEnabled = o.optBoolean("keymapperEnabled", false),
            sensitivity = o.optDouble("sensitivity", 1.0).toFloat(),
            deadZone = o.optDouble("deadZone", 0.08).toFloat(),
            cursorSpeed = o.optDouble("cursorSpeed", 1.0).toFloat(),
            overlayOpacity = o.optDouble("overlayOpacity", 0.9).toFloat(),
            panelEdge = o.optString("panelEdge", "RIGHT"),
            createdAtMs = o.getLong("createdAtMs"), updatedAtMs = o.getLong("updatedAtMs")
        )
    }
    companion object { private const val KEY = "profiles"; private const val MAX_IMPORT_CHARS = 256 * 1024 }
}
