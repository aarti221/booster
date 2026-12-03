package peakride.android.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import peakride.android.ui.tokens.PeakTokens

private val Tokens = PeakTokens.Color

@Composable
fun PeakTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) {
            darkColorScheme(
                background = Tokens.BackgroundDark,
                surface = Tokens.SurfaceBright,
                onBackground = Tokens.TextPrimary,
                onSurface = Tokens.TextPrimary,
                primary = Tokens.AccentPrimary,
                onPrimary = Color(0xFF001218),
                secondary = Color(0xFF2A323E),
                onSecondary = Tokens.TextPrimary,
                surfaceVariant = Tokens.SurfaceGlass,
                error = Tokens.Danger,
                onError = Color(0xFFFFFFFF)
            )
        } else {
            lightColorScheme(
                background = Color(0xFFF5F7FA),
                surface = Color(0xFFFFFFFF),
                onBackground = Color(0xFF0B1018),
                onSurface = Color(0xFF0B1018),
                primary = Tokens.AccentPrimary,
                onPrimary = Color(0xFF001218),
                secondary = Color(0xFFD7DEE6),
                onSecondary = Color(0xFF0B1018),
                surfaceVariant = Color(0xFFE4E9EE),
                error = Tokens.Danger,
                onError = Color(0xFFFFFFFF)
            )
        },
        typography = Typography(),
        content = content
    )
}

/** Glass surface container. Border tint is applied through the surface colour to
 * keep this honest: no fake blur is claimed on platforms without a real blur API. */
@Composable
fun PeakGlassSurface(
    modifier: Modifier = Modifier,
    tint: Color = Tokens.SurfaceGlass,
    border: Color = Tokens.GlassBorder,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = tint,
        contentColor = Tokens.TextPrimary
    ) {
        content()
    }
}

/** Frosted light surface variant. */
@Composable
fun PeakFrostSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = Tokens.SurfaceGlassLight,
        contentColor = Tokens.TextPrimary
    ) {
        content()
    }
}
