# PeakRide
**Ride Your Device at Its Peak.** Core philosophy: *Optimize the workload, not blindly optimize the phone/PC.*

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
