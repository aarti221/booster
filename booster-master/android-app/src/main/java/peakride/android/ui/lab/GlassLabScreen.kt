package peakride.android.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.design.PeakBackground
import peakride.android.ui.glass.EffectQuality
import peakride.android.ui.glass.GlassConfig
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassMaterial
import peakride.android.ui.glass.GlassPreset
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSegmented
import peakride.android.ui.glass.GlassSlider
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.GlassSwitch
import peakride.android.ui.glass.GlassToggle
import peakride.android.ui.glass.LocalGlassController
import peakride.android.ui.glass.MetricTile
import peakride.android.ui.glass.PeakCore
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.glass.asPercentLabel
import peakride.android.ui.nav.ZoneHeader
import peakride.android.ui.tokens.PeakTokens
import java.util.Locale

/**
 * Glass Lab. Every control writes to the real persisted [GlassConfig], and the live preview
 * renders with the same renderer as the rest of the app, so what is previewed is what ships.
 */
@Composable
fun GlassLabScreen(modifier: Modifier = Modifier) {
    val controller = LocalGlassController.current
    val config = controller?.config ?: GlassConfig()
    val haptic = LocalHapticFeedback.current

    fun update(transform: (GlassConfig) -> GlassConfig) {
        controller?.update(transform)
    }

    fun pickMaterial(material: GlassMaterial) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        update { it.copy(material = material) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        PeakBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 28.dp)
        ) {
            ZoneHeader(title = "Glass Lab", subtitle = "Material, depth and motion — saved on this device")

            Spacer(modifier = Modifier.height(16.dp))

            // ── Live preview ─────────────────────────────────────────────────────────
            GlassSection(
                title = "Live preview",
                subtitle = "Same renderer used by every PeakRide surface"
            ) {
                PeakGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    spec = GlassSpec(depth = GlassDepth.HOLOGRAPHIC, cornerRadius = 24f),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "PREVIEW ONLY · SAMPLE VALUES · NOT MEASURED",
                            color = PeakTokens.Color.Warning,
                            fontSize = 8.sp,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PeakCore(
                                active = true,
                                value = "62",
                                label = "FPS",
                                sublabel = "Preview",
                                coreSize = 104.dp,
                                quality = config.quality,
                                reducedMotion = config.reducedMotion
                            )
                            Spacer(modifier = Modifier.size(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = config.material.label(),
                                    color = PeakTokens.Color.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Density ${config.density.asPercentLabel()} · Diffusion ${config.diffusion.asPercentLabel()}",
                                    color = PeakTokens.Color.TextSecondary,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${config.depth.displayName()} · ${config.quality.name}",
                                    color = PeakTokens.Color.AccentPrimary,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GlassSwitch(
                                        checked = config.material == GlassMaterial.LIQUID,
                                        enabled = true,
                                        label = "Liquid material",
                                        onCheckedChange = {
                                            pickMaterial(if (it) GlassMaterial.LIQUID else GlassMaterial.FROSTY)
                                        }
                                    )
                                    Text(
                                        text = "LIQUID",
                                        color = PeakTokens.Color.TextMuted,
                                        fontSize = 9.sp,
                                        letterSpacing = 1.sp
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                label = "Frame",
                                value = "16.1",
                                unit = "ms",
                                status = "SAMPLE",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = "Temp",
                                value = "41",
                                unit = "°C",
                                status = "SAMPLE",
                                accent = PeakTokens.Color.Warning,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // ── Material ────────────────────────────────────────────────────────────
            GlassSection(title = "Material", subtitle = "Liquid reflects and moves; Frosty calms and diffuses") {
                GlassSegmented(
                    options = listOf("LIQUID", "FROSTY"),
                    selectedIndex = if (config.material == GlassMaterial.LIQUID) 0 else 1,
                    onSelect = { pickMaterial(if (it == 0) GlassMaterial.LIQUID else GlassMaterial.FROSTY) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (config.material == GlassMaterial.LIQUID) {
                        "A travelling light sweep crosses each card, and edges pick up the accent tint."
                    } else {
                        "Soft, still diffusion with optional fine grain. No moving highlights."
                    },
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ── Density ─────────────────────────────────────────────────────────────
            GlassSection(title = "Density", subtitle = "How much material sits between you and the backdrop") {
                GlassSlider(
                    label = "Global density",
                    value = config.density,
                    onValueChange = { value -> update { it.copy(density = value) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSlider(
                    label = "Liquid density",
                    value = config.liquidDensity,
                    onValueChange = { value -> update { it.copy(liquidDensity = value) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSlider(
                    label = "Frost density",
                    value = config.frostDensity,
                    onValueChange = { value -> update { it.copy(frostDensity = value) } }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ── Surface ─────────────────────────────────────────────────────────────
            GlassSection(title = "Surface", subtitle = "Diffusion is layered light, not a fake blur claim") {
                GlassSlider(
                    label = "Diffusion",
                    value = config.diffusion,
                    onValueChange = { value -> update { it.copy(diffusion = value) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSlider(
                    label = "Transparency",
                    value = config.transparency,
                    onValueChange = { value -> update { it.copy(transparency = value) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSlider(
                    label = "Edge glow",
                    value = config.glow,
                    onValueChange = { value -> update { it.copy(glow = value) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSlider(
                    label = "Reflection",
                    value = config.reflection,
                    onValueChange = { value -> update { it.copy(reflection = value) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSlider(
                    label = "Grain",
                    value = config.grain,
                    onValueChange = { value -> update { it.copy(grain = value) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSlider(
                    label = "Border",
                    value = config.border,
                    onValueChange = { value -> update { it.copy(border = value) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSlider(
                    label = "Corner radius",
                    value = (config.cornerRadius / 40f).coerceIn(0f, 1f),
                    valueLabel = "${config.cornerRadius.toInt()}dp",
                    onValueChange = { value -> update { it.copy(cornerRadius = (value * 40f).coerceIn(0f, 40f)) } }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ── Depth ───────────────────────────────────────────────────────────────
            GlassSection(title = "Depth", subtitle = "Not every card should sit at the same level") {
                DepthSelector(
                    selected = config.depth,
                    onSelect = { depth ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        update { it.copy(depth = depth) }
                    }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ── Motion ──────────────────────────────────────────────────────────────
            GlassSection(title = "Motion", subtitle = "Animation intensity and accessibility") {
                GlassSlider(
                    label = "Animation",
                    value = config.animation,
                    onValueChange = { value -> update { it.copy(animation = value) } }
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlassToggle(
                    checked = config.reducedMotion,
                    onCheckedChange = { reduced ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        update { it.copy(reducedMotion = reduced) }
                    },
                    title = "Reduced motion",
                    description = "Stops sweeps, orbits and breathing. Static glass keeps its depth.",
                    icon = Icons.Filled.Speed
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ── Effect quality ──────────────────────────────────────────────────────
            GlassSection(title = "Effect quality", subtitle = "Caps expensive effects; never claims unavailable ones") {
                GlassSegmented(
                    options = listOf("LOW", "MEDIUM", "HIGH", "ULTRA"),
                    selectedIndex = config.quality.ordinal,
                    onSelect = { index ->
                        val quality = EffectQuality.values()[index.coerceIn(EffectQuality.values().indices)]
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        update { it.copy(quality = quality) }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = qualityExplanation(config.quality),
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // ── Presets ─────────────────────────────────────────────────────────────
            GlassSection(
                title = "Presets",
                subtitle = "Tap to apply a complete configuration",
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                controller?.reset()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = PeakTokens.Color.TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = "RESET",
                            color = PeakTokens.Color.TextMuted,
                            fontSize = 9.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
            ) {
                val activePreset = GlassPreset.values().firstOrNull { it != GlassPreset.CUSTOM && it.config() == config }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = GlassPreset.values().filter { it != GlassPreset.CUSTOM }
                    presets.chunked(2).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { preset ->
                                PresetCard(
                                    preset = preset,
                                    active = activePreset == preset,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        controller?.apply(preset)
                                    }
                                )
                            }
                            if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Current style: ${activePreset?.label ?: "Custom"}",
                    color = PeakTokens.Color.AccentPrimary,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Appearance is stored locally and restored on every launch. Telemetry styling never " +
                    "changes measured values.",
                color = PeakTokens.Color.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun PresetCard(
    preset: GlassPreset,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val border by animateColorAsState(
        targetValue = if (active) PeakTokens.Color.AccentPrimary.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.07f),
        animationSpec = tween(200),
        label = "presetBorder"
    )
    PeakGlassSurface(
        modifier = modifier,
        spec = GlassSpec(
            material = preset.config().material,
            depth = GlassDepth.RAISED,
            cornerRadius = 14f,
            glow = if (active) 0.45f else 0.15f
        ),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(12.dp),
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    PeakTokens.Color.AccentPrimary,
                                    PeakTokens.Color.AccentSecondary
                                )
                            )
                        )
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = preset.label.uppercase(Locale.ROOT),
                    color = if (active) PeakTokens.Color.TextPrimary else PeakTokens.Color.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    modifier = Modifier.weight(1f)
                )
                if (active) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = PeakTokens.Color.AccentPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = presetBlurb(preset),
                color = PeakTokens.Color.TextMuted,
                fontSize = 9.sp,
                lineHeight = 13.sp
            )
            Spacer(modifier = Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(border)
            )
        }
    }
}

@Composable
private fun DepthSelector(selected: GlassDepth, onSelect: (GlassDepth) -> Unit) {
    val options = listOf(
        GlassDepth.FLAT to "FLAT",
        GlassDepth.RAISED to "RAISED",
        GlassDepth.FLOATING to "FLOAT",
        GlassDepth.DEEP to "DEEP",
        GlassDepth.HOLOGRAPHIC to "HOLO"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (depth, label) ->
            val active = depth == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (active) PeakTokens.Color.AccentPrimary.copy(alpha = 0.20f)
                        else Color.Transparent
                    )
                    .clickable { onSelect(depth) }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (active) PeakTokens.Color.AccentPrimary else PeakTokens.Color.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

private fun GlassMaterial.label(): String =
    if (this == GlassMaterial.LIQUID) "LIQUID GLASS" else "FROSTY GLASS"

private fun GlassDepth.displayName(): String = when (this) {
    GlassDepth.FLAT -> "FLAT"
    GlassDepth.RAISED -> "RAISED"
    GlassDepth.FLOATING -> "FLOATING"
    GlassDepth.DEEP -> "DEEP"
    GlassDepth.HOLOGRAPHIC -> "HOLOGRAPHIC"
}

private fun qualityExplanation(quality: EffectQuality): String = when (quality) {
    EffectQuality.LOW -> "Reflections, grain and orbiting particles are paused. Best for sustained frame rate."
    EffectQuality.MEDIUM -> "Reflections and grain on, fewer particles. A balanced profile for long sessions."
    EffectQuality.HIGH -> "Full sweeps, grain and particles. Recommended when the device holds its target frame rate."
    EffectQuality.ULTRA -> "Every effect at full detail, including extra highlights. Most expensive option."
}

private fun presetBlurb(preset: GlassPreset): String = when (preset) {
    GlassPreset.PURE_GLASS -> "Clean, bright and almost transparent."
    GlassPreset.FROST -> "Heavy diffusion with visible texture."
    GlassPreset.LIQUID -> "Moving reflections and deep glow."
    GlassPreset.CRYSTAL -> "Sharp edges, high clarity."
    GlassPreset.NIGHT -> "Dim, quiet and battery friendly."
    GlassPreset.CYBER -> "Maximum glow and full animation."
    GlassPreset.MINIMAL -> "Low motion, low effect cost."
    GlassPreset.CUSTOM -> "Your own configuration."
}
