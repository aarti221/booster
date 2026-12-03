package peakride.android.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.design.PeakBackground
import peakride.android.ui.glass.EffectQuality
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassMaterial
import peakride.android.ui.glass.GlassSegmented
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.LocalGlassController
import peakride.android.ui.glass.PeakCore
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens
import peakride.core.capabilities.DevicePerformanceProfile
import peakride.core.entitlement.CapabilityState

/**
 * First-run setup. Every line reflects a real capability scan result; there is no fake progress
 * bar and no "all checks passed" theatre. The chosen material is written to the glass store, so
 * it is exactly what the app uses afterwards.
 */
@Composable
fun OnboardingScreen(
    modifier: Modifier = Modifier,
    onComplete: () -> Unit,
    profile: DevicePerformanceProfile? = null
) {
    var step by remember { mutableIntStateOf(0) }
    val controller = LocalGlassController.current
    val material = controller?.config?.material ?: GlassMaterial.LIQUID
    val progress by animateFloatAsState(
        targetValue = (step + 1) / 5f,
        animationSpec = tween(420),
        label = "onboardingProgress"
    )

    Box(modifier = modifier.fillMaxSize()) {
        PeakBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 24.dp)
        ) {
            // Thin real progress rail.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(PeakTokens.Color.SurfaceBright)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(PeakTokens.Color.AccentPrimary, PeakTokens.Color.AccentSecondary)
                            )
                        )
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "STEP ${step + 1} OF 5",
                color = PeakTokens.Color.TextMuted,
                fontSize = 9.sp,
                letterSpacing = 1.6.sp
            )
            Spacer(modifier = Modifier.height(16.dp))

            when (step) {
                0 -> StepIntro()
                1 -> StepScan(profile)
                2 -> StepMaterial(
                    material = material,
                    onSelect = { chosen ->
                        controller?.update { it.copy(material = chosen) }
                    }
                )
                3 -> StepPermissions()
                else -> StepReady()
            }

            Spacer(modifier = Modifier.height(26.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > 0) {
                    GlassButton(
                        text = "BACK",
                        onClick = { step -= 1 },
                        primary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                GlassButton(
                    text = if (step == 4) "ENTER PEAKRIDE" else "CONTINUE",
                    onClick = {
                        if (step == 4) onComplete() else step += 1
                    },
                    primary = true,
                    modifier = Modifier.weight(if (step > 0) 1.4f else 1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Nothing here enables a feature the device does not support. Permissions are " +
                    "requested later, one at a time, when you open the screen that needs them.",
                color = PeakTokens.Color.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun StepIntro() {
    PeakCore(
        active = true,
        value = "PEAK",
        label = "CORE",
        sublabel = "Performance control",
        coreSize = 168.dp,
        quality = EffectQuality.MEDIUM,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = "PeakRide OS",
        color = PeakTokens.Color.TextPrimary,
        fontSize = 28.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.4.sp
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "A performance control center that reports what it measured and stays quiet about " +
            "the rest. No fake boost numbers, no invented frame rates.",
        color = PeakTokens.Color.TextSecondary,
        fontSize = 12.sp,
        lineHeight = 18.sp
    )
}

@Composable
private fun StepScan(profile: DevicePerformanceProfile?) {
    val caps = profile?.capabilities ?: emptyList()
    val supported = caps.count { it.state == CapabilityState.SUPPORTED }
    val limited = caps.count { it.state == CapabilityState.LIMITED }
    val unavailable = caps.count { it.state == CapabilityState.UNAVAILABLE }

    Text(
        text = "This device",
        color = PeakTokens.Color.TextPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Read from the platform on first launch. Nothing below is assumed.",
        color = PeakTokens.Color.TextSecondary,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
    Spacer(modifier = Modifier.height(14.dp))
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.20f, cornerRadius = 20f),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DeviceLine("MODEL", profile?.deviceModel ?: "Unavailable")
            DeviceLine("SILICON", profile?.cpuArch ?: "Unavailable")
            DeviceLine("GPU", profile?.gpu ?: "Unavailable")
            DeviceLine("ANDROID", profile?.os ?: "Unavailable")
            DeviceLine("API", profile?.apiLevel?.toString() ?: "Unavailable")
            Spacer(modifier = Modifier.height(12.dp))
            if (caps.isEmpty()) {
                Text(
                    text = "Capability scan has not completed yet.",
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 11.sp
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScanBadge("$supported SUPPORTED", PeakTokens.Color.Success)
                    ScanBadge("$limited LIMITED", PeakTokens.Color.Warning)
                    ScanBadge("$unavailable N/A", PeakTokens.Color.TextMuted)
                }
            }
        }
    }
}

@Composable
private fun DeviceLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = PeakTokens.Color.TextMuted,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = PeakTokens.Color.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ScanBadge(text: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.size(5.dp))
        Text(
            text = text,
            color = color,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun StepMaterial(material: GlassMaterial, onSelect: (GlassMaterial) -> Unit) {
    Text(
        text = "Pick your glass",
        color = PeakTokens.Color.TextPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Both materials are layered light and shadow. Neither claims real backdrop blur — " +
            "the app labels surface depth instead.",
        color = PeakTokens.Color.TextSecondary,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
    Spacer(modifier = Modifier.height(14.dp))
    GlassSegmented(
        options = listOf("LIQUID", "FROSTY"),
        selectedIndex = if (material == GlassMaterial.LIQUID) 0 else 1,
        onSelect = { index ->
            onSelect(if (index == 0) GlassMaterial.LIQUID else GlassMaterial.FROSTY)
        }
    )
    Spacer(modifier = Modifier.height(14.dp))
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.HOLOGRAPHIC, glow = 0.30f, cornerRadius = 20f),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (material == GlassMaterial.LIQUID) "LIQUID" else "FROSTY",
                color = PeakTokens.Color.AccentPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = if (material == GlassMaterial.LIQUID) {
                    "Deeper diffusion, moving highlights, softer edges. Reads as poured glass."
                } else {
                    "Flatter diffusion, denser grain, tighter edges. Reads as etched frost."
                },
                color = PeakTokens.Color.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(PeakTokens.Color.AccentGlow)
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = "You can change this any time in Settings → Glass Lab.",
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
private fun StepPermissions() {
    Text(
        text = "Permissions, honestly",
        color = PeakTokens.Color.TextPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "PeakRide works without any of these. Each one adds a specific capability and is " +
            "requested only when you open the screen that needs it.",
        color = PeakTokens.Color.TextSecondary,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
    Spacer(modifier = Modifier.height(14.dp))
    PermissionNote("Usage access", "Detects which game is in the foreground.")
    PermissionNote("Overlay", "Shows the in-game HUD you configure.")
    PermissionNote("Shizuku", "Real frame-time samples via a read-only diagnostic; no performance control.")
    PermissionNote("Root", "Optional; never used to disable thermal protection.")
}

@Composable
private fun PermissionNote(title: String, body: String) {
    PeakGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.10f, cornerRadius = 15f),
        shape = RoundedCornerShape(15.dp),
        contentPadding = PaddingValues(13.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                color = PeakTokens.Color.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = body,
                color = PeakTokens.Color.TextSecondary,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun StepReady() {
    PeakCore(
        active = true,
        value = "READY",
        label = "PEAKRIDE",
        sublabel = "Telemetry starts when a game is detected",
        coreSize = 168.dp,
        quality = EffectQuality.MEDIUM,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = "You are set",
        color = PeakTokens.Color.TextPrimary,
        fontSize = 22.sp,
        fontWeight = FontWeight.ExtraBold
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Home shows live values as soon as the sampler publishes them. Metrics that need " +
            "Shizuku or a detected game will read \"Waiting for telemetry\" until they are real.",
        color = PeakTokens.Color.TextSecondary,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
}
