package peakride.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import peakride.android.engine.AdaptiveEngineAdapter
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.design.PeakBackground
import peakride.android.ui.glass.ErrorState
import peakride.android.ui.glass.EffectQuality
import peakride.android.ui.glass.EmptyState
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassButtonState
import peakride.android.ui.glass.GlassCard
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.LocalGlassConfig
import peakride.android.ui.glass.PeakCore
import peakride.android.ui.nav.ZoneHeader
import peakride.android.ui.tokens.PeakTokens
import peakride.core.capabilities.DevicePerformanceProfile
import peakride.core.entitlement.CapabilityState
import peakride.core.performance.BottleneckAnalyzer
import peakride.core.safety.TxState
import java.util.Locale

private enum class BoostPhase { IDLE, RUNNING, APPLIED, BLOCKED, EMPTY }

/**
 * Boost zone. Runs the real adaptive decision -> transaction pipeline and reports exactly what
 * the platform allowed. Nothing is shown as "optimized" unless the transaction verified.
 */
@Composable
fun BoostScreen(
    modifier: Modifier = Modifier,
    profile: DevicePerformanceProfile? = null,
    engine: AdaptiveEngineAdapter? = null,
    onOpenPermissions: () -> Unit = {}
) {
    val telemetry = LiveMetrics.state.value
    val game = LiveMetrics.gameState.value
    val glass = LocalGlassConfig.current
    val assessment = remember(telemetry, game?.targetFps) {
        BottleneckAnalyzer.analyze(telemetry, game?.targetFps?.toDouble() ?: 60.0)
    }
    val scope = rememberCoroutineScope()
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var phase by remember { mutableStateOf(BoostPhase.IDLE) }
    var outcome by remember { mutableStateOf<AdaptiveEngineAdapter.BoostOutcome?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun runBoost() {
        val adapter = engine
        if (adapter == null) {
            phase = BoostPhase.BLOCKED
            message = "The adaptive engine did not load on this device."
            return
        }
        if (game == null) {
            phase = BoostPhase.BLOCKED
            message = "Nexos needs a detected game before it can change performance settings."
            return
        }
        phase = BoostPhase.RUNNING
        message = null
        scope.launch {
            delay(650)
            // Works without Shizuku: stop background apps first, then run the adaptive pipeline.
            withContext(Dispatchers.IO) {
                runCatching { peakride.android.engine.RamCleaner.clean(appContext, game.packageOrExecutable) }
            }
            val result = runCatching {
                adapter.optimize(LiveMetrics.state.value, gameForeground = true, gamePackage = game.packageOrExecutable)
            }.getOrNull()
            if (result == null) {
                phase = BoostPhase.BLOCKED
                message = "The optimization pipeline failed before it could apply anything."
                return@launch
            }
            outcome = result
            val tx = result.transaction
            when {
                result.decision.actions.isEmpty() -> {
                    phase = BoostPhase.EMPTY
                    message = "No safe optimization maps to the current bottleneck, so nothing was changed."
                }
                tx == null -> {
                    phase = BoostPhase.BLOCKED
                    message = "The required capability is not supported on this device, so Nexos did not apply it."
                }
                tx.state == TxState.FAILED -> {
                    phase = BoostPhase.BLOCKED
                    message = "Optimization backend unavailable on this device."
                }
                tx.state == TxState.COMMITTED || tx.state == TxState.VERIFIED -> phase = BoostPhase.APPLIED
                else -> {
                    phase = BoostPhase.BLOCKED
                    message = "The change was rolled back because the measured result did not hold."
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        PeakBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 108.dp)
        ) {
            ZoneHeader(title = "Boost", subtitle = "Transactional optimization · measured, never assumed")
            Spacer(modifier = Modifier.height(16.dp))

            GlassCard(
                spec = GlassSpec(
                    material = peakride.android.ui.glass.GlassMaterial.LIQUID,
                    depth = GlassDepth.HOLOGRAPHIC,
                    glow = 0.55f,
                    cornerRadius = 26f
                ),
                contentPadding = PaddingValues(20.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    PeakCore(
                        active = game != null,
                        value = when (phase) {
                            BoostPhase.APPLIED -> "ON"
                            BoostPhase.RUNNING -> "…"
                            BoostPhase.BLOCKED -> "—"
                            else -> if (game != null) "READY" else "IDLE"
                        },
                        label = "BOOST STATE",
                        sublabel = game?.name ?: "No active game",
                        coreSize = 228.dp,
                        reducedMotion = glass.reducedMotion,
                        quality = glass.quality
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                BoostStatusStrip(phase = phase, gameDetected = game != null)
            }

            Spacer(modifier = Modifier.height(20.dp))

            GlassSection(title = "Current diagnosis", subtitle = "Derived from measured telemetry") {
                GlassCard(spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.30f)) {
                    Text(
                        text = if (assessment.confidencePercent < 50) {
                            "COLLECTING DATA"
                        } else {
                            assessment.bottleneck.name.replace('_', ' ')
                        },
                        color = if (assessment.confidencePercent < 50) PeakTokens.Color.Warning else PeakTokens.Color.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (assessment.evidence.isEmpty()) {
                            "Nexos keeps sampling until it can support a conclusion."
                        } else {
                            assessment.evidence.joinToString(" · ")
                        },
                        color = PeakTokens.Color.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "CONFIDENCE ${assessment.confidencePercent}%",
                        color = PeakTokens.Color.AccentPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            GlassSection(title = "Planned actions", subtitle = "Only capabilities this device reported as supported") {
                val actions = outcome?.decision?.actions ?: emptyList()
                if (actions.isEmpty()) {
                    EmptyState(
                        title = "NO CANDIDATES YET",
                        message = if (game == null) {
                            "Start a game so Nexos can rank optimization candidates for it."
                        } else {
                            "No supported capability maps to the current bottleneck. Nothing will be changed."
                        }
                    )
                } else {
                    GlassCard(spec = GlassSpec(depth = GlassDepth.RAISED)) {
                        actions.forEachIndexed { index, action ->
                            if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                            ActionRow(action)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            GlassSection(title = "Apply", subtitle = "Fail-closed transaction · rollback on instability") {
                GlassButton(
                    text = when (phase) {
                        BoostPhase.RUNNING -> "RUNNING TRANSACTION…"
                        BoostPhase.APPLIED -> "BOOST VERIFIED"
                        BoostPhase.BLOCKED -> "RETRY BOOST"
                        else -> "RUN BOOST"
                    },
                    onClick = { runBoost() },
                    state = when (phase) {
                        BoostPhase.RUNNING -> GlassButtonState.LOADING
                        BoostPhase.APPLIED -> GlassButtonState.SUCCESS
                        BoostPhase.BLOCKED -> GlassButtonState.ERROR
                        else -> if (engine == null || game == null) GlassButtonState.DISABLED else GlassButtonState.IDLE
                    },
                    icon = Icons.Filled.Bolt,
                    modifier = Modifier.fillMaxWidth()
                )
                if (message != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val tx = outcome?.transaction
                    if (phase == BoostPhase.BLOCKED) {
                        ErrorState(
                            title = "BOOST DID NOT APPLY",
                            why = buildWhy(message ?: "", tx?.capabilityId),
                            actionLabel = "OPEN PERMISSION CENTER",
                            onAction = onOpenPermissions
                        )
                    } else {
                        Text(
                            text = message ?: "",
                            color = PeakTokens.Color.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            GlassSection(title = "Backend", subtitle = "Reported by the capability scanner") {
                GlassCard(spec = GlassSpec(depth = GlassDepth.RAISED)) {
                    BackendRow("Shizuku", profile?.shizuku)
                    Spacer(modifier = Modifier.height(8.dp))
                    BackendRow("Root", profile?.root)
                    Spacer(modifier = Modifier.height(8.dp))
                    BackendRow("Thermal control", profile?.thermalCapability)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Nexos never fakes an applied optimization. When a backend is missing, the " +
                            "transaction stops before changing anything.",
                        color = PeakTokens.Color.TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            if (glass.quality == EffectQuality.LOW) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Effect quality is LOW: reflections and particles are paused to protect frame rate.",
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun BoostStatusStrip(phase: BoostPhase, gameDetected: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(
                    when (phase) {
                        BoostPhase.APPLIED -> PeakTokens.Color.Success
                        BoostPhase.RUNNING -> PeakTokens.Color.AccentPrimary
                        BoostPhase.BLOCKED -> PeakTokens.Color.Warning
                        else -> PeakTokens.Color.TextMuted
                    },
                    CircleShape
                )
        )
        Spacer(modifier = Modifier.size(7.dp))
        Text(
            text = when (phase) {
                BoostPhase.APPLIED -> "VERIFIED · APPLIED"
                BoostPhase.RUNNING -> "TRANSACTION IN PROGRESS"
                BoostPhase.BLOCKED -> "NOT APPLIED"
                BoostPhase.EMPTY -> "NOTHING TO APPLY"
                BoostPhase.IDLE -> if (gameDetected) "READY TO RUN" else "WAITING FOR GAME"
            },
            color = PeakTokens.Color.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp
        )
    }
}

@Composable
private fun ActionRow(action: String) {
    val label = action.replace('.', ' ').replace('_', ' ').uppercase(Locale.ROOT)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = PeakTokens.Color.AccentPrimary,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(modifier = Modifier.size(10.dp))
        Text(
            text = label,
            color = PeakTokens.Color.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "ALLOWLISTED",
            color = PeakTokens.Color.Success,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun BackendRow(label: String, state: CapabilityState?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = PeakTokens.Color.TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = state?.name?.replace('_', ' ') ?: "UNKNOWN",
            color = when (state) {
                CapabilityState.SUPPORTED -> PeakTokens.Color.Success
                CapabilityState.REQUIRES_PERMISSION -> PeakTokens.Color.Warning
                CapabilityState.UNAVAILABLE -> PeakTokens.Color.TextMuted
                else -> PeakTokens.Color.TextSecondary
            },
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

private fun buildWhy(base: String, capabilityId: String?): String {
    val capability = capabilityId?.replace('.', ' ')?.replace('_', ' ')
    return buildString {
        append(base)
        append(" Nexos stops before touching the device when a capability is unverified.")
        if (capability != null) {
            append(" Requested capability: ")
            append(capability)
            append('.')
        }
        append(" Fix: grant the permission Nexos asks for in the Permission Center, or keep boost off.")
    }
}
