package peakride.android.ui.glass

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import peakride.android.settings.SettingsStore
import kotlin.math.roundToInt

/**
 * PeakRide glass appearance model.
 *
 * One global [GlassConfig] drives every glass surface, and each component can override any
 * value through a [GlassSpec]. Values are honest presentation parameters only: nothing here
 * claims a capability the device does not have.
 *
 * Real backdrop blur is not available to unprivileged apps before Android 12, so the
 * "diffusion" parameter is a layered frosted-light approximation on every API level. It is
 * labelled "Diffusion" in the UI and is never described as blur.
 */
enum class GlassMaterial { LIQUID, FROSTY }

enum class EffectQuality { LOW, MEDIUM, HIGH, ULTRA }

enum class GlassDepth(val level: Int) {
    FLAT(0), RAISED(1), FLOATING(2), DEEP(3), HOLOGRAPHIC(4)
}

/** Global appearance configuration. Persisted through [GlassConfigStore]. */
data class GlassConfig(
    val material: GlassMaterial = GlassMaterial.LIQUID,
    val density: Float = 0.55f,
    val liquidDensity: Float = 0.62f,
    val frostDensity: Float = 0.50f,
    val diffusion: Float = 0.45f,
    val transparency: Float = 0.55f,
    val glow: Float = 0.40f,
    val reflection: Float = 0.50f,
    val grain: Float = 0.10f,
    val animation: Float = 0.60f,
    val depth: GlassDepth = GlassDepth.FLOATING,
    val cornerRadius: Float = 20f,
    val border: Float = 0.45f,
    val shadow: Float = 0.50f,
    val quality: EffectQuality = EffectQuality.HIGH,
    val reducedMotion: Boolean = false
) {
    fun materialDensity(): Float =
        if (material == GlassMaterial.LIQUID) liquidDensity else frostDensity
}

/** Per-component override. Any null value falls back to the global [GlassConfig]. */
data class GlassSpec(
    val material: GlassMaterial? = null,
    val density: Float? = null,
    val liquidDensity: Float? = null,
    val frostDensity: Float? = null,
    val diffusion: Float? = null,
    val transparency: Float? = null,
    val glow: Float? = null,
    val reflection: Float? = null,
    val grain: Float? = null,
    val animation: Float? = null,
    val depth: GlassDepth? = null,
    val cornerRadius: Float? = null,
    val border: Float? = null,
    val shadow: Float? = null,
    val quality: EffectQuality? = null
)

/** Fully resolved values used by the renderer. */
data class ResolvedGlass(
    val material: GlassMaterial,
    val density: Float,
    val diffusion: Float,
    val transparency: Float,
    val glow: Float,
    val reflection: Float,
    val grain: Float,
    val animation: Float,
    val depth: GlassDepth,
    val cornerRadius: Float,
    val border: Float,
    val shadow: Float,
    val quality: EffectQuality,
    val reducedMotion: Boolean
)

fun GlassConfig.resolve(spec: GlassSpec? = null): ResolvedGlass {
    val material = spec?.material ?: this.material
    val baseDensity = if (material == GlassMaterial.LIQUID) liquidDensity else frostDensity
    val mergedDensity = spec?.density
        ?: (density * 0.35f + baseDensity * 0.65f)
    return ResolvedGlass(
        material = material,
        density = mergedDensity.coerceIn(0f, 1f),
        diffusion = (spec?.diffusion ?: diffusion).coerceIn(0f, 1f),
        transparency = (spec?.transparency ?: transparency).coerceIn(0f, 1f),
        glow = (spec?.glow ?: glow).coerceIn(0f, 1f),
        reflection = (spec?.reflection ?: reflection).coerceIn(0f, 1f),
        grain = (spec?.grain ?: grain).coerceIn(0f, 1f),
        animation = (spec?.animation ?: animation).coerceIn(0f, 1f),
        depth = spec?.depth ?: depth,
        cornerRadius = (spec?.cornerRadius ?: cornerRadius).coerceIn(0f, 40f),
        border = (spec?.border ?: border).coerceIn(0f, 1f),
        shadow = (spec?.shadow ?: shadow).coerceIn(0f, 1f),
        quality = GlassPerformance.clamp(spec?.quality ?: quality),
        reducedMotion = reducedMotion
    )
}

val LocalGlassConfig = staticCompositionLocalOf { GlassConfig() }

/** Named presets for the Glass Lab. Each entry is a complete, real configuration. */
enum class GlassPreset(val label: String) {
    PURE_GLASS("Pure Glass"),
    FROST("Frost"),
    LIQUID("Liquid"),
    CRYSTAL("Crystal"),
    NIGHT("Night"),
    CYBER("Cyber"),
    MINIMAL("Minimal"),
    CUSTOM("Custom");

    fun config(): GlassConfig = when (this) {
        PURE_GLASS -> GlassConfig(
            material = GlassMaterial.FROSTY, density = 0.30f, frostDensity = 0.30f,
            diffusion = 0.35f, transparency = 0.85f, glow = 0.20f, reflection = 0.30f,
            grain = 0.04f, animation = 0.40f, depth = GlassDepth.RAISED,
            cornerRadius = 18f, border = 0.30f, shadow = 0.35f,
            quality = EffectQuality.MEDIUM
        )
        FROST -> GlassConfig(
            material = GlassMaterial.FROSTY, density = 0.75f, frostDensity = 0.80f,
            diffusion = 0.85f, transparency = 0.35f, glow = 0.25f, reflection = 0.30f,
            grain = 0.18f, animation = 0.35f, depth = GlassDepth.DEEP,
            cornerRadius = 22f, border = 0.35f, shadow = 0.65f,
            quality = EffectQuality.HIGH
        )
        LIQUID -> GlassConfig(
            material = GlassMaterial.LIQUID, density = 0.70f, liquidDensity = 0.85f,
            diffusion = 0.40f, transparency = 0.55f, glow = 0.60f, reflection = 0.85f,
            grain = 0.06f, animation = 0.85f, depth = GlassDepth.HOLOGRAPHIC,
            cornerRadius = 24f, border = 0.55f, shadow = 0.55f,
            quality = EffectQuality.HIGH
        )
        CRYSTAL -> GlassConfig(
            material = GlassMaterial.LIQUID, density = 0.45f, liquidDensity = 0.55f,
            diffusion = 0.20f, transparency = 0.75f, glow = 0.45f, reflection = 0.65f,
            grain = 0.02f, animation = 0.55f, depth = GlassDepth.FLOATING,
            cornerRadius = 16f, border = 0.70f, shadow = 0.40f,
            quality = EffectQuality.HIGH
        )
        NIGHT -> GlassConfig(
            material = GlassMaterial.FROSTY, density = 0.55f, frostDensity = 0.55f,
            diffusion = 0.50f, transparency = 0.40f, glow = 0.20f, reflection = 0.25f,
            grain = 0.10f, animation = 0.30f, depth = GlassDepth.DEEP,
            cornerRadius = 20f, border = 0.25f, shadow = 0.70f,
            quality = EffectQuality.MEDIUM
        )
        CYBER -> GlassConfig(
            material = GlassMaterial.LIQUID, density = 0.65f, liquidDensity = 0.78f,
            diffusion = 0.35f, transparency = 0.50f, glow = 0.90f, reflection = 0.75f,
            grain = 0.05f, animation = 0.95f, depth = GlassDepth.HOLOGRAPHIC,
            cornerRadius = 22f, border = 0.65f, shadow = 0.50f,
            quality = EffectQuality.ULTRA
        )
        MINIMAL -> GlassConfig(
            material = GlassMaterial.FROSTY, density = 0.40f, frostDensity = 0.40f,
            diffusion = 0.25f, transparency = 0.80f, glow = 0.10f, reflection = 0.15f,
            grain = 0.00f, animation = 0.20f, depth = GlassDepth.FLAT,
            cornerRadius = 14f, border = 0.20f, shadow = 0.20f,
            quality = EffectQuality.LOW
        )
        CUSTOM -> GlassConfig()
    }
}

/** Persistence for the global glass configuration. Real SharedPreferences storage. */
object GlassConfigStore {
    private const val K_MATERIAL = "glass_material"
    private const val K_DENSITY = "glass_density"
    private const val K_LIQUID_DENSITY = "glass_liquid_density"
    private const val K_FROST_DENSITY = "glass_frost_density"
    private const val K_DIFFUSION = "glass_diffusion"
    private const val K_TRANSPARENCY = "glass_transparency"
    private const val K_GLOW = "glass_glow"
    private const val K_REFLECTION = "glass_reflection"
    private const val K_GRAIN = "glass_grain"
    private const val K_ANIMATION = "glass_animation"
    private const val K_DEPTH = "glass_depth"
    private const val K_CORNER = "glass_corner"
    private const val K_BORDER = "glass_border"
    private const val K_SHADOW = "glass_shadow"
    private const val K_QUALITY = "glass_quality"
    private const val K_REDUCED = "glass_reduced_motion"

    fun load(context: Context): GlassConfig {
        val defaults = GlassConfig()
        return GlassConfig(
            material = enumOr(SettingsStore.getString(context, K_MATERIAL, defaults.material.name), defaults.material),
            density = SettingsStore.getFloat(context, K_DENSITY, defaults.density),
            liquidDensity = SettingsStore.getFloat(context, K_LIQUID_DENSITY, defaults.liquidDensity),
            frostDensity = SettingsStore.getFloat(context, K_FROST_DENSITY, defaults.frostDensity),
            diffusion = SettingsStore.getFloat(context, K_DIFFUSION, defaults.diffusion),
            transparency = SettingsStore.getFloat(context, K_TRANSPARENCY, defaults.transparency),
            glow = SettingsStore.getFloat(context, K_GLOW, defaults.glow),
            reflection = SettingsStore.getFloat(context, K_REFLECTION, defaults.reflection),
            grain = SettingsStore.getFloat(context, K_GRAIN, defaults.grain),
            animation = SettingsStore.getFloat(context, K_ANIMATION, defaults.animation),
            depth = enumOr(SettingsStore.getString(context, K_DEPTH, defaults.depth.name), defaults.depth),
            cornerRadius = SettingsStore.getFloat(context, K_CORNER, defaults.cornerRadius),
            border = SettingsStore.getFloat(context, K_BORDER, defaults.border),
            shadow = SettingsStore.getFloat(context, K_SHADOW, defaults.shadow),
            quality = enumOr(SettingsStore.getString(context, K_QUALITY, defaults.quality.name), defaults.quality),
            reducedMotion = SettingsStore.getBoolean(context, K_REDUCED, defaults.reducedMotion)
        )
    }

    fun save(context: Context, config: GlassConfig) {
        SettingsStore.setString(context, K_MATERIAL, config.material.name)
        SettingsStore.setFloat(context, K_DENSITY, config.density)
        SettingsStore.setFloat(context, K_LIQUID_DENSITY, config.liquidDensity)
        SettingsStore.setFloat(context, K_FROST_DENSITY, config.frostDensity)
        SettingsStore.setFloat(context, K_DIFFUSION, config.diffusion)
        SettingsStore.setFloat(context, K_TRANSPARENCY, config.transparency)
        SettingsStore.setFloat(context, K_GLOW, config.glow)
        SettingsStore.setFloat(context, K_REFLECTION, config.reflection)
        SettingsStore.setFloat(context, K_GRAIN, config.grain)
        SettingsStore.setFloat(context, K_ANIMATION, config.animation)
        SettingsStore.setString(context, K_DEPTH, config.depth.name)
        SettingsStore.setFloat(context, K_CORNER, config.cornerRadius)
        SettingsStore.setFloat(context, K_BORDER, config.border)
        SettingsStore.setFloat(context, K_SHADOW, config.shadow)
        SettingsStore.setString(context, K_QUALITY, config.quality.name)
        SettingsStore.setBoolean(context, K_REDUCED, config.reducedMotion)
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String, fallback: T): T =
        try {
            enumValueOf<T>(raw)
        } catch (_: IllegalArgumentException) {
            fallback
        }
}

/** Small helpers used by the appearance sliders. */
internal fun Float.asPercentLabel(): String = "${(this.coerceIn(0f, 1f) * 100f).roundToInt()}%"
