package peakride.android.overlay

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.provider.Settings

/**
 * Opens other apps in a resizable floating (freeform) window using Android's public
 * ActivityOptions.setLaunchBounds. Whether the window really floats is decided by the system:
 * the device must have freeform windowing and the target app must be resizable. We detect what
 * we can and report honestly instead of claiming success.
 */
object FloatingWindows {
    enum class Support { READY, NEEDS_FREEFORM_SETTING, UNSUPPORTED }

    fun support(context: Context): Support {
        if (Build.VERSION.SDK_INT < 24) return Support.UNSUPPORTED
        val feature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        val forced = runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
        return if (feature || forced) Support.READY else Support.NEEDS_FREEFORM_SETTING
    }

    /** Launch [packageName] in a window about 60% of the screen. Returns a message for the user. */
    fun launch(context: Context, packageName: String): String {
        if (Build.VERSION.SDK_INT < 24) return "Floating windows need Android 7 or newer"
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return "This app has no launch screen"
        val dm = context.resources.displayMetrics
        val w = (dm.widthPixels * 0.6f).toInt()
        val h = (dm.heightPixels * 0.6f).toInt()
        val left = (dm.widthPixels - w) / 2
        val top = (dm.heightPixels - h) / 2
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        return try {
            val options = ActivityOptions.makeBasic().setLaunchBounds(Rect(left, top, left + w, top + h))
            context.startActivity(intent, options.toBundle())
            when (support(context)) {
                Support.READY -> "Opened. If it appears full screen, this app does not allow resizing."
                else -> "Requested. This phone has freeform windows off, so it may open full screen. " +
                    "Enable \"Freeform windows\" in Developer options and restart."
            }
        } catch (t: Throwable) {
            "Could not open a floating window: ${t.message ?: t.javaClass.simpleName}"
        }
    }
}
