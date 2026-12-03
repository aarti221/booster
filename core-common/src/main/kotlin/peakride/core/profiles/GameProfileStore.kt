package peakride.core.profiles

import peakride.core.input.MappingElement
import peakride.core.input.MappingProfile

/** Versioned, data-only profile representation. Imported profiles are never executable. */
data class GameProfileDocument(
    val schemaVersion: Int,
    val gamePackage: String,
    val profileName: String,
    val mappings: List<MappingElement>,
    val backendId: String? = null,
    val overlayEnabled: Boolean = true,
    val monitoringEnabled: Boolean = true,
    val keymapperEnabled: Boolean = false,
    val sensitivity: Float = 1f,
    val deadZone: Float = 0.08f,
    val cursorSpeed: Float = 1f,
    val overlayOpacity: Float = 0.9f,
    val panelEdge: String = "RIGHT",
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun validate(): List<String> = buildList {
        if (schemaVersion !in 1..CURRENT_SCHEMA) add("Unsupported profile schema")
        if (!gamePackage.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) add("Invalid game package")
        if (profileName.isBlank() || profileName.length > 80) add("Invalid profile name")
        if (mappings.size > MappingProfile.MAX_ELEMENTS) add("Too many mapping elements")
        if (mappings.map { it.id }.distinct().size != mappings.size) add("Duplicate mapping IDs")
        if (createdAtMs < 0 || updatedAtMs < createdAtMs) add("Invalid timestamps")
        if (backendId != null && backendId.length > 64) add("Invalid backend identifier")
        if (!sensitivity.isFinite() || sensitivity !in 0.1f..10f) add("Invalid sensitivity")
        if (!deadZone.isFinite() || deadZone !in 0f..0.95f) add("Invalid dead zone")
        if (!cursorSpeed.isFinite() || cursorSpeed !in 0.1f..10f) add("Invalid cursor speed")
        if (!overlayOpacity.isFinite() || overlayOpacity !in 0.1f..1f) add("Invalid overlay opacity")
        if (panelEdge != "LEFT" && panelEdge != "RIGHT") add("Invalid panel edge")
    }
    fun migrated(): GameProfileDocument = if (schemaVersion == CURRENT_SCHEMA) this else copy(schemaVersion = CURRENT_SCHEMA)
    fun toMappingProfile() = MappingProfile(MappingProfile.CURRENT_SCHEMA_VERSION, gamePackage, profileName, mappings)
    companion object { const val CURRENT_SCHEMA = 2 }
}

interface ProfilePersistence {
    fun readAll(): List<GameProfileDocument>
    fun writeAll(profiles: List<GameProfileDocument>)
}

/** In-memory repository for deterministic tests; Android persistence adapter can wrap Room/files atomically. */
class GameProfileRepository(private val persistence: ProfilePersistence) {
    @Synchronized fun all(): List<GameProfileDocument> = persistence.readAll().filter { it.validate().isEmpty() }
    @Synchronized fun save(profile: GameProfileDocument) {
        val errors = profile.validate(); require(errors.isEmpty()) { errors.joinToString() }
        val profiles = persistence.readAll().filterNot { it.gamePackage == profile.gamePackage && it.profileName == profile.profileName }
        persistence.writeAll(profiles + profile)
    }
    @Synchronized fun delete(gamePackage: String, name: String) = persistence.writeAll(
        persistence.readAll().filterNot { it.gamePackage == gamePackage && it.profileName == name }
    )
    fun duplicate(profile: GameProfileDocument, newName: String, nowMs: Long): GameProfileDocument {
        require(newName.isNotBlank() && newName.length <= 80)
        return profile.copy(profileName = newName, createdAtMs = nowMs, updatedAtMs = nowMs)
    }
}
