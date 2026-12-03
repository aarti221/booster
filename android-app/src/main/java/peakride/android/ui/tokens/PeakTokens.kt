package peakride.android.ui.tokens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.font.FontWeight

/** Centralized design tokens. No hard-coded colors inside screens. */
object PeakTokens {
    /** Color */
    object Color {
        val BackgroundDark = Color(0xFF05070A) // near-black AMOLED
        val BackgroundDarkVariant = Color(0xFF0A0F18)
        val SurfaceGlass = Color(0x1AFFFFFF)
        val SurfaceGlassLight = Color(0x0DFFFFFF)
        val SurfaceBright = Color(0xFF171D26)
        val TextPrimary = Color(0xFFFFFFFF)
        val TextSecondary = Color(0xFF9AA5B1)
        val TextMuted = Color(0xFF5A6470)
        val AccentPrimary = Color(0xFF3D8BFF) // AETHER electric blue
        val AccentGlow = Color(0x223D8BFF)
        val EdgeGlow = Color(0x33FFFFFF)
        val GlassBorder = Color(0x2AFFFFFF)
        val ChartLine = Color(0xFF55D9F5)
        val ChartGlow = Color(0x223D8BFF)
        val Success = Color(0xFF2FD48C)
        val Warning = Color(0xFFFFC857)
        val Danger = Color(0xFFFF4D4F)
        val Neutral = Color(0xFF7F8C9D)
        val AccentSecondary = Color(0xFFB18CFF) // soft violet for system / advanced states
        val SurfaceGraphite = Color(0xFF141B27) // elevated glass surface
        val SurfaceDeep = Color(0xFF0A0E15) // recessed surface for idle states
        val DangerSoft = Color(0x26FF4D4F)
        val WarningSoft = Color(0x26FFC857)
        val SuccessSoft = Color(0x262FD48C)
    }

    /** Typography (custom geometric + monospace telemetry) */
    object Type {
        val Display = 32.sp
        val Headline = 24.sp
        val Title = 18.sp
        val Body = 16.sp
        val Caption = 12.sp
        val Mono = 14.sp
    }

    /** Spacing 4dp grid */
    object Spacing {
        val Xs = 4.dp
        val Sm = 8.dp
        val Md = 16.dp
        val Lg = 24.dp
        val Xl = 32.dp
        val Xxl = 48.dp
    }

    object Shape {
        val CornerSm = 8.dp
        val CornerMd = 12.dp
        val CornerLg = 16.dp
        val CornerFull = 9999.dp
    }

    object Motion {
        val FastMs = 150L
        val NormalMs = 280L
        val CinematicMs = 520L
    }
}
