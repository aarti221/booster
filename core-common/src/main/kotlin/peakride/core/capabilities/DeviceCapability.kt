package peakride.core.capabilities

/**
 * Release-facing capability state. This is deliberately separate from the legacy
 * entitlement CapabilityState enum so persisted/serialized values remain compatible.
 */
enum class DeviceCapabilityState {
    FULL, LIMITED, UNSUPPORTED, PERMISSION_REQUIRED, TEMPORARILY_UNAVAILABLE, ERROR
}

enum class CapabilityFacet { HARDWARE, API, PERMISSION, OPERATIONAL }

data class CapabilityEvidence(
    val facet: CapabilityFacet,
    val available: Boolean,
    val detail: String? = null
)

data class DeviceCapability(
    val id: String,
    val displayName: String,
    val state: DeviceCapabilityState,
    val evidence: List<CapabilityEvidence>,
    val source: String,
    val checkedAtEpochMs: Long,
    val limitations: List<String> = emptyList(),
    val diagnostic: String? = null
) {
    init {
        require(id.isNotBlank())
        require(displayName.isNotBlank())
        require(source.isNotBlank())
        require(checkedAtEpochMs >= 0L)
    }
}

/** Immutable snapshot; platform code is responsible for supplying real evidence. */
data class DeviceCompatibilityReport(
    val deviceName: String,
    val apiLevel: Int,
    val generatedAtEpochMs: Long,
    val capabilities: List<DeviceCapability>
) {
    init {
        require(deviceName.isNotBlank())
        require(apiLevel >= 1)
        require(generatedAtEpochMs >= 0L)
        require(capabilities.map { it.id }.distinct().size == capabilities.size) {
            "Capability IDs must be unique"
        }
    }

    fun capability(id: String): DeviceCapability? = capabilities.firstOrNull { it.id == id }
}

/**
 * Deterministic resolver. Hardware/API absence is UNSUPPORTED; missing user access
 * is PERMISSION_REQUIRED; transient operational failure is TEMPORARILY_UNAVAILABLE.
 * Operational verification is required before FULL can be reported.
 */
object CapabilityStateResolver {
    fun resolve(
        hardwareAvailable: Boolean?,
        apiAvailable: Boolean?,
        permissionGranted: Boolean?,
        operationalVerified: Boolean?,
        transientFailure: Boolean = false,
        error: Boolean = false
    ): DeviceCapabilityState = when {
        error -> DeviceCapabilityState.ERROR
        transientFailure -> DeviceCapabilityState.TEMPORARILY_UNAVAILABLE
        hardwareAvailable == false || apiAvailable == false -> DeviceCapabilityState.UNSUPPORTED
        permissionGranted == false -> DeviceCapabilityState.PERMISSION_REQUIRED
        operationalVerified == true && hardwareAvailable == true && apiAvailable == true &&
            permissionGranted != false -> DeviceCapabilityState.FULL
        operationalVerified == false -> DeviceCapabilityState.LIMITED
        else -> DeviceCapabilityState.LIMITED
    }
}

/** Mutable registry with deterministic replacement semantics, suitable for platform adapters. */
class CapabilityRegistry {
    private val entries = linkedMapOf<String, DeviceCapability>()

    @Synchronized
    fun update(capability: DeviceCapability) {
        entries[capability.id] = capability
    }

    @Synchronized
    fun get(id: String): DeviceCapability? = entries[id]

    @Synchronized
    fun snapshot(deviceName: String, apiLevel: Int, nowEpochMs: Long): DeviceCompatibilityReport =
        DeviceCompatibilityReport(deviceName, apiLevel, nowEpochMs, entries.values.toList())
}
