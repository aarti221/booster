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
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun validate(): List<String> = buildList {
        if (schemaVersion != CURRENT_SCHEMA) add("Unsupported profile schema")
        if (!gamePackage.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) add("Invalid game package")
        if (profileName.isBlank() || profileName.length > 80) add("Invalid profile name")
        if (mappings.size > MappingProfile.MAX_ELEMENTS) add("Too many mapping elements")
        if (mappings.map { it.id }.distinct().size != mappings.size) add("Duplicate mapping IDs")
        if (createdAtMs < 0 || updatedAtMs < createdAtMs) add("Invalid timestamps")
        if (backendId != null && backendId.length > 64) add("Invalid backend identifier")
    }
    fun toMappingProfile() = MappingProfile(MappingProfile.CURRENT_SCHEMA_VERSION, gamePackage, profileName, mappings)
    companion object { const val CURRENT_SCHEMA = 1 }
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
