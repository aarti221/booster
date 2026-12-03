package peakride.core.permissions

enum class AccessState { GRANTED, DENIED, NOT_REQUESTED, SETTINGS_REQUIRED, UNSUPPORTED, RESTRICTED }
data class PermissionDescriptor(val id: String, val title: String, val purpose: String, val enableInstructions: String, val verification: String, val declinedBehavior: String, val minApi: Int = 1)
data class PermissionStatus(val descriptor: PermissionDescriptor, val state: AccessState, val checkedAtMs: Long, val detail: String? = null)

object PermissionCatalog {
    val entries = listOf(
        PermissionDescriptor("overlay", "Display over other apps", "Show the gaming panel and HUD above a game", "Open Android Settings > Apps > Special app access > Display over other apps and allow NEXOS", "Return to NEXOS and refresh permission diagnostics", "Floating panel and HUD remain unavailable"),
        PermissionDescriptor("usage_access", "Usage access", "Identify the foreground game using Android usage events", "Open Settings > Security/Privacy > Special app access > Usage access and allow NEXOS", "Return to NEXOS and refresh diagnostics", "Automatic game detection is limited"),
        PermissionDescriptor("accessibility", "Accessibility service", "Perform only explicitly configured accessibility gestures", "Open Accessibility settings and enable NEXOS only if you need supported gestures", "NEXOS reports the service as enabled after returning", "Accessibility-assisted gestures remain unavailable"),
        PermissionDescriptor("notifications", "Notifications", "Show recording and foreground-service status", "Allow notifications when Android asks, or enable them in App info", "Check notification permission status in NEXOS", "Some status and warning notifications may not appear", 33),
        PermissionDescriptor("media_projection", "Screen capture consent", "Capture screenshots or record the display", "Start capture and approve Android's system screen-sharing prompt", "Android provides a fresh projection token for each session", "Capture and recording cannot start", 21)
    )
}

class PermissionStateRepository {
    private val statuses = linkedMapOf<String, PermissionStatus>()
    @Synchronized fun update(status: PermissionStatus) { statuses[status.descriptor.id] = status }
    @Synchronized fun get(id: String): PermissionStatus? = statuses[id]
    @Synchronized fun snapshot(): List<PermissionStatus> = statuses.values.toList()
}
