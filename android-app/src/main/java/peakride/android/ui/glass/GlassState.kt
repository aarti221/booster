package peakride.android.ui.glass

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Holds the live glass configuration for the process. Every change is written to
 * SharedPreferences immediately so the user's appearance survives a restart.
 */
class GlassController(context: Context) {
    private val appContext = context.applicationContext

    var config by mutableStateOf(GlassConfigStore.load(appContext))
        private set

    fun update(transform: (GlassConfig) -> GlassConfig) {
        val next = transform(config)
        config = next
        GlassConfigStore.save(appContext, next)
    }

    fun apply(preset: GlassPreset) {
        update { preset.config() }
    }

    fun reset() {
        val defaults = GlassConfig()
        config = defaults
        GlassConfigStore.save(appContext, defaults)
    }
}

val LocalGlassController = staticCompositionLocalOf<GlassController?> { null }

@Composable
fun PeakGlassProvider(controller: GlassController, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGlassConfig provides controller.config,
        LocalGlassController provides controller
    ) {
        GlassPerformanceHost(content)
    }
}
