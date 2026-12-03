package peakride.android.ui.glass

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Adaptive effect budget. The app measures its own real frame durations (FrameMetrics, which only
 * reports frames that were actually drawn, so a static screen costs nothing) and lowers the
 * effect ceiling when it drops frames. It raises the ceiling again slowly after a long stable run.
 * Every glass surface and the core orb resolve their quality against this ceiling, so weak
 * devices get a smooth app automatically and strong devices keep full effects.
 */
object GlassPerformance {
    /** Highest quality the device currently sustains. Read during composition. */
    var cap by mutableStateOf(EffectQuality.ULTRA)
        internal set

    /** User switch (Glass Lab / settings). When off, the cap stays at ULTRA. */
    var adaptiveEnabled by mutableStateOf(true)

    internal fun lower() {
        if (cap.ordinal > EffectQuality.LOW.ordinal) cap = EffectQuality.values()[cap.ordinal - 1]
    }

    internal fun raise() {
        if (cap.ordinal < EffectQuality.ULTRA.ordinal) cap = EffectQuality.values()[cap.ordinal + 1]
    }

    fun clamp(requested: EffectQuality): EffectQuality =
        if (!adaptiveEnabled || requested.ordinal <= cap.ordinal) requested else cap
}

/** One shared 0..1 animation clock for every glass sweep, so cost does not grow with card count. */
val LocalGlassPhase = staticCompositionLocalOf<State<Float>> { mutableStateOf(0f) }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Provides the shared clock and runs the frame monitor. Place once, above all screens. */
@Composable
fun GlassPerformanceHost(content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "glassClock")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "glassClockPhase"
    )
    val activity = LocalContext.current.findActivity()
    val appContext = LocalContext.current
    androidx.compose.runtime.SideEffect {
        GlassPerformance.adaptiveEnabled = runCatching {
            peakride.android.settings.SettingsStore.getBoolean(appContext, "ui.adaptive", true)
        }.getOrDefault(true)
    }
    DisposableEffect(activity) {
        if (activity == null || Build.VERSION.SDK_INT < 24) return@DisposableEffect onDispose { }
        val thread = HandlerThread("PeakFrameMetrics").apply { start() }
        val window: Window = activity.window
        val refresh = runCatching { activity.windowManager.defaultDisplay.refreshRate }.getOrDefault(60f)
        val budgetNs = (1_000_000_000.0 / refresh.coerceIn(30f, 144f)).toLong()
        var frames = 0
        var janky = 0
        var calmWindows = 0
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (!GlassPerformance.adaptiveEnabled) return@OnFrameMetricsAvailableListener
            // Ignore the first frame after a screen change; it is always slow.
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            frames++
            if (metrics.getMetric(FrameMetrics.TOTAL_DURATION) > budgetNs * 3 / 2) janky++
            if (frames >= 90) {
                val jankShare = janky.toFloat() / frames
                if (jankShare > 0.12f) {
                    calmWindows = 0
                    mainPost { GlassPerformance.lower() }
                } else if (jankShare < 0.02f) {
                    calmWindows++
                    if (calmWindows >= 6) { calmWindows = 0; mainPost { GlassPerformance.raise() } }
                } else calmWindows = 0
                frames = 0; janky = 0
            }
        }
        window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
        onDispose {
            runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            thread.quitSafely()
        }
    }
    CompositionLocalProvider(LocalGlassPhase provides phase, content = content)
}

private val mainHandler by lazy { Handler(android.os.Looper.getMainLooper()) }
private fun mainPost(block: () -> Unit) { mainHandler.post(block) }
