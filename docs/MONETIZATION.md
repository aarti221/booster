# MONETIZATION

Freemium architecture: `EntitlementManager`, `SubscriptionManager`, `FeatureGate`, `PlanManager`,
`CouponManager`; plans FREE / PRO / ULTIMATE / OWNER.

## Current state
- Entitlement model + feature gates + safety-never-paywalled implemented in shared core and JVM-tested.

## Not implemented yet
- Subscription provider integration, plan manager persistence, feature gate wiring into all features.
- DEV / STAGING / PRODUCTION separation, offline grace handling.

## Always
- Safety features (thermal protection, rollback, essential telemetry, diagnostics) are never paywalled.
- Safety priority outranks peak performance in decisions.
- Owner entitlement is a verified, non-bypassable-in-production source.
