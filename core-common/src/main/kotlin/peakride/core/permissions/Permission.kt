package peakride.core.permissions

/** Permission states; never show Granted without verification. */
enum class PermissionState { GRANTED, DENIED, RESTRICTED, NOT_REQUESTED, UNAVAILABLE, REQUIRES_SETTINGS, REQUIRES_SHIZUKU, REQUIRES_ROOT }

data class PermissionInfo(
    val id: String, val title: String, val whyNeeded: String, val state: PermissionState,
    val whatHappensIfDenied: String = "Feature limited; PeakRide continues."
)

/** Platform backends verify actual state; safe features continue regardless. */
interface PermissionChecker { fun check(id: String): PermissionState }
