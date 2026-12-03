package peakride.core.capabilities

import peakride.core.entitlement.CapabilityState

/** A single detected capability. */
data class Capability(
    val id: String,
    val name: String,
    val state: CapabilityState,
    val detail: String? = null,
    val reason: String? = null,
    val requiredPermission: String? = null,
    val requiredLevel: Int = 0 // 0 normal,1 standard,2 permission,3 shizuku,4 root
)

/** What a platform backend reports. Unavailable defaults; never fabricate. */
data class DevicePerformanceProfile(
    val deviceModel: String = "Unavailable",
    val manufacturer: String = "Unavailable",
    val os: String = "Unavailable",
    val apiLevel: Int? = null,
    val cpuArch: String = "Unavailable",
    val cpuCores: Int? = null,
    val gpu: String = "Unavailable",
    val ramTotalBytes: Long? = null,
    val storageTotalBytes: Long? = null,
    val displayResolution: String = "Unavailable",
    val supportedRefreshRates: List<Float> = emptyList(),
    val currentRefreshRate: Float? = null,
    val thermalCapability: CapabilityState = CapabilityState.UNAVAILABLE,
    val shizuku: CapabilityState = CapabilityState.UNAVAILABLE,
    val root: CapabilityState = CapabilityState.UNAVAILABLE,
    val capabilities: List<Capability> = emptyList()
) {
    fun capability(id: String): Capability? = capabilities.firstOrNull { it.id == id }
    fun isSupported(id: String): Boolean = capability(id)?.state == CapabilityState.SUPPORTED
}
