# NEXOS
**PERFORMANCE WITHOUT GUESSWORK.**

NEXOS is the rebranded continuation of the PeakRide source project. The Android application ID and Kotlin package names remain unchanged during the migration to preserve installed-app identity.

**Previous tagline:** Ride Your Device at Its Peak. Core philosophy: *Optimize the workload, not blindly optimize the phone/PC.*

Adaptive gaming performance platform for **Android 6–17** and **Windows**. Shared Kotlin core; real capability detection; safe, reversible, measured optimization. No placebo. Local-first. Proprietary (All Rights Reserved); no mod APKs.

## Build (local)
- Shared core tests: `./gradlew :core-common:test` (JDK 21; uses cached Gradle 8.4 offline; CI uses Gradle 8.4 online).
- Android APK: CI (`android-build.yml`) — Android SDK not present on the dev machine.
- Windows: CI (`windows-build.yml`).

## Architecture
See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [PERFORMANCE_ENGINE.md](docs/PERFORMANCE_ENGINE.md).

## Entitlement
FREE/PRO/ULTIMATE/OWNER; `EntitlementManager.canUse(FEATURE_ID)`; safety never paywalled; coupon system with hashed codes. Owner coupon stored as GitHub Secret, never in repo.

## Phases
29 verified increments; see docs. Shared-core engines implemented & tested; platform backends behind capability interfaces; honest UNAVAILABLE fallbacks.


## NEXOS engineering baseline

See `NEXOS_SOURCE_AUDIT.md` for the inspected source baseline, known gaps and build limitations. `NEXOS_PERMISSION_INTELLIGENCE.md` is mandatory for all new feature work. The remaining NEXOS implementation and device validation are tracked in the NEXOS documentation set.
