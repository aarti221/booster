package peakride.core.uiquality

/** PeakVisualQualityEngine — auto-reduce effects under load; responsiveness never sacrificed. */
enum class QualityTier { LOW, MID, HIGH, ADAPTIVE }

data class EffectBudget(val particleDensity: Float, val blurQuality: Float, val refraction: Float, val shadowQuality: Float, val parallax: Float, val backgroundFps: Int, val chartEffects: Float, val glassDistortion: Float)

object VisualQualityEngine {
    fun budget(tier: QualityTier, uiFps: Float, thermalHot: Boolean, gameActive: Boolean, batteryLow: Boolean, reducedMotion: Boolean, reducedTransparency: Boolean): EffectBudget {
        var base = when (tier) { QualityTier.LOW -> 0.4f; QualityTier.MID -> 0.7f; QualityTier.HIGH -> 1.0f; QualityTier.ADAPTIVE -> 0.85f }
        if (uiFps < 50f) base *= 0.6f
        if (thermalHot) base *= 0.5f
        if (batteryLow) base *= 0.6f
        if (gameActive) base = minOf(base, 0.25f) // PeakRide becomes lighter when game needs resources
        val motionScale = if (reducedMotion) 0f else 1f
        val transparencyScale = if (reducedTransparency) 0.5f else 1f
        return EffectBudget(
            particleDensity = (base * motionScale).coerceIn(0f, 1f),
            blurQuality = (base * transparencyScale).coerceIn(0f, 1f),
            refraction = (base * transparencyScale * motionScale).coerceIn(0f, 1f),
            shadowQuality = base.coerceIn(0f, 1f),
            parallax = (base * motionScale).coerceIn(0f, 1f),
            backgroundFps = if (gameActive) 0 else if (thermalHot || batteryLow) 15 else if (base < 0.5f) 20 else 30,
            chartEffects = base.coerceIn(0f, 1f),
            glassDistortion = (base * transparencyScale).coerceIn(0f, 1f)
        )
    }
}
