package peakride.android.overlay

import peakride.core.entitlement.FeatureId
import peakride.core.entitlement.EntitlementManager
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lightweight gaming overlay. Minimal perf impact; auto-reduces under load. */
class GamingOverlay(private val entitlements: EntitlementManager) {
    val isEnabled = false // OFF by default; user enables
    val metrics = listOf("FPS", "Frame Time", "CPU", "GPU", "RAM", "Temp", "Battery", "Ping", "Refresh")
    var position = "Top-right" // Top-left / Top-right / Bottom-left / Bottom-right / Custom
    var opacity = 0.85f
    var size = "Medium" // Small / Medium / Large

    fun canShow(metric: String): Boolean = entitlements.canUse(FeatureId.BASIC_OVERLAY)

    fun toggle(enabled: Boolean) {
        // Requires overlay permission; verified elsewhere.
    }
}
