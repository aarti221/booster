package peakride.android.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import peakride.android.settings.SettingsStore

enum class FloatingToolType(val title: String) {
    CALCULATOR("Calculator"),
    NOTES("Notes"),
    BROWSER("Mini Browser"),
    MUSIC("Music Controls"),
    CHAT("Chat Shortcuts")
}

/**
 * Manages native WindowManager floating utility windows with move, resize/maximize,
 * minimize, restore, edge snap, and persisted position.
 */
class FloatingToolsManager(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val openWindows = linkedMapOf<FloatingToolType, ToolWindow>()

    private data class ToolWindow(
        val root: LinearLayout,
        val body: LinearLayout,
        val params: WindowManager.LayoutParams,
        var minimized: Boolean = false,
        var maximized: Boolean = false,
        var savedW: Int = 580,
        var savedH: Int = 640
    )

    fun isOpen(type: FloatingToolType): Boolean = openWindows.containsKey(type)

    fun toggle(type: FloatingToolType) {
        if (openWindows.containsKey(type)) close(type) else open(type)
    }

    fun open(type: FloatingToolType) {
        if (openWindows.containsKey(type)) return
        val dm = context.resources.displayMetrics
        val defaultW = (dm.widthPixels * 0.72f).toInt().coerceIn(420, 760)
        val defaultH = (dm.heightPixels * 0.42f).toInt().coerceIn(380, 820)
        val savedX = SettingsStore.getString(context, "float.${type.name}.x", "40").toIntOrNull() ?: 40
        val savedY = SettingsStore.getString(context, "float.${type.name}.y", "160").toIntOrNull() ?: 160

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.argb(242, 11, 16, 26))
                setStroke(2, Color.argb(200, 61, 139, 255))
                cornerRadius = 22f
            }
            setPadding(12, 10, 12, 12)
        }

        val params = WindowManager.LayoutParams(
            defaultW,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 0)
        }

        val win = ToolWindow(root, body, params, savedW = defaultW, savedH = defaultH)
        val header = buildHeader(type, win)
        root.addView(header)
        populateBody(type, body)
        root.addView(body)

        runCatching {
            wm.addView(root, params)
            openWindows[type] = win
        }
    }

    fun close(type: FloatingToolType) {
        val win = openWindows.remove(type) ?: return
        runCatching { wm.removeView(win.root) }
    }

    fun closeAll() {
        openWindows.keys.toList().forEach { close(it) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildHeader(type: FloatingToolType, win: ToolWindow): LinearLayout {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(6, 4, 6, 6)
        }
        val title = TextView(context).apply {
            text = "⚡ ${type.title}"
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        bar.addView(title, LinearLayout.LayoutParams(0, -2, 1f))

        fun hdrBtn(label: String, onClick: () -> Unit): TextView = TextView(context).apply {
            text = label
            setTextColor(Color.rgb(160, 200, 255))
            textSize = 12f
            setPadding(12, 6, 12, 6)
            setOnClickListener { onClick() }
        }

        bar.addView(hdrBtn("—") {
            win.minimized = !win.minimized
            win.body.visibility = if (win.minimized) View.GONE else View.VISIBLE
            win.params.width = if (win.minimized) WindowManager.LayoutParams.WRAP_CONTENT else win.savedW
            runCatching { wm.updateViewLayout(win.root, win.params) }
        })
        bar.addView(hdrBtn("□") {
            val dm = context.resources.displayMetrics
            win.maximized = !win.maximized
            win.minimized = false
            win.body.visibility = View.VISIBLE
            if (win.maximized) {
                win.params.width = (dm.widthPixels * 0.94f).toInt()
                win.params.x = (dm.widthPixels * 0.03f).toInt()
            } else {
                win.params.width = win.savedW
            }
            runCatching { wm.updateViewLayout(win.root, win.params) }
        })
        bar.addView(hdrBtn("✕") { close(type) })

        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        title.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = ev.rawX; sy = ev.rawY; ox = win.params.x; oy = win.params.y; true
                }
                MotionEvent.ACTION_MOVE -> {
                    win.params.x = ox + (ev.rawX - sx).toInt()
                    win.params.y = oy + (ev.rawY - sy).toInt()
                    runCatching { wm.updateViewLayout(win.root, win.params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    // Edge snap when near left or right border
                    val dm = context.resources.displayMetrics
                    if (win.params.x < 32) win.params.x = 12
                    else if (win.params.x + win.root.width > dm.widthPixels - 32) {
                        win.params.x = (dm.widthPixels - win.root.width - 12).coerceAtLeast(12)
                    }
                    runCatching { wm.updateViewLayout(win.root, win.params) }
                    SettingsStore.setString(context, "float.${type.name}.x", win.params.x.toString())
                    SettingsStore.setString(context, "float.${type.name}.y", win.params.y.toString())
                    true
                }
                else -> false
            }
        }
        return bar
    }

    private fun populateBody(type: FloatingToolType, body: LinearLayout) {
        when (type) {
            FloatingToolType.CALCULATOR -> buildCalculator(body)
            FloatingToolType.NOTES -> buildNotes(body)
            FloatingToolType.BROWSER -> buildBrowser(body)
            FloatingToolType.MUSIC -> buildMusicControls(body)
            FloatingToolType.CHAT -> buildChatShortcuts(body)
        }
    }

    private fun buildCalculator(body: LinearLayout) {
        var expr = ""
        val display = TextView(context).apply {
            text = "0"
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.END
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.argb(180, 18, 26, 40))
        }
        body.addView(display, LinearLayout.LayoutParams(-1, -2))

        val keys = listOf(
            "7", "8", "9", "/",
            "4", "5", "6", "*",
            "1", "2", "3", "-",
            "C", "0", ".", "+",
            "⌫", "(", ")", "="
        )
        val grid = GridLayout(context).apply { columnCount = 4 }
        keys.forEach { k ->
            val btn = Button(context).apply {
                text = k
                setTextColor(Color.WHITE)
                setBackgroundColor(if (k == "=") Color.rgb(37, 99, 235) else Color.rgb(26, 36, 52))
                textSize = 13f
                setOnClickListener {
                    when (k) {
                        "C" -> { expr = ""; display.text = "0" }
                        "⌫" -> { expr = expr.dropLast(1); display.text = expr.ifEmpty { "0" } }
                        "=" -> {
                            val res = evaluateArithmetic(expr)
                            expr = res ?: ""
                            display.text = res ?: "Error"
                        }
                        else -> { expr += k; display.text = expr }
                    }
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(3, 3, 3, 3)
            }
            grid.addView(btn, lp)
        }
        body.addView(grid, LinearLayout.LayoutParams(-1, -2))
    }

    private fun evaluateArithmetic(raw: String): String? {
        if (raw.isBlank()) return null
        return runCatching {
            val tokens = Regex("\\d+(?:\\.\\d+)?|[+\\-*/()]").findAll(raw).map { it.value }.toList()
            var pos = 0
            var parseExprRef: () -> Double = { 0.0 }
            fun parseFactor(): Double {
                if (pos < tokens.size && tokens[pos] == "(") {
                    pos++
                    val v = parseExprRef()
                    if (pos < tokens.size && tokens[pos] == ")") pos++
                    return v
                }
                if (pos < tokens.size && tokens[pos] == "-") {
                    pos++
                    return -parseFactor()
                }
                return tokens[pos++].toDouble()
            }
            fun parseTerm(): Double {
                var v = parseFactor()
                while (pos < tokens.size && (tokens[pos] == "*" || tokens[pos] == "/")) {
                    val op = tokens[pos++]
                    val rhs = parseFactor()
                    v = if (op == "*") v * rhs else v / rhs
                }
                return v
            }
            parseExprRef = {
                var v = parseTerm()
                while (pos < tokens.size && (tokens[pos] == "+" || tokens[pos] == "-")) {
                    val op = tokens[pos++]
                    val rhs = parseTerm()
                    v = if (op == "+") v + rhs else v - rhs
                }
                v
            }
            val result = parseExprRef()
            if (result.isNaN() || result.isInfinite()) null
            else if (result == result.toLong().toDouble()) result.toLong().toString()
            else String.format(java.util.Locale.ROOT, "%.4f", result).trimEnd('0').trimEnd('.')
        }.getOrNull()
    }

    private fun buildNotes(body: LinearLayout) {
        val edit = EditText(context).apply {
            setText(SettingsStore.getString(context, "float.notes.text", ""))
            hint = "Write game notes, codes, or strategies..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 12f
            minLines = 5
            maxLines = 8
            gravity = Gravity.TOP or Gravity.START
            setBackgroundColor(Color.argb(180, 18, 26, 40))
            setPadding(12, 10, 12, 10)
        }
        val saveBtn = Button(context).apply {
            text = "SAVE NOTES"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(37, 99, 235))
            setOnClickListener {
                SettingsStore.setString(context, "float.notes.text", edit.text.toString())
            }
        }
        body.addView(edit, LinearLayout.LayoutParams(-1, -2))
        body.addView(saveBtn, LinearLayout.LayoutParams(-1, -2))
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildBrowser(body: LinearLayout) {
        val urlInput = EditText(context).apply {
            setText("https://duckduckgo.com")
            setTextColor(Color.WHITE)
            textSize = 11f
            setSingleLine(true)
            setBackgroundColor(Color.argb(180, 18, 26, 40))
            setPadding(10, 8, 10, 8)
        }
        val web = WebView(context).apply {
            settings.javaScriptEnabled = true
            webViewClient = WebViewClient()
            loadUrl("https://duckduckgo.com")
        }
        val controls = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        fun navBtn(label: String, fn: () -> Unit) = Button(context).apply {
            text = label; textSize = 11f; setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(26, 36, 52))
            setOnClickListener { fn() }
        }
        controls.addView(navBtn("◀") { if (web.canGoBack()) web.goBack() }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(navBtn("▶") { if (web.canGoForward()) web.goForward() }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(navBtn("↻") { web.reload() }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(navBtn("GO") {
            val raw = urlInput.text.toString().trim()
            val safeUrl = if (raw.startsWith("https://") || raw.startsWith("http://")) raw else "https://$raw"
            web.loadUrl(safeUrl)
        }, LinearLayout.LayoutParams(0, -2, 1.2f))

        body.addView(urlInput, LinearLayout.LayoutParams(-1, -2))
        body.addView(controls, LinearLayout.LayoutParams(-1, -2))
        body.addView(web, LinearLayout.LayoutParams(-1, 460))
    }

    private fun buildMusicControls(body: LinearLayout) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        fun sendMedia(code: Int) {
            val now = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
        }
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun mediaBtn(label: String, fn: () -> Unit) = Button(context).apply {
            text = label; setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(26, 36, 52)); setOnClickListener { fn() }
        }
        row.addView(mediaBtn("⏮") { sendMedia(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(mediaBtn("⏯") { sendMedia(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(mediaBtn("⏭") { sendMedia(KeyEvent.KEYCODE_MEDIA_NEXT) }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(mediaBtn("🔉") { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(mediaBtn("🔊") { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(row, LinearLayout.LayoutParams(-1, -2))
    }

    private fun buildChatShortcuts(body: LinearLayout) {
        val candidates = listOf(
            "com.discord" to "Discord",
            "com.whatsapp" to "WhatsApp",
            "org.telegram.messenger" to "Telegram",
            "com.facebook.orca" to "Messenger"
        )
        val scroll = ScrollView(context)
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        var foundAny = false
        candidates.forEach { (pkg, label) ->
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                foundAny = true
                val btn = Button(context).apply {
                    text = "Open $label"
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.rgb(26, 36, 52))
                    setOnClickListener {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(launch) }
                    }
                }
                list.addView(btn, LinearLayout.LayoutParams(-1, -2))
            }
        }
        if (!foundAny) {
            list.addView(TextView(context).apply {
                text = "No supported chat apps (Discord, WhatsApp, Telegram, Messenger) installed."
                setTextColor(Color.LTGRAY)
                textSize = 11f
                setPadding(10, 10, 10, 10)
            })
        }
        scroll.addView(list)
        body.addView(scroll, LinearLayout.LayoutParams(-1, -2))
    }
}
