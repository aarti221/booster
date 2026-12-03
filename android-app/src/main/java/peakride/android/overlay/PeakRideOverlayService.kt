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
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import peakride.android.automation.AndroidAutomationCoordinator
import peakride.android.engine.RamCleaner
import peakride.android.input.InputCoordinator
import peakride.android.recording.RecordingController
import peakride.android.session.AndroidSessionManager
import peakride.android.settings.SettingsStore
import peakride.android.telemetry.LiveMetrics
import peakride.android.telemetry.NetworkProbe
import java.util.Locale

private enum class PanelCategory(val label: String) {
    PERFORMANCE("Perf"),
    MONITORING("HUD"),
    KEYMAPPER("Keys"),
    NETWORK("Net"),
    TOOLS("Tools"),
    RECORDING("Rec"),
    CONVENIENCE("Quick"),
    AUTOMATION("Auto")
}

/**
 * AETHER Gaming Swipe Panel & Live HUD.
 * Supports left/right edge docking, inward/outward swipe gestures, compact/expanded layouts,
 * configurable opacity/size/refresh rate, and all 8 gaming categories connected to real services.
 */
class PeakRideOverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var floatingTools: FloatingToolsManager
    private val handler = Handler(Looper.getMainLooper())
    private val telemetryThread = HandlerThread("AETHEROverlayTelemetry").apply { start() }
    private val telemetryHandler = Handler(telemetryThread.looper)

    private var root: LinearLayout? = null
    private var handleView: TextView? = null
    private var compactStrip: TextView? = null
    private var panel: LinearLayout? = null
    private var categoryContent: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var expanded = false
    private var compactHudEnabled = false
    private var activeCategory = PanelCategory.MONITORING
    @Volatile private var destroyed = false

    private val refresh = object : Runnable {
        override fun run() {
            telemetryHandler.post {
                val reading = runCatching { LiveMetrics.read(applicationContext) }.getOrNull()
                if (reading != null) {
                    handler.post {
                        if (!destroyed) {
                            LiveMetrics.publish(reading)
                            if (compactHudEnabled && !expanded) updateCompactStrip()
                            if (expanded && activeCategory == PanelCategory.MONITORING) {
                                refreshCategoryContent()
                            }
                        }
                    }
                }
            }
            val intervalMs = SettingsStore.getString(this@PeakRideOverlayService, "overlay.refreshMs", "1000")
                .toLongOrNull()?.coerceIn(500L, 5000L) ?: 1000L
            handler.postDelayed(this, intervalMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(701, notification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        floatingTools = FloatingToolsManager(this)
        compactHudEnabled = SettingsStore.getBoolean(this, "overlay.compactHud", false)
        addOverlay()
        handler.post(refresh)
        isRunning = true
    }

    override fun onDestroy() {
        destroyed = true
        handler.removeCallbacksAndMessages(null)
        telemetryHandler.removeCallbacksAndMessages(null)
        telemetryThread.quitSafely()
        runCatching { floatingTools.closeAll() }
        root?.let { runCatching { wm.removeView(it) } }
        root = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun isRightEdge(): Boolean =
        SettingsStore.getString(this, "overlay.panelEdge", "RIGHT") != "LEFT"

    private fun panelOpacity(): Float =
        SettingsStore.getString(this, "overlay.opacity", "0.92").toFloatOrNull()?.coerceIn(0.25f, 1f) ?: 0.92f

    private fun textScale(): Float =
        SettingsStore.getString(this, "overlay.textScale", "1.0").toFloatOrNull()?.coerceIn(0.8f, 1.4f) ?: 1.0f

    private fun handleSizeScale(): Float =
        SettingsStore.getString(this, "overlay.handleSize", "1.0").toFloatOrNull()?.coerceIn(0.75f, 1.5f) ?: 1.0f

    private fun gestureThresholdPx(): Float =
        SettingsStore.getString(this, "overlay.swipeSensitivity", "72").toFloatOrNull()?.coerceIn(36f, 140f) ?: 72f

    private fun addOverlay() {
        val alpha = (panelOpacity() * 245).toInt().coerceIn(60, 250)
        val hScale = handleSizeScale()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 10, 10, 10)
            background = panelBackground(alpha)
        }

        val handle = TextView(this).apply {
            text = "⚡ AETHER"
            textSize = 11f * hScale
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding((14 * hScale).toInt(), (11 * hScale).toInt(), (14 * hScale).toInt(), (11 * hScale).toInt())
            background = rounded(Color.argb(alpha, 17, 24, 35), 22f, Color.argb(230, 61, 139, 255))
        }
        handleView = handle
        container.addView(handle, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = if (isRightEdge()) Gravity.END else Gravity.START
        })

        val strip = TextView(this).apply {
            textSize = 10f * textScale()
            setTextColor(Color.rgb(200, 230, 255))
            setPadding(10, 6, 10, 6)
            visibility = if (compactHudEnabled) View.VISIBLE else View.GONE
            background = rounded(Color.argb((alpha * 0.85f).toInt(), 10, 16, 28), 14f, Color.argb(120, 0, 220, 190))
        }
        compactStrip = strip
        container.addView(strip, LinearLayout.LayoutParams(-2, -2).apply { topMargin = 4 })

        val expandedPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(4, 8, 4, 4)
        }
        panel = expandedPanel
        container.addView(expandedPanel, LinearLayout.LayoutParams(620, -2))

        handle.setOnTouchListener(DragTouch(
            isRightEdge = { isRightEdge() },
            swipeThresholdPx = { gestureThresholdPx() },
            onTap = {
                togglePanel()
                haptic(handle, android.view.HapticFeedbackConstants.CONTEXT_CLICK)
            },
            onSwipeIn = {
                if (!expanded) {
                    togglePanel()
                    haptic(handle, android.view.HapticFeedbackConstants.GESTURE_START)
                }
            },
            onSwipeOut = {
                if (expanded) {
                    togglePanel()
                    haptic(handle, android.view.HapticFeedbackConstants.GESTURE_END)
                }
            }
        ))

        root = container
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (isRightEdge()) Gravity.END else Gravity.START)
            x = 12
            y = 180
        }
        params = p
        wm.addView(container, p)
    }

    private fun haptic(view: View, constant: Int) {
        if (SettingsStore.getBoolean(this, "overlay.haptic", true)) {
            runCatching { view.performHapticFeedback(constant) }
        }
    }

    private fun togglePanel() {
        expanded = !expanded
        panel?.visibility = if (expanded) View.VISIBLE else View.GONE
        compactStrip?.visibility = if (!expanded && compactHudEnabled) View.VISIBLE else View.GONE
        if (expanded) buildPanel()
        root?.let { runCatching { wm.updateViewLayout(it, params) } }
    }

    private fun buildPanel() {
        val target = panel ?: return
        target.removeAllViews()

        val activeGame = AndroidSessionManager.activeGamePackage.value
        val header = TextView(this).apply {
            text = if (activeGame != null) "Session: $activeGame (${AndroidSessionManager.activeProfileName.value ?: "Default"})"
            else "AETHER Gaming Panel · Idle"
            textSize = 10f * textScale()
            setTextColor(Color.rgb(125, 211, 252))
            setPadding(6, 2, 6, 6)
        }
        target.addView(header)

        val tabsScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val tabsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        PanelCategory.values().forEach { cat ->
            val selected = cat == activeCategory
            val tab = TextView(this).apply {
                text = cat.label
                textSize = 10f * textScale()
                setTextColor(if (selected) Color.WHITE else Color.rgb(160, 175, 195))
                setPadding(16, 10, 16, 10)
                background = rounded(
                    if (selected) Color.rgb(37, 99, 235) else Color.argb(180, 22, 32, 48),
                    14f,
                    if (selected) Color.rgb(96, 165, 250) else Color.TRANSPARENT
                )
                setOnClickListener {
                    activeCategory = cat
                    buildPanel()
                }
            }
            tabsRow.addView(tab, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = 6 })
        }
        tabsScroll.addView(tabsRow)
        target.addView(tabsScroll, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        categoryContent = content
        scroll.addView(content)
        target.addView(scroll, LinearLayout.LayoutParams(-1, 460))

        refreshCategoryContent()

        val footer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        footer.addView(action("OPEN APP") {
            packageManager.getLaunchIntentForPackage(packageName)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(it)
            }
        }, LinearLayout.LayoutParams(0, 64, 1f).apply { rightMargin = 6 })
        footer.addView(action("CLOSE PANEL") { togglePanel() }, LinearLayout.LayoutParams(0, 64, 1f).apply { rightMargin = 6 })
        footer.addView(action("HIDE HUD") { stopSelf() }, LinearLayout.LayoutParams(0, 64, 1f))
        target.addView(footer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
    }

    private fun refreshCategoryContent() {
        val box = categoryContent ?: return
        box.removeAllViews()
        when (activeCategory) {
            PanelCategory.PERFORMANCE -> renderPerformance(box)
            PanelCategory.MONITORING -> renderMonitoring(box)
            PanelCategory.KEYMAPPER -> renderKeymapper(box)
            PanelCategory.NETWORK -> renderNetwork(box)
            PanelCategory.TOOLS -> renderTools(box)
            PanelCategory.RECORDING -> renderRecording(box)
            PanelCategory.CONVENIENCE -> renderConvenience(box)
            PanelCategory.AUTOMATION -> renderAutomation(box)
        }
    }

    private fun renderPerformance(box: LinearLayout) {
        addInfo(box, "Session State: ${AndroidSessionManager.state.value.name}")
        val autoClean = SettingsStore.getBoolean(this, "memory.autoClean", false)
        addToggle(box, "Auto-Clean Background RAM", "memory.autoClean", autoClean)
        box.addView(action("CLEAN BACKGROUND APPS NOW") {
            val pkg = AndroidSessionManager.activeGamePackage.value ?: packageName
            RamCleaner.maybeAutoClean(this, pkg)
            refreshCategoryContent()
        }, LinearLayout.LayoutParams(-1, 64).apply { bottomMargin = 6 })
        addInfo(box, "Thermal Limiting: ${if ((LiveMetrics.state.value.thermalSeverity ?: 0) >= 2) "ACTIVE" else "None"}")
    }

    private fun renderMonitoring(box: LinearLayout) {
        val t = LiveMetrics.state.value
        val scale = textScale()
        val rows = listOf(
            Triple("FPS", t.fps?.let { String.format(Locale.US, "%.0f", it) }, "overlay.fps"),
            Triple("FRAME TIME", t.frameTimeMs?.let { String.format(Locale.US, "%.1f ms", it) }, "overlay.frametime"),
            Triple("CPU", t.cpuUtilPercent?.let { String.format(Locale.US, "%.0f%%", it) }, "overlay.cpu"),
            Triple("GPU", t.gpuUtilPercent?.let { String.format(Locale.US, "%.0f%%", it) }, "overlay.gpu"),
            Triple("RAM", t.ramUsedBytes?.let { String.format(Locale.US, "%.1f GB", it / 1e9) }, "overlay.ram"),
            Triple("TEMP", (t.batteryTempC ?: t.cpuTempC)?.let { String.format(Locale.US, "%.1f°C", it) }, "overlay.temp"),
            Triple("REFRESH", t.refreshRateHz?.let { String.format(Locale.US, "%.0f Hz", it) }, "overlay.refresh")
        )
        rows.forEach { (label, value, key) ->
            if (SettingsStore.getBoolean(this, "overlay.overlay", true) && SettingsStore.getBoolean(this, key, true)) {
                box.addView(TextView(this).apply {
                    text = "$label    ${value ?: "Unavailable"}"
                    setTextColor(Color.WHITE)
                    textSize = 11f * scale
                    setPadding(12, 8, 12, 8)
                    background = rounded(Color.argb(120, 30, 42, 58), 12f, Color.TRANSPARENT)
                }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 4 })
            }
        }
        val compactRow = action("${if (compactHudEnabled) "●" else "○"} Compact HUD Strip") {
            compactHudEnabled = !compactHudEnabled
            SettingsStore.setBoolean(this, "overlay.compactHud", compactHudEnabled)
            refreshCategoryContent()
        }
        box.addView(compactRow, LinearLayout.LayoutParams(-1, 60).apply { topMargin = 4; bottomMargin = 4 })

        val curRate = SettingsStore.getString(this, "overlay.refreshMs", "1000")
        box.addView(action("Refresh Rate: ${curRate}ms (Tap to cycle)") {
            val next = when (curRate) { "500" -> "1000"; "1000" -> "2000"; else -> "500" }
            SettingsStore.setString(this, "overlay.refreshMs", next)
            refreshCategoryContent()
        }, LinearLayout.LayoutParams(-1, 60))
    }

    private fun renderKeymapper(box: LinearLayout) {
        val enabled = SettingsStore.getBoolean(this, "keymapper.enabled", false)
        addToggle(box, "Keymapper Runtime", "keymapper.enabled", enabled)
        addInfo(box, "Backend: ${InputCoordinator.activeBackendId.value} (${InputCoordinator.backendCapability.value.state.name})")
        addInfo(box, "Connected Devices: ${InputCoordinator.connectedCount.value} · Held: ${InputCoordinator.heldControls.value.size}")
        box.addView(action("EMERGENCY RELEASE ALL INPUTS") {
            InputCoordinator.emergencyReleaseAll()
            refreshCategoryContent()
        }, LinearLayout.LayoutParams(-1, 64).apply { bottomMargin = 6 })
    }

    private fun renderNetwork(box: LinearLayout) {
        val t = LiveMetrics.state.value
        addInfo(box, "Ping: ${t.pingMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "Unavailable"}")
        addInfo(box, "Jitter: ${t.jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "Unavailable"}")
        addInfo(box, "Packet Loss: ${t.packetLossPercent?.let { String.format(Locale.US, "%.0f%%", it) } ?: "Unavailable"}")
        box.addView(action("RUN PROBE NOW") {
            telemetryHandler.post {
                NetworkProbe.sample()
                handler.post { if (!destroyed) refreshCategoryContent() }
            }
        }, LinearLayout.LayoutParams(-1, 64))
    }

    private fun renderTools(box: LinearLayout) {
        FloatingToolType.values().forEach { tool ->
            val open = floatingTools.isOpen(tool)
            box.addView(action("${if (open) "● Close" else "○ Open"} ${tool.title}") {
                floatingTools.toggle(tool)
                refreshCategoryContent()
            }, LinearLayout.LayoutParams(-1, 60).apply { bottomMargin = 4 })
        }
    }

    private fun renderRecording(box: LinearLayout) {
        val rec = RecordingController.isRecording.value
        val sec = RecordingController.elapsedSeconds.value
        addInfo(box, if (rec) "Recording active: ${sec}s" else "Recorder idle")
        RecordingController.lastError.value?.let { addInfo(box, "Status: $it") }
        box.addView(action("TAKE SCREENSHOT") {
            RecordingController.requestScreenshot(this)
        }, LinearLayout.LayoutParams(-1, 64).apply { bottomMargin = 6 })
        box.addView(action(if (rec) "STOP RECORDING (${sec}s)" else "START SCREEN RECORDING") {
            if (rec) RecordingController.stopRecording(this) else RecordingController.requestStartRecording(this)
        }, LinearLayout.LayoutParams(-1, 64).apply { bottomMargin = 6 })
        val mic = RecordingController.micEnabled(this)
        box.addView(action("${if (mic) "●" else "○"} Microphone Audio") {
            RecordingController.setMicEnabled(this, !mic)
            refreshCategoryContent()
        }, LinearLayout.LayoutParams(-1, 60))
    }

    private fun renderConvenience(box: LinearLayout) {
        val edge = SettingsStore.getString(this, "overlay.panelEdge", "RIGHT")
        box.addView(action("Dock Edge: $edge (Tap to switch)") {
            val next = if (edge == "RIGHT") "LEFT" else "RIGHT"
            SettingsStore.setString(this, "overlay.panelEdge", next)
            params?.let { p ->
                p.gravity = Gravity.TOP or (if (next == "RIGHT") Gravity.END else Gravity.START)
                root?.let { r -> runCatching { wm.updateViewLayout(r, p) } }
            }
            refreshCategoryContent()
        }, LinearLayout.LayoutParams(-1, 60).apply { bottomMargin = 6 })

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dndGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && nm.isNotificationPolicyAccessGranted
        if (dndGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val isDnd = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            box.addView(action("${if (isDnd) "●" else "○"} Do Not Disturb") {
                nm.setInterruptionFilter(
                    if (isDnd) NotificationManager.INTERRUPTION_FILTER_ALL
                    else NotificationManager.INTERRUPTION_FILTER_PRIORITY
                )
                refreshCategoryContent()
            }, LinearLayout.LayoutParams(-1, 60))
        } else {
            addInfo(box, "Do Not Disturb: Grant DND access in AETHER Permissions to toggle here")
        }
    }

    private fun renderAutomation(box: LinearLayout) {
        val enabled = SettingsStore.getBoolean(this, "automation.enabled", true)
        addToggle(box, "Automation Engine", "automation.enabled", enabled)
        val rules = AndroidAutomationCoordinator.ensureLoaded(this).all()
        addInfo(box, "Active Rules: ${rules.count { it.enabled }} / ${rules.size}")
        val recent = AndroidAutomationCoordinator.history.value.firstOrNull()
        if (recent != null) addInfo(box, "Last: ${recent.trigger.name} -> ${recent.action.name}")
    }

    private fun updateCompactStrip() {
        val t = LiveMetrics.state.value
        val cpu = t.cpuUtilPercent?.let { "${it.toInt()}%" } ?: "—"
        val temp = (t.batteryTempC ?: t.cpuTempC)?.let { String.format(Locale.US, "%.0f°C", it) } ?: "—"
        val ping = t.pingMs?.let { "${it.toInt()}ms" } ?: "—"
        compactStrip?.text = "CPU $cpu · $temp · $ping"
    }

    private fun addInfo(parent: LinearLayout, textValue: String) {
        parent.addView(TextView(this).apply {
            text = textValue
            textSize = 10.5f * textScale()
            setTextColor(Color.rgb(203, 213, 225))
            setPadding(8, 6, 8, 6)
        }, LinearLayout.LayoutParams(-1, -2))
    }

    private fun addToggle(parent: LinearLayout, label: String, key: String, default: Boolean) {
        val enabled = SettingsStore.getBoolean(this, key, default)
        val row = action("${if (enabled) "●" else "○"}  $label") {
            SettingsStore.setBoolean(this, key, !SettingsStore.getBoolean(this, key, default))
            refreshCategoryContent()
        }
        parent.addView(row, LinearLayout.LayoutParams(-1, 60).apply { bottomMargin = 4 })
    }

    private fun action(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 10f * textScale()
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setPadding(10, 8, 10, 8)
        background = rounded(Color.argb(220, 28, 40, 54), 14f, Color.argb(90, 0, 220, 190))
        setOnClickListener { onClick() }
    }

    private fun panelBackground(alpha: Int = 242) = rounded(Color.argb(alpha, 7, 12, 20), 24f, Color.argb(210, 0, 220, 190))
    private fun rounded(fill: Int, radius: Float, stroke: Int) = GradientDrawable().apply {
        setColor(fill); cornerRadius = radius
        if (stroke != Color.TRANSPARENT) setStroke(2, stroke)
    }

    private fun notification(): Notification = if (Build.VERSION.SDK_INT >= 26) {
        Notification.Builder(this, "peakride_overlay")
            .setContentTitle("AETHER Game Space")
            .setContentText("Floating gaming panel is active")
            .setSmallIcon(android.R.drawable.ic_media_play).build()
    } else {
        @Suppress("DEPRECATION")
        Notification.Builder(this).setContentTitle("AETHER Game Space")
            .setContentText("Gaming panel active").setSmallIcon(android.R.drawable.ic_media_play).build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("peakride_overlay", "AETHER Game Space", NotificationManager.IMPORTANCE_LOW))
    }

    private class DragTouch(
        private val isRightEdge: () -> Boolean,
        private val swipeThresholdPx: () -> Float,
        private val onTap: () -> Unit,
        private val onSwipeIn: () -> Unit,
        private val onSwipeOut: () -> Unit
    ) : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var moved = false
        private var horizontalGesture = false

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            val wm = v.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            return when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    val lp = v.rootView.layoutParams as? WindowManager.LayoutParams
                    startX = lp?.x ?: 0; startY = lp?.y ?: 0
                    moved = false; horizontalGesture = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > 10) moved = true
                    if (kotlin.math.abs(dx) > 36 && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.2f) {
                        horizontalGesture = true
                    }
                    val lp = v.rootView.layoutParams as? WindowManager.LayoutParams
                    if (moved && !horizontalGesture && lp != null) {
                        lp.x = if (isRightEdge()) startX - dx.toInt() else startX + dx.toInt()
                        lp.y = startY + dy.toInt()
                        runCatching { wm.updateViewLayout(v.rootView, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = e.rawX - downX
                    val threshold = swipeThresholdPx()
                    if (horizontalGesture && kotlin.math.abs(dx) >= threshold) {
                        val swipedIn = if (isRightEdge()) dx < 0 else dx > 0
                        if (swipedIn) onSwipeIn() else onSwipeOut()
                    } else if (!moved) onTap()
                    true
                }
                else -> true
            }
        }
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set
    }
}
