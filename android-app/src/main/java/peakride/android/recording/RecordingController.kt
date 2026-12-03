package peakride.android.recording

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import peakride.android.settings.SettingsStore

enum class RecordingResolution(val label: String, val targetHeight: Int) {
    HD_720P("720p", 720),
    FHD_1080P("1080p", 1080),
    NATIVE("Native", 0)
}

enum class RecordingMode { VIDEO, SCREENSHOT }

object RecordingController {
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _lastOutputPath = MutableStateFlow<String?>(null)
    val lastOutputPath: StateFlow<String?> = _lastOutputPath.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun selectedResolution(context: Context): RecordingResolution {
        val name = SettingsStore.getString(context, "recording.resolution", RecordingResolution.HD_720P.name)
        return runCatching { RecordingResolution.valueOf(name) }.getOrDefault(RecordingResolution.HD_720P)
    }

    fun setResolution(context: Context, res: RecordingResolution) {
        SettingsStore.setString(context, "recording.resolution", res.name)
    }

    fun selectedFps(context: Context): Int =
        SettingsStore.getString(context, "recording.fps", "30").toIntOrNull()?.takeIf { it == 30 || it == 60 } ?: 30

    fun setFps(context: Context, fps: Int) {
        SettingsStore.setString(context, "recording.fps", if (fps == 60) "60" else "30")
    }

    fun micEnabled(context: Context): Boolean = SettingsStore.getBoolean(context, "recording.mic", false)
    fun setMicEnabled(context: Context, enabled: Boolean) = SettingsStore.setBoolean(context, "recording.mic", enabled)

    fun internalAudioEnabled(context: Context): Boolean = SettingsStore.getBoolean(context, "recording.internalAudio", false)
    fun setInternalAudioEnabled(context: Context, enabled: Boolean) = SettingsStore.setBoolean(context, "recording.internalAudio", enabled)

    fun requestStartRecording(context: Context) {
        if (_isRecording.value) return
        val intent = Intent(context, RecordingConsentActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(RecordingConsentActivity.EXTRA_MODE, RecordingMode.VIDEO.name)
        }
        context.startActivity(intent)
    }

    fun requestScreenshot(context: Context) {
        val intent = Intent(context, RecordingConsentActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(RecordingConsentActivity.EXTRA_MODE, RecordingMode.SCREENSHOT.name)
        }
        context.startActivity(intent)
    }

    fun stopRecording(context: Context) {
        context.startService(Intent(context, ScreenRecordingService::class.java).apply {
            action = ScreenRecordingService.ACTION_STOP
        })
    }

    internal fun updateState(recording: Boolean, elapsedSec: Long = 0L, output: String? = _lastOutputPath.value, error: String? = null) {
        _isRecording.value = recording
        _elapsedSeconds.value = elapsedSec
        _lastOutputPath.value = output
        _lastError.value = error
    }
}
