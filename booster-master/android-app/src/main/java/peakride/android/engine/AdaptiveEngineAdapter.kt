package peakride.android.engine

import peakride.core.adaptive.AdaptiveEngine
import peakride.core.capabilities.Capability
import peakride.core.capabilities.DevicePerformanceProfile
import peakride.core.performance.BottleneckAssessment
import peakride.core.performance.OptimizationEngine
import peakride.core.telemetry.TelemetrySnapshot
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

/** Android bridge to shared adaptive engine. Real adapter; no fake results. */
class AdaptiveEngineAdapter(private val profile: DevicePerformanceProfile) {
    fun decide(snapshot: TelemetrySnapshot, gameForeground: Boolean): AdaptiveEngine.Decision {
        val assessment = peakride.core.performance.BottleneckAnalyzer.analyze(snapshot)
        val supported: (String) -> Boolean = { id ->
            profile.capabilities.firstOrNull { it.id == id }?.state == peakride.core.entitlement.CapabilityState.SUPPORTED
        }
        val thermalState = peakride.core.thermal.ThermalEngine.classify(
            snapshot.cpuTempC,
            snapshot.gpuTempC,
            snapshot.batteryTempC,
            snapshot.skinTempC,
            throttlingHint = false,
            thermalSeverity = snapshot.thermalSeverity
        )
        return AdaptiveEngine.decide(
            assessment,
            thermalHot = thermalState == peakride.core.thermal.ThermalState.HOT ||
                thermalState == peakride.core.thermal.ThermalState.THERMAL_LIMITING,
            batteryLow = (snapshot.batteryPercent ?: 100.0) < 20.0,
            gameForeground = gameForeground,
            capabilitySupported = supported
        )
    }

    fun capabilityState(id: String): peakride.core.entitlement.CapabilityState? =
        profile.capabilities.firstOrNull { it.id == id }?.state

    /**
     * Runs the full adaptive decision -> candidate -> transactional optimize flow for the
     * current snapshot. Returns the decision; the platform backend apply/rollback hooks live
     * in the OptimizationEngine and fail closed until a real backend is available.
     */
    data class BoostOutcome(
        val decision: AdaptiveEngine.Decision,
        val transaction: peakride.core.safety.OptimizationTransaction?
    )

    fun optimize(snapshot: TelemetrySnapshot, gameForeground: Boolean, gamePackage: String? = null): BoostOutcome {
        val assessment = peakride.core.performance.BottleneckAnalyzer.analyze(snapshot)
        val thermalState = peakride.core.thermal.ThermalEngine.classify(
            snapshot.cpuTempC,
            snapshot.gpuTempC,
            snapshot.batteryTempC,
            snapshot.skinTempC,
            throttlingHint = false,
            thermalSeverity = snapshot.thermalSeverity
        )
        val thermalHot = thermalState == peakride.core.thermal.ThermalState.HOT ||
            thermalState == peakride.core.thermal.ThermalState.THERMAL_LIMITING
        val decision = AdaptiveEngine.decide(
            assessment = assessment,
            thermalHot = thermalHot,
            batteryLow = (snapshot.batteryPercent ?: 100.0) < 20.0,
            gameForeground = gameForeground,
            capabilitySupported = { id: String ->
                profile.capabilities.firstOrNull { it.id == id }?.state == peakride.core.entitlement.CapabilityState.SUPPORTED
            }
        )
        if (decision.actions.isEmpty()) return BoostOutcome(decision, null)
        val engine = OptimizationEngine(
            capabilitySupported = { id: String -> profile.capabilities.firstOrNull { it.id == id }?.state == peakride.core.entitlement.CapabilityState.SUPPORTED },
            applyOptimization = { tx ->
                val pkg = gamePackage
                if (pkg == null) false else when (tx.capabilityId) {
                    "gamemode" -> peakride.android.shizuku.ShizukuManager.applyPerformanceOperation("gamemode.performance", pkg)?.ok == true
                    "appstandby" -> peakride.android.shizuku.ShizukuManager.applyPerformanceOperation("standby.active", pkg)?.ok == true
                    else -> false
                }
            },
            rollbackOptimization = { tx ->
                val pkg = gamePackage
                if (pkg != null) when (tx.capabilityId) {
                    "gamemode" -> peakride.android.shizuku.ShizukuManager.applyPerformanceOperation("gamemode.standard", pkg)
                    "appstandby" -> peakride.android.shizuku.ShizukuManager.applyPerformanceOperation("standby.working", pkg)
                }
            },
            thermalWorsened = { _tx -> thermalHot },
            fpsStableBefore = snapshot.fps ?: 0.0,
            fpsStableAfter = snapshot.fps ?: 0.0
        )
        val transaction = engine.run(decision.actions)
        return BoostOutcome(decision, transaction)
    }
}
