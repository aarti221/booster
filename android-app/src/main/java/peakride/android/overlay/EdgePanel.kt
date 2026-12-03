package peakride.android.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import peakride.android.settings.SettingsStore
import peakride.android.shizuku.ShizukuManager
import peakride.android.telemetry.LiveMetrics
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Edge-swipe Game Space panel. A thin handle sits on a screen edge; a swipe inward (or a tap)
 * slides out a side drawer with boost controls, live stats, a shortcut to the full app and a list
 * of apps that can be opened in floating windows. Everything shown is real: boost results come
 * from ShizukuManager verification, stats from LiveMetrics, floating support from the system.
 */
class EdgePanel(private val service: Service, private val wm: WindowManager, private val ui: Handler) {
    private val ctx: Context = service
    private val density = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    private val io = Executors.newSingleThreadExecutor()
    private var handle: View? = null
    private var drawer: View? = null
    private var statsView: TextView? = null
    private var statusView: TextView? = null
    private var gameView: TextView? = null
    private var appsBox: LinearLayout? = null
    private var appsLoaded = false
    @Volatile private var destroyed = false

    private val onRight get() = SettingsStore.getString(ctx, "edge.side", "right") != "left"
    val isOpen get() = drawer != null

    fun show() {
        if (!SettingsStore.getBoolean(ctx, "edge.enabled", true) || handle != null) return
        val right = onRight
        val touch = FrameLayout(ctx)
        val pill = View(ctx).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(150, 0, 220, 190)); cornerRadius = dp(3).toFloat()
            }
        }
        touch.addView(pill, FrameLayout.LayoutParams(dp(4), dp(72),
            Gravity.CENTER_VERTICAL or (if (right) Gravity.END else Gravity.START)).apply {
            if (right) rightMargin = dp(2) else leftMargin = dp(2)
        })
        touch.setOnTouchListener(object : View.OnTouchListener {
            private var downX = 0f
            private var opened = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { downX = e.rawX; opened = false }
                    MotionEvent.ACTION_MOVE -> {
                        val inward = if (right) downX - e.rawX else e.rawX - downX
                        if (!opened && inward > dp(18)) { opened = true; open() }
                    }
                    MotionEvent.ACTION_UP -> if (!opened) open()
                }
                return true
            }
        })
        val params = WindowManager.LayoutParams(
            dp(26), dp(150), overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER_VERTICAL or (if (right) Gravity.END else Gravity.START) }
        runCatching { wm.addView(touch, params) }.onSuccess { handle = touch }
        // Ask the system not to treat our edge strip as the Back gesture.
        if (Build.VERSION.SDK_INT >= 29) touch.post {
            touch.systemGestureExclusionRects = listOf(Rect(0, 0, touch.width, touch.height))
        }
    }

    fun open() {
        if (drawer != null || destroyed) return
        val right = onRight
        val width = dp(292)
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable().apply {
                colors = intArrayOf(Color.argb(247, 14, 22, 34), Color.argb(247, 6, 10, 18))
                orientation = GradientDrawable.Orientation.TOP_BOTTOM
                val r = dp(22).toFloat()
                cornerRadii = if (right) floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r) else floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
                setStroke(dp(1), Color.argb(150, 0, 220, 190))
            }
        }
        val header = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(text("PEAKRIDE · GAME SPACE", 12f, Color.WHITE, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(button("✕") { close() }, LinearLayout.LayoutParams(dp(36), dp(32)))
        column.addView(header)
        gameView = text("", 11f, Color.argb(255, 120, 220, 255)).also { column.addView(it, lp(top = 6)) }
        statsView = text("", 12f, Color.WHITE).also { column.addView(it, lp(top = 4)) }

        val row1 = LinearLayout(ctx)
        row1.addView(button("⚡ BOOST") { boost() }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { rightMargin = dp(6) })
        row1.addView(button("RESTORE") { restore() }, LinearLayout.LayoutParams(0, dp(40), 1f))
        column.addView(row1, lp(top = 10))
        val row2 = LinearLayout(ctx)
        row2.addView(button("OPEN APP") { openFullApp(false) }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { rightMargin = dp(6) })
        row2.addView(button("FLOAT APP") { openFullApp(true) }, LinearLayout.LayoutParams(0, dp(40), 1f))
        column.addView(row2, lp(top = 6))
        statusView = text("", 10f, Color.LTGRAY).also { column.addView(it, lp(top = 8)) }

        column.addView(text("FLOAT AN APP OVER THE GAME", 9f, Color.argb(255, 140, 150, 165), bold = true), lp(top = 12))
        appsBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        column.addView(ScrollView(ctx).apply { addView(appsBox) }, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(4) })

        val params = WindowManager.LayoutParams(
            width, WindowManager.LayoutParams.MATCH_PARENT, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = (if (right) Gravity.END else Gravity.START) or Gravity.TOP }
        column.setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) { close(); true } else false }
        column.translationX = if (right) width.toFloat() else -width.toFloat()
        if (runCatching { wm.addView(column, params) }.isFailure) return
        drawer = column
        column.animate().translationX(0f).setDuration(180).setInterpolator(DecelerateInterpolator()).start()
        refresh()
        loadApps()
    }

    fun close() {
        val v = drawer ?: return
        drawer = null
        val off = if (onRight) v.width.toFloat() else -v.width.toFloat()
        v.animate().translationX(off).setDuration(150).withEndAction { runCatching { wm.removeView(v) } }.start()
    }

    /** Called by the service every second while the drawer is open. */
    fun refresh() {
        if (drawer == null) return
        val t = LiveMetrics.state.value
        val game = LiveMetrics.gameState.value
        gameView?.text = game?.name?.let { "Game: $it" } ?: "No game detected"
        fun f(v: Double?, fmt: String) = v?.let { String.format(Locale.US, fmt, it) } ?: "—"
        statsView?.text = "FPS ${f(t.fps, "%.0f")}   CPU ${f(t.cpuUtilPercent, "%.0f%%")}   GPU ${f(t.gpuUtilPercent, "%.0f%%")}   ${f(t.batteryTempC, "%.1f°C")}"
    }

    private fun boost() {
        val pkg = LiveMetrics.gameState.value?.packageOrExecutable
        if (pkg == null) { status("Open a game first so PeakRide knows which one to boost"); return }
        if (!ShizukuManager.shellReady) { status("Shizuku shell is not connected"); return }
        status("Applying…")
        io.execute { val r = runCatching { ShizukuManager.applyAndVerifyBoost(pkg) }.getOrElse { "Boost failed: ${it.message}" }; ui.post { status(r) } }
    }

    private fun restore() {
        val pkg = LiveMetrics.gameState.value?.packageOrExecutable
        if (pkg == null || !ShizukuManager.shellReady) { status("Needs a detected game and Shizuku"); return }
        io.execute {
            val a = ShizukuManager.applyPerformanceOperation("gamemode.standard", pkg)
            val b = ShizukuManager.applyPerformanceOperation("standby.working", pkg)
            ui.post { status(if (a?.ok == true && b?.ok == true) "Standard mode restored" else "Some restore steps were unavailable") }
        }
    }

    private fun openFullApp(floating: Boolean) {
        close()
        if (floating) { ui.post { status(FloatingWindows.launch(ctx, ctx.packageName)) }; return }
        ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(it)
        }
    }

    private fun loadApps() {
        if (appsLoaded) { return }
        appsLoaded = true
        io.execute {
            val pm = ctx.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val list = runCatching {
                pm.queryIntentActivities(launcher, 0)
                    .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                    .filter { it.first != ctx.packageName }
                    .distinctBy { it.first }
                    .sortedBy { it.second.lowercase() }
            }.getOrDefault(emptyList())
            ui.post {
                if (destroyed) return@post
                val box = appsBox ?: return@post
                if (list.isEmpty()) box.addView(text("No apps listed. Check Android app visibility.", 10f, Color.LTGRAY))
                list.forEach { (pkg, label) ->
                    box.addView(button(label) { status(FloatingWindows.launch(ctx, pkg)) }, LinearLayout.LayoutParams(-1, dp(36)).apply { bottomMargin = dp(4) })
                }
            }
        }
    }

    fun destroy() {
        destroyed = true
        io.shutdownNow()
        handle?.let { runCatching { wm.removeView(it) } }; handle = null
        drawer?.let { runCatching { wm.removeView(it) } }; drawer = null
    }

    private fun status(msg: String) { statusView?.text = msg }
    private fun lp(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun overlayType() = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(ctx).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    private fun button(label: String, onClick: () -> Unit) = TextView(ctx).apply {
        text = label; textSize = 11f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        setPadding(dp(8), 0, dp(8), 0)
        background = GradientDrawable().apply {
            setColor(Color.argb(220, 28, 40, 54)); cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.argb(100, 0, 220, 190))
        }
        setOnClickListener { onClick() }
    }
}
