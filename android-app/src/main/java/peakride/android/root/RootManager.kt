package peakride.android.root

import peakride.core.entitlement.CapabilityState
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

/** Root is optional. Normal PeakRide works without root. */
object RootManager {
    var isAvailable: Boolean = false
        private set
    var isGranted: Boolean = false
        private set

    fun detect(): CapabilityState {
        if (!isAvailable) {
            isAvailable = try {
                val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
                val out = p.inputStream.bufferedReader().readText()
                p.waitFor()
                out.contains("uid=0")
            } catch (_: Throwable) { false }
        }
        isGranted = isAvailable
        return if (!isAvailable) CapabilityState.UNAVAILABLE else CapabilityState.SUPPORTED
    }

    /**
     * Only safe, supported advanced capabilities when root is granted.
     *
     * Fail closed: no root operation may report success until it has actually been applied,
     * verified and made reversible. Thermal protection is never disabled by any root
     * operation, and no arbitrary shell input is accepted.
     */
    fun applySafeRootOptimization(capabilityId: String, action: String): Boolean {
        if (detect() != CapabilityState.SUPPORTED) return false
        if (capabilityId.isBlank() || action.isBlank()) return false
        // Never disable fundamental thermal protection. No arbitrary shell.
        if (action.contains("thermal", ignoreCase = true) || action.contains("cooler", ignoreCase = true)) return false
        // Root is detected, but package-targeted root execution is intentionally not exposed
        // through arbitrary strings. A future OEM-specific adapter can add a verified command.
        return false
    }
}
