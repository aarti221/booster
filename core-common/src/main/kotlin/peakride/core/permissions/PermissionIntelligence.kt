package peakride.core.permissions

enum class AccessState { GRANTED, DENIED, NOT_REQUESTED, SETTINGS_REQUIRED, UNSUPPORTED, RESTRICTED }
data class PermissionDescriptor(val id: String, val title: String, val purpose: String, val enableInstructions: String, val verification: String, val declinedBehavior: String, val minApi: Int = 1)
data class PermissionStatus(val descriptor: PermissionDescriptor, val state: AccessState, val checkedAtMs: Long, val detail: String? = null)

object PermissionCatalog {
    val entries = listOf(
        PermissionDescriptor("overlay", "Display over other apps", "Show the gaming panel and HUD above a game", "Open Android Settings > Apps > Special app access > Display over other apps and allow AETHER", "Return to AETHER and refresh permission diagnostics", "Floating panel and HUD remain unavailable"),
        PermissionDescriptor("usage_access", "Usage access", "Identify the foreground game using Android usage events", "Open Settings > Security/Privacy > Special app access > Usage access and allow AETHER", "Return to AETHER and refresh diagnostics", "Automatic game detection is limited"),
        PermissionDescriptor("accessibility", "Accessibility service", "Perform only explicitly configured accessibility gestures", "Open Accessibility settings and enable AETHER only if you need supported gestures", "AETHER reports the service as enabled after returning", "Accessibility-assisted gestures remain unavailable"),
        PermissionDescriptor("notifications", "Notifications", "Show recording and foreground-service status", "Allow notifications when Android asks, or enable them in App info", "Check notification permission status in AETHER", "Some status and warning notifications may not appear", 33),
        PermissionDescriptor("media_projection", "Screen capture consent", "Capture screenshots or record the display", "Start capture and approve Android's system screen-sharing prompt", "Android provides a fresh projection token for each session", "Capture and recording cannot start", 21),
        PermissionDescriptor("record_audio", "Microphone", "Record voice commentary during screen recording", "Allow Microphone permission when starting a recording with mic enabled", "Check Microphone permission status in AETHER", "Screen recording continues without microphone audio", 23),
        PermissionDescriptor("dnd", "Do Not Disturb access", "Toggle Do Not Disturb mode from the Gaming Swipe Panel", "Open Settings > Special app access > Do Not Disturb access and allow AETHER", "Return to AETHER and verify DND access", "DND quick toggle in Gaming Swipe Panel remains unavailable", 23),
        PermissionDescriptor("notification_listener", "Notification listener", "Optional notification-access capability check", "Open Settings > Special app access > Notification access and allow AETHER", "Return to AETHER and verify Notification access", "Notification listener features remain disabled", 21),
        PermissionDescriptor("shizuku", "Shizuku service", "Optional elevated shell commands when Shizuku is running", "Start Shizuku app and authorize AETHER when prompted", "Shizuku binder and permission show GRANTED", "Elevated shell optimizations remain unavailable", 24)
    )
}

object PermissionRegistry {
    private val descriptors = linkedMapOf<String, PermissionDescriptor>().apply {
        PermissionCatalog.entries.forEach { put(it.id, it) }
    }
    @Synchronized fun register(descriptor: PermissionDescriptor) { descriptors[descriptor.id] = descriptor }
    @Synchronized fun get(id: String): PermissionDescriptor? = descriptors[id]
    @Synchronized fun all(): List<PermissionDescriptor> = descriptors.values.toList()
}

class PermissionStateRepository {
    private val statuses = linkedMapOf<String, PermissionStatus>()
    @Synchronized fun update(status: PermissionStatus) { statuses[status.descriptor.id] = status }
    @Synchronized fun get(id: String): PermissionStatus? = statuses[id]
    @Synchronized fun snapshot(): List<PermissionStatus> = statuses.values.toList()
}

class PermissionRequestCoordinator {
    private val pendingIds = linkedSetOf<String>()
    @Synchronized fun beginRequest(id: String) { pendingIds.add(id) }
    @Synchronized fun completeOnResume(): Set<String> {
        val copy = pendingIds.toSet()
        pendingIds.clear()
        return copy
    }
    @Synchronized fun hasPending(): Boolean = pendingIds.isNotEmpty()
}

class PermissionManager(
    private val repository: PermissionStateRepository = PermissionStateRepository(),
    private val coordinator: PermissionRequestCoordinator = PermissionRequestCoordinator()
) {
    fun record(id: String, state: AccessState, nowMs: Long, detail: String? = null) {
        val descriptor = PermissionRegistry.get(id) ?: return
        repository.update(PermissionStatus(descriptor, state, nowMs, detail))
    }
    fun status(id: String): PermissionStatus? = repository.get(id)
    fun allStatuses(): List<PermissionStatus> = repository.snapshot()
    fun startSettingsFlow(id: String) = coordinator.beginRequest(id)
    fun onReturnFromSettings(): Set<String> = coordinator.completeOnResume()
}
