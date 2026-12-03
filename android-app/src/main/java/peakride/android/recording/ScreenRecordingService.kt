package peakride.android.recording

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import peakride.android.session.SessionRecorder
import java.io.File
import java.io.FileOutputStream

class ScreenRecordingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var imageReader: ImageReader? = null
    private var currentOutputFile: File? = null
    private var startTimeMs = 0L
    private var isVideoActive = false

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isVideoActive) {
                val sec = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceAtLeast(0L)
                RecordingController.updateState(true, elapsedSec = sec)
                handler.postDelayed(this, 1000L)
            }
        }
    }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopRecordingInternal("Projection stopped by system")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, buildNotification("Preparing screen capture..."), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, buildNotification("Preparing screen capture..."))
        }

        when (intent?.action) {
            ACTION_STOP -> stopRecordingInternal(null)
            ACTION_START -> {
                val code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
                if (code == Activity.RESULT_OK && data != null) startVideo(code, data)
                else stopRecordingInternal("Missing projection consent")
            }
            ACTION_SCREENSHOT -> {
                val code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
                if (code == Activity.RESULT_OK && data != null) takeScreenshot(code, data)
                else stopRecordingInternal("Missing projection consent")
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startVideo(resultCode: Int, data: Intent) {
        if (isVideoActive) return
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mgr.getMediaProjection(resultCode, data)
        if (proj == null) {
            stopRecordingInternal("Failed to acquire MediaProjection")
            return
        }
        projection = proj
        proj.registerCallback(projectionCallback, handler)

        val dm = resources.displayMetrics
        val res = RecordingController.selectedResolution(this)
        val (w, h) = computeSize(dm.widthPixels, dm.heightPixels, res)
        val fps = RecordingController.selectedFps(this)
        val useMic = RecordingController.micEnabled(this) &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        val outFile = createOutputFile("AETHER_${System.currentTimeMillis()}.mp4", Environment.DIRECTORY_MOVIES)
        currentOutputFile = outFile

        runCatching {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            if (useMic) rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setOutputFile(outFile.absolutePath)
            rec.setVideoSize(w, h)
            rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (useMic) rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setVideoEncodingBitRate(if (h >= 1080) 10_000_000 else 6_000_000)
            rec.setVideoFrameRate(fps)
            rec.prepare()

            virtualDisplay = proj.createVirtualDisplay(
                "AETHER_Recording",
                w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                rec.surface, null, null
            )
            rec.start()
            recorder = rec
            isVideoActive = true
            startTimeMs = System.currentTimeMillis()
            SessionRecorder.markScreenRecordingUsed()
            RecordingController.updateState(true, 0L, outFile.absolutePath, null)
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID, buildNotification("Recording (${res.label} @ ${fps}fps)"))
            handler.post(timerRunnable)
        }.onFailure { err ->
            stopRecordingInternal("Recording error: ${err.message ?: err::class.java.simpleName}")
        }
    }

    private fun takeScreenshot(resultCode: Int, data: Intent) {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mgr.getMediaProjection(resultCode, data) ?: run {
            stopRecordingInternal("Failed to acquire MediaProjection")
            return
        }
        projection = proj
        proj.registerCallback(projectionCallback, handler)

        val dm = resources.displayMetrics
        val w = dm.widthPixels.coerceAtLeast(1)
        val h = dm.heightPixels.coerceAtLeast(1)
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = proj.createVirtualDisplay(
            "AETHER_Screenshot",
            w, h, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface, null, handler
        )
        handler.postDelayed({
            val image = runCatching { reader.acquireLatestImage() }.getOrNull()
            if (image != null) {
                runCatching {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * w
                    val bmp = Bitmap.createBitmap(w + rowPadding / pixelStride, h, Bitmap.Config.ARGB_8888)
                    bmp.copyPixelsFromBuffer(buffer)
                    val cropped = Bitmap.createBitmap(bmp, 0, 0, w, h)
                    val out = createOutputFile("AETHER_SHOT_${System.currentTimeMillis()}.png", Environment.DIRECTORY_PICTURES)
                    FileOutputStream(out).use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    publishToMediaStore(out, "image/png", MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                    RecordingController.updateState(false, 0L, out.absolutePath, null)
                }.onFailure { err ->
                    RecordingController.updateState(false, 0L, error = "Screenshot failed: ${err.message}")
                }
                image.close()
            } else {
                RecordingController.updateState(false, 0L, error = "No frame captured for screenshot")
            }
            cleanupProjection()
            stopSelf()
        }, 250L)
    }

    private fun stopRecordingInternal(error: String?) {
        handler.removeCallbacks(timerRunnable)
        val wasActive = isVideoActive
        isVideoActive = false
        runCatching { recorder?.stop() }
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        cleanupProjection()
        val file = currentOutputFile
        if (wasActive && file != null && file.exists() && file.length() > 0L) {
            publishToMediaStore(file, "video/mp4", MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        }
        RecordingController.updateState(false, 0L, file?.absolutePath, error)
        currentOutputFile = null
        stopSelf()
    }

    private fun cleanupProjection() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { projection?.unregisterCallback(projectionCallback) }
        runCatching { projection?.stop() }
        projection = null
    }

    private fun computeSize(screenW: Int, screenH: Int, res: RecordingResolution): Pair<Int, Int> {
        val landscape = screenW > screenH
        val targetShort = if (res.targetHeight <= 0) minOf(screenW, screenH) else minOf(res.targetHeight, minOf(screenW, screenH))
        val ratio = maxOf(screenW, screenH).toFloat() / minOf(screenW, screenH).coerceAtLeast(1)
        val longSide = ((targetShort * ratio).toInt() / 2) * 2
        val shortSide = (targetShort / 2) * 2
        return if (landscape) longSide to shortSide else shortSide to longSide
    }

    private fun createOutputFile(name: String, dirType: String): File {
        val base = getExternalFilesDir(dirType) ?: filesDir
        val dir = File(base, "AETHER").apply { mkdirs() }
        return File(dir, name)
    }

    private fun publishToMediaStore(file: File, mime: String, uri: android.net.Uri) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, if (mime.startsWith("video")) "Movies/AETHER" else "Pictures/AETHER")
            }
            contentResolver.insert(uri, values)?.let { targetUri ->
                contentResolver.openOutputStream(targetUri)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                }
            }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "AETHER Screen Recording", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, ScreenRecordingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("AETHER Capture")
            .setContentText(text)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacks(timerRunnable)
        cleanupProjection()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "peakride.android.recording.START"
        const val ACTION_STOP = "peakride.android.recording.STOP"
        const val ACTION_SCREENSHOT = "peakride.android.recording.SCREENSHOT"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "nexos_recording"
        private const val NOTIF_ID = 702
    }
}
