package peakride.android.ui.screens.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.glass.GlassCard
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.GlassToggle
import peakride.android.ui.tokens.PeakTokens

/**
 * Shared glass setting modules.
 *
 * Every toggle is an individual module with a title, description, icon and live control, so no
 * settings screen can fall back to a stock single-line row. All persistence still happens in
 * the caller through [peakride.android.settings.rememberSetting].
 */
@Composable
fun GlassSettingToggle(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Tune,
    enabled: Boolean = true
) {
    GlassToggle(
        checked = checked,
        onCheckedChange = onCheckedChange,
        title = title,
        description = description,
        icon = icon,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    )
}

/** Informational module for behaviour that has no user-facing control yet. */
@Composable
fun GlassSettingNote(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.12f, cornerRadius = 16f)
    ) {
        if (title != null) {
            Text(
                text = title.uppercase(),
                color = PeakTokens.Color.TextMuted,
                fontSize = 9.sp,
                letterSpacing = 1.4.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        Text(
            text = text,
            color = PeakTokens.Color.TextSecondary,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }
}

/**
 * Honest disclosure for preference modules whose backend does not exist in this build.
 *
 * The switches on the screen below still persist (that part is real), but nothing reads them
 * yet, so claiming an effect would be a fake feature. This strip states exactly that.
 */
@Composable
fun GlassPreferenceNotice(
    text: String,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        spec = GlassSpec(depth = GlassDepth.FLAT, glow = 0.06f, cornerRadius = 14f),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Text(
            text = "SAVED ONLY",
            color = PeakTokens.Color.Warning,
            fontSize = 8.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = text,
            color = PeakTokens.Color.TextSecondary,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}
