package peakride.core.entitlement

/** Capability state for any feature/subsystem. Never fake. */
enum class CapabilityState {
    SUPPORTED, LIMITED, UNAVAILABLE, REQUIRE_SHIZUKU, REQUIRE_ROOT, REQUIRES_PERMISSION, REQUIRES_ADMIN, DEVICE_SPECIFIC, OEM_SPECIFIC, WINDOWS_ONLY, FAILED, ROLLED_BACK
}

/** Entitlement tiers. */
enum class Plan(val rank: Int) { FREE(0), PRO(1), ULTIMATE(2), OWNER(3) }

/** Every premium feature registers its minimum plan here; no scattered plan checks. */
enum class FeatureId(val title: String, val minimumPlan: Plan = Plan.PRO, val gated: Boolean = true) {
    BASIC_DIAGNOSTICS("Basic Diagnostics", Plan.FREE, gated = false),
    BASIC_OVERLAY("Basic Overlay", Plan.FREE, gated = false),
    ADVANCED_OVERLAY("Advanced Overlay", Plan.PRO),
    SHIZUKU_OPTIMIZATION("Shizuku Optimization", Plan.PRO),
    MAXIMUM_PERFORMANCE("Maximum Performance Engine", Plan.ULTIMATE),
    ADVANCED_MEMORY_ENGINE("Advanced Memory Engine", Plan.PRO),
    ADVANCED_THERMAL_ENGINE("Advanced Thermal Engine", Plan.PRO),
    ADVANCED_REPORTS("Advanced Reports", Plan.PRO),
    LEARNING_ENGINE("Learning Engine", Plan.ULTIMATE),
    VISUAL_LAB_PRO("Visual Lab Pro", Plan.PRO),
    WINDOWS_ADVANCED_OPTIMIZATION("Windows Advanced Optimization", Plan.ULTIMATE),
    // safety features are never paywalled
    THERMAL_PROTECTION("Thermal Protection", gated = false),
    ROLLBACK("Rollback", gated = false),
    ESSENTIAL_TELEMETRY("Essential Telemetry", gated = false),
    BASIC_THERMAL("Basic Thermal Monitoring", gated = false);

    companion object { val SAFETY: Set<FeatureId> = values().filter { !it.gated }.toSet() }
}

/** Subscription lifecycle. */
enum class SubscriptionState { ACTIVE, EXPIRED, CANCELLED, GRACE_PERIOD, TRIAL, REFUNDED, UNKNOWN }

/** A single entitlement grant. */
data class Entitlement(
    val plan: Plan,
    val state: SubscriptionState,
    val source: String, // "subscription" | "coupon" | "owner"
    val validUntil: Long? = null, // epoch ms; null = permanent while active
    val features: Set<FeatureId> = emptySet()
)

/** Centralized resolution. No scattered subscription checks. */
class EntitlementManager(
    private val entitlements: List<Entitlement> = emptyList(),
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    fun plan(): Plan = active().maxOfOrNull { it.plan } ?: Plan.FREE
    fun canUse(featureId: FeatureId): Boolean {
        if (!featureId.gated) return true // safety never paywalled
        val active = active()
        return active.any { entitlement ->
            entitlement.plan.rank >= featureId.minimumPlan.rank || featureId in entitlement.features
        }
    }
    private fun active(): List<Entitlement> = entitlements.filter {
        (it.state == SubscriptionState.ACTIVE || it.state == SubscriptionState.GRACE_PERIOD || it.state == SubscriptionState.TRIAL) &&
            (it.validUntil == null || it.validUntil > nowMillis())
    }
}
