package peakride.android.access

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Optional PeakRide accessibility service.
 *
 * It only listens for window changes so PeakRide can know which app is in the foreground
 * (faster, more reliable game detection). It does not read screen content, type, tap or
 * inject input. Enabling it also makes the Permissions screen show Accessibility as granted.
 */
class PeakRideAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Ignore our own windows and system UI chrome so the value stays the real foreground app.
        if (pkg == packageName || pkg == "com.android.systemui") return
        foregroundPackage = pkg
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        connected = false
        foregroundPackage = null
        super.onDestroy()
    }

    companion object {
        @Volatile var connected: Boolean = false
            private set
        @Volatile var foregroundPackage: String? = null
            private set
    }
}
