package peakride.android.recording

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.core.content.ContextCompat

/**
 * Transparent consent-request trampoline so MediaProjection can be started from
 * either MainActivity or the Gaming Swipe Panel overlay with fresh user consent.
 */
class RecordingConsentActivity : Activity() {
    private var requestedMode = RecordingMode.VIDEO

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val modeName = intent.getStringExtra(EXTRA_MODE) ?: RecordingMode.VIDEO.name
        requestedMode = runCatching { RecordingMode.valueOf(modeName) }.getOrDefault(RecordingMode.VIDEO)
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mgr == null) {
            RecordingController.updateState(false, error = "MediaProjectionManager unavailable")
            finish()
            return
        }
        @Suppress("DEPRECATION")
        startActivityForResult(mgr.createScreenCaptureIntent(), REQ_CAPTURE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                val svcIntent = Intent(this, ScreenRecordingService::class.java).apply {
                    action = if (requestedMode == RecordingMode.SCREENSHOT) {
                        ScreenRecordingService.ACTION_SCREENSHOT
                    } else {
                        ScreenRecordingService.ACTION_START
                    }
                    putExtra(ScreenRecordingService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(ScreenRecordingService.EXTRA_RESULT_DATA, data)
                }
                ContextCompat.startForegroundService(this, svcIntent)
            } else {
                RecordingController.updateState(false, error = "Screen capture consent declined")
            }
            finish()
        }
    }

    companion object {
        const val EXTRA_MODE = "mode"
        private const val REQ_CAPTURE = 4102
    }
}
