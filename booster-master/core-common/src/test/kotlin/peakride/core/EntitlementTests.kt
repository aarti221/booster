package peakride.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import peakride.core.entitlement.Entitlement
import peakride.core.entitlement.EntitlementManager
import peakride.core.entitlement.FeatureId
import peakride.core.entitlement.Plan
import peakride.core.entitlement.SubscriptionState

class EntitlementTests {
    private fun grant(plan: Plan, state: SubscriptionState = SubscriptionState.ACTIVE, until: Long? = null) =
        Entitlement(plan, state, "test", validUntil = until)

    @Test fun `free plan does not unlock paid tiers`() {
        val manager = EntitlementManager(listOf(grant(Plan.FREE)))
        assertFalse(manager.canUse(FeatureId.ADVANCED_OVERLAY))
        assertFalse(manager.canUse(FeatureId.MAXIMUM_PERFORMANCE))
        assertTrue(manager.canUse(FeatureId.BASIC_DIAGNOSTICS))
        assertTrue(manager.canUse(FeatureId.THERMAL_PROTECTION))
    }

    @Test fun `pro and ultimate unlock only their configured tier`() {
        val pro = EntitlementManager(listOf(grant(Plan.PRO)))
        assertTrue(pro.canUse(FeatureId.ADVANCED_OVERLAY))
        assertFalse(pro.canUse(FeatureId.MAXIMUM_PERFORMANCE))

        val ultimate = EntitlementManager(listOf(grant(Plan.ULTIMATE)))
        assertTrue(ultimate.canUse(FeatureId.MAXIMUM_PERFORMANCE))
    }

    @Test fun `owner unlocks all and expired grants are ignored`() {
        val owner = EntitlementManager(listOf(grant(Plan.OWNER)))
        assertTrue(FeatureId.entries.filter { it.gated }.all(owner::canUse))

        val expired = EntitlementManager(listOf(grant(Plan.OWNER, until = 999L)), nowMillis = { 1000L })
        assertFalse(expired.canUse(FeatureId.ADVANCED_OVERLAY))
    }

    @Test fun `non active grant is ignored while safety stays available`() {
        val manager = EntitlementManager(listOf(grant(Plan.ULTIMATE, SubscriptionState.REFUNDED)))
        assertFalse(manager.canUse(FeatureId.LEARNING_ENGINE))
        assertTrue(manager.canUse(FeatureId.ROLLBACK))
    }
}
