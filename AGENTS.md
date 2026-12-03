# PeakRide — Architecture & Development

## Build Commands
- `./gradlew :core-common:jvmTest` — run JVM unit tests locally
- `./gradlew androidDependencies` — resolve Android dependencies
- `./gradlew :android-app:assembleDebug` — build Android debug APK
- `./gradlew :windows-app:installDist` — build Windows distribution

## Test Commands
- JVM tests: `./gradlew :core-common:jvmTest`
- Android tests: `./gradlew :android-app:test`
- Lint: `./gradlew :android-app:lint`

## Git Workflow
- Commit in small, verified increments
- Push after each phase
- CI must be green before moving to next phase
- Never leave repo in broken build state

## Capability Detection Rules
- Every feature must be detected as SUPPORTED, LIMITED, UNAVAILABLE, or REQUIRE_SHIZUKU/REQUIRES_ROOT
- Never assume a feature exists; always check capability state first
- Fallback levels: Level 0 (normal) → Level 1 (standard APIs) → Level 2 (special permissions) → Level 3 (Shizuku) → Level 4 (root)

## Safety Rules
- All optimizations are transactions: snapshot → apply → verify → monitor → keep/rollback
- Hardware safety is never overridden for benchmark numbers
- Thermal protection is never disabled
- Root/Shizuku features are optional and gated

## Performance Rules
- UI must remain smooth (60 FPS minimum); effects auto-reduce under load
- PeakRide must not become the performance problem
- Telemetry sampling is adaptive: high during gaming, reduced when idle

## No-Fake-Feature Rule
- Unsupported capabilities display "Unavailable"; never invent data or percentages
- No fake RAM boosters, fake FPS multipliers, or placebo optimizations
- All performance claims must come from actual measured telemetry

## Architecture Rules
- Shared intelligence lives in the shared core modules; platform backends implement capability interfaces only
- Feature gating goes through EntitlementManager.canUse(FEATURE_ID); no scattered plan checks
- Platform backends (Android/Windows/Shizuku) must not contain shared business logic

## Shizuku Rules
- Shizuku is optional; never treated as unlimited root
- Fail closed when service/permission/binder unavailable
- Only allowlisted, verified operations (typed allowlist, validated args, timeout, rollback)
- Shizuku optimization flows must run through SafetyGuard transactions

## Root Rules
- Root is optional; normal PeakRide works without root
- Fail closed; only allowlisted safe operations; never disable thermal protection; no arbitrary shell

## UI Rules
- PeakRide must remain smooth (60 FPS min); glass surfaces must not fake blur
- No over-animation; every action has feedback; destructive actions require confirmation
- Visual quality engine reduces effects under load; responsiveness never sacrificed

## Monetization Rules
- Safety features (thermal protection, rollback, essential telemetry, basic diagnostics) are never paywalled
- Safety beats peak performance in decision order
- Entitlements resolve via subscription + coupon + owner; owner has highest priority

## Security Rules
- No master secrets or payment keys in client; production server-side coupon validation
- No arbitrary shell from untrusted input; allowlist; validate; least privilege
- No fake permission states, telemetry, optimizations; unsupported = unavailable/LIMITED


## NEXOS mandatory permission gate

Before implementing or modifying any feature, follow `NEXOS_PERMISSION_INTELLIGENCE.md`: classify Android access, inspect API/manifest/OEM/foreground-service requirements, implement contextual consent, re-verify after grant/revocation, register capability state and test denial/recovery. Never infer touch injection from overlay, Accessibility or Shizuku availability.
