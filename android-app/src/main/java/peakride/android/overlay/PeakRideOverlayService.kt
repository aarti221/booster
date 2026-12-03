package peakride.android.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import peakride.android.settings.SettingsStore
import peakride.android.telemetry.LiveMetrics
import java.util.Locale

/** RedMagic-inspired floating Game Space HUD. All displayed metrics come from LiveMetrics. */
class PeakRideOverlayService : Service() {
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val telemetryThread = HandlerThread("PeakRideOverlayTelemetry").apply { start() }
    private val telemetryHandler = Handler(telemetryThread.looper)
    private var root: LinearLayout? = null
    private var panel: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var expanded = false
    private var metricsContainer: LinearLayout? = null
    @Volatile private var destroyed = false
    private var edge: EdgePanel? = null

    private val refresh = object : Runnable {
        override fun run() {
            telemetryHandler.post {
                val reading = runCatching { LiveMetrics.read(applicationContext) }.getOrNull()
                if (reading != null) handler.post {
                    if (!destroyed) {
                        LiveMetrics.publish(reading)
                        if (expanded) refreshMetrics()
                        edge?.refresh()
                    }
                }
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(701, notification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addOverlay()
        edge = EdgePanel(this, wm, handler).also { it.show() }
        handler.post(refresh)
        isRunning = true
    }

    override fun onDestroy() {
        destroyed = true
        edge?.destroy(); edge = null
        handler.removeCallbacksAndMessages(null)
        telemetryHandler.removeCallbacksAndMessages(null)
        telemetryThread.quitSafely()
        root?.let { runCatching { wm.removeView(it) } }
        root = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun addOverlay() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 10, 10, 10)
            background = panelBackground()
        }
        val handle = TextView(this).apply {
            text = "⚡  PEAKRIDE  ·  GAME SPACE"
            textSize = 11f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(12, 13, 12, 13)
            background = rounded(Color.argb(245, 17, 24, 35), 24f, Color.argb(230, 0, 220, 190))
        }
        container.addView(handle, LinearLayout.LayoutParams(-1, -2))
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(4, 10, 4, 2)
        }
        container.addView(panel)
        handle.setOnTouchListener(DragTouch { togglePanel() })
        root = container
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 16; y = 180 }
        params = p
        wm.addView(container, p)
    }

    private fun togglePanel() {
        expanded = !expanded
        panel?.visibility = if (expanded) View.VISIBLE else View.GONE
        if (expanded) buildPanel()
        root?.let { runCatching { wm.updateViewLayout(it, params) } }
    }

    private fun buildPanel() {
        val target = panel ?: return
        target.removeAllViews()
        metricsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        target.addView(metricsContainer)
        if (!SettingsStore.getBoolean(this, "overlay.overlay", true)) {
            metricsContainer?.addView(TextView(this).apply {
                text = "HUD metrics are disabled in PeakRide settings"
                setTextColor(Color.LTGRAY); textSize = 11f; setPadding(10, 12, 10, 12)
            })
        }
        addToggle(target, "FPS", "overlay.fps", true)
        addToggle(target, "Frame time", "overlay.frametime", true)
        addToggle(target, "CPU", "overlay.cpu", true)
        addToggle(target, "GPU", "overlay.gpu", true)
        addToggle(target, "RAM", "overlay.ram", true)
        addToggle(target, "Temperature", "overlay.temp", true)
        addToggle(target, "Refresh rate", "overlay.refresh", true)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        actions.addView(action("OPEN APP") {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            if (launch != null) { launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(launch) }
        }, LinearLayout.LayoutParams(0, 42, 1f))
        actions.addView(action("HIDE HUD") { stopSelf() }, LinearLayout.LayoutParams(0, 42, 1f))
        target.addView(actions)
        refreshMetrics()
    }

    private fun addToggle(parent: LinearLayout, label: String, key: String, default: Boolean) {
        val enabled = SettingsStore.getBoolean(this, key, default)
        val row = action("${if (enabled) "●" else "○"}  $label") {
            SettingsStore.setBoolean(this, key, !SettingsStore.getBoolean(this, key, default))
            buildPanel()
        }
        parent.addView(row, LinearLayout.LayoutParams(-1, 36))
    }

    private fun refreshMetrics() {
        val target = metricsContainer ?: return
        target.removeAllViews()
        val t = LiveMetrics.state.value
        val rows = listOf(
            Triple("FPS", t.fps?.let { String.format(Locale.US, "%.0f", it) }, "overlay.fps"),
            Triple("FRAME TIME", t.frameTimeMs?.let { String.format(Locale.US, "%.1f ms", it) }, "overlay.frametime"),
            Triple("CPU", t.cpuUtilPercent?.let { String.format(Locale.US, "%.0f%%", it) }, "overlay.cpu"),
            Triple("GPU", t.gpuUtilPercent?.let { String.format(Locale.US, "%.0f%%", it) }, "overlay.gpu"),
            Triple("RAM", t.ramUsedBytes?.let { String.format(Locale.US, "%.1f GB", it / 1e9) }, "overlay.ram"),
            Triple("TEMP", t.batteryTempC?.let { String.format(Locale.US, "%.1f°C", it) }, "overlay.temp"),
            Triple("CPU TEMP", t.cpuTempC?.let { String.format(Locale.US, "%.0f°C", it) }, "overlay.cputemp"),
            Triple("GPU TEMP", t.gpuTempC?.let { String.format(Locale.US, "%.0f°C", it) }, "overlay.gputemp"),
            Triple("CPU CLK", t.cpuFreqMhz?.let { String.format(Locale.US, "%.0f MHz", it) }, "overlay.cpuclk"),
            Triple("GPU CLK", t.gpuFreqMhz?.let { String.format(Locale.US, "%.0f MHz", it) }, "overlay.gpuclk"),
            Triple("REFRESH", t.refreshRateHz?.let { String.format(Locale.US, "%.0f Hz", it) }, "overlay.refresh")
        )
        // Platform thermal status 2+ means the system is already limiting performance.
        if ((t.thermalSeverity ?: 0) >= 2) {
            target.addView(TextView(this).apply {
                text = "⚠ THERMAL LIMITING"
                setTextColor(Color.WHITE)
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(12, 6, 12, 6)
                background = rounded(Color.argb(200, 190, 50, 50), 12f, Color.TRANSPARENT)
            }, LinearLayout.LayoutParams(-1, 34).apply { bottomMargin = 4 })
        }
        rows.forEach { (label, value, key) ->
            if (SettingsStore.getBoolean(this, "overlay.overlay", true) &&
                SettingsStore.getBoolean(this, key, true)) {
                target.addView(TextView(this).apply {
                    text = "$label     ${value ?: "—"}"
                    setTextColor(Color.WHITE)
                    textSize = 12f
                    setPadding(12, 6, 12, 6)
                    background = rounded(Color.argb(110, 30, 42, 58), 12f, Color.TRANSPARENT)
                }, LinearLayout.LayoutParams(-1, 34).apply { bottomMargin = 4 })
            }
        }
    }

    private fun action(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 10f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setPadding(8, 5, 8, 5)
        background = rounded(Color.argb(220, 28, 40, 54), 14f, Color.argb(90, 0, 220, 190))
        setOnClickListener { onClick() }
    }

    private fun panelBackground() = rounded(Color.argb(242, 7, 12, 20), 24f, Color.argb(210, 0, 220, 190))
    private fun rounded(fill: Int, radius: Float, stroke: Int) = GradientDrawable().apply {
        setColor(fill); cornerRadius = radius
        if (stroke != Color.TRANSPARENT) setStroke(2, stroke)
    }

    private fun notification(): Notification = if (Build.VERSION.SDK_INT >= 26) {
        Notification.Builder(this, "peakride_overlay")
            .setContentTitle("PeakRide Game Space")
            .setContentText("Floating gaming HUD is active")
            .setSmallIcon(android.R.drawable.ic_media_play).build()
    } else {
        Notification.Builder(this).setContentTitle("PeakRide Game Space")
            .setContentText("Gaming HUD active").setSmallIcon(android.R.drawable.ic_media_play).build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("peakride_overlay", "PeakRide Game Space", NotificationManager.IMPORTANCE_LOW))
    }

    private class DragTouch(private val onTap: () -> Unit) : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var moved = false
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            val wm = v.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            return when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    val lp = v.rootView.layoutParams as? WindowManager.LayoutParams
                    startX = lp?.x ?: 0; startY = lp?.y ?: 0
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > 8) moved = true
                    val lp = v.rootView.layoutParams as? WindowManager.LayoutParams
                    if (moved && lp != null) {
                        lp.x = startX - dx; lp.y = startY + dy
                        runCatching { wm.updateViewLayout(v.rootView, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved) onTap(); true }
                else -> true
            }
        }
    }

    companion object {
        @Volatile var isRunning: Boolean = false
            private set
    }
}
