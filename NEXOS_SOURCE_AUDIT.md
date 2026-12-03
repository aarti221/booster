# NEXOS Source Audit

**Audit basis:** `booster-master-nulls-fixed.zip`, outer project root `booster-master/`  
**Audit date:** 2026-12-03  
**Audit type:** source/manifest/build-configuration inspection; no physical-device validation.

## Executive summary

The supplied codebase is a Kotlin multi-module project previously branded PeakRide. It already contains a substantial Android Compose application, a shared Kotlin/JVM core, a Windows diagnostics module, game discovery, overlay HUD, telemetry collectors, Shizuku and Accessibility integration, profile/report screens, and CI configuration. It is not yet the complete NEXOS platform specified in the master directive.

The outer `booster-master/` directory is the canonical build root because it contains the root wrapper, settings, module build files, source trees, and workflows. The archive also contains a second project at `booster-master/booster-master/`. The nested copy has differing Android build/manifest files and must not be silently merged or deleted. It is retained in the delivered source archive pending a provenance/diff review.

## Existing architecture

- `android-app`: Android application, Kotlin, Jetpack Compose, Android framework adapters.
- `core-common`: shared Kotlin/JVM capability, telemetry, thermal, performance, network, benchmark, safety, reporting and input-macro logic.
- `windows-app`: separate Kotlin/JVM Windows diagnostics application; not an Android dependency.
- `core/entitlement`: entitlement module/source area exists in the repository; the active settings include `:core-common`, `:android-app`, and `:windows-app`.
- Android namespace: `peakride.android`.
- Application ID: `peakride.peakride` (preserved to avoid breaking updates/data identity).
- Min SDK: 23; target SDK: 34; compile SDK: 34.
- Android Gradle Plugin: 8.3.2; Kotlin Android/JVM plugin: 1.9.25; Java/Kotlin target: 17; Gradle wrapper: 8.4.
- Compose compiler extension: 1.5.15; Compose BOM: 2024.09.00.

## Existing Android functionality found in source

- Compose entry point and multi-screen UI, including home, games, performance, reports, capability matrix, permission centre, profiles, settings and landscape game centre.
- `CapabilityScanner` and shared capability/profile models.
- `LivePermissions` reads overlay, usage access, notifications, accessibility, phone state, Shizuku and root state.
- `AndroidGameDetector` uses UsageStats events (when usage access is granted), package/game metadata and a conservative game catalog/engine-library fallback.
- `PeakRideOverlayService` creates a foreground application overlay and refreshes `LiveMetrics` on a one-second cadence.
- `PeakRideAccessibilityService` is declared and configured.
- Shizuku manager and bound shell user service with typed/allowlisted operations; source documentation says current Shizuku capability is diagnostic-oriented and fail-closed.
- `FrameStatsCollector` attempts supported shell sources (`gfxinfo`, SurfaceFlinger latency and TimeStats); it can return unavailable and its sources do not guarantee a game's internal FPS.
- Android telemetry adapters, direct sensors and network probe.
- Shared thermal, frame-time, adaptive optimization, scoring, safety/transaction, benchmark and session-report engines.
- Settings/profile/session persistence and report screens.
- Game Mode/standby optimization attempts through capability-gated backend.
- In-app update/FileProvider infrastructure and rewarded-ad/entitlement code are present.

## Gaps against the NEXOS directive

| Area | Audit result |
|---|---|
| Full keyboard/mouse touch mapping | Not found as a complete runtime; existing Input Settings/device references are not a mapping engine |
| Controller mapping | No complete controller mapping/runtime found |
| Mapping editor | Not found |
| Normalized coordinate mapping/profile migration | Not found as an integrated mapping subsystem |
| Verified multi-touch injection backend | Not found as a complete, tested backend |
| Game session lifecycle state machine | Existing game detection/session reports exist; requested centralized state machine and full recovery lifecycle not found |
| Edge-swipe Gaming Panel | Existing floating HUD/overlay exists; requested edge handle, inward swipe navigation and per-game customization are incomplete/not found |
| MediaProjection recording | No MediaProjection implementation found in Android source |
| Floating app/window manager | No complete move/resize/minimize/maximize manager found |
| Full capability registry | Existing scanner/model exists, but state enum and metadata do not match the requested six-state registry |
| Permission intelligence | Existing permission reader and permission screens exist; requested registry/coordinator/contextual rationale/verification framework is incomplete |
| Session graph/history | Session/report components exist; full time-series provenance and requested metric coverage require validation |
| Complete diagnostics/recovery | Several guards exist; comprehensive structured diagnostic/recovery contract is not present |

## Build and manifest observations

- Wrapper points to Gradle 8.4.
- App uses AGP 8.3.2, Kotlin 1.9.25, Java 17, compile/target SDK 34, min SDK 23.
- Manifest declares overlay, foreground service, special-use FGS, notification, phone state, internet, kill-background-processes, install-packages, usage stats and query-all-packages permissions; Shizuku provider, accessibility service and overlay service are declared.
- `QUERY_ALL_PACKAGES` and `REQUEST_INSTALL_PACKAGES` are broad/sensitive declarations and need a release-policy review for the intended distribution channel.
- Manifest has `tools:overrideLibrary` for Shizuku API/provider despite the Shizuku dependency's documented min SDK floor; this requires actual API-23 runtime verification and should not be treated as proof of compatibility.
- AdMob application ID is Google's official test ID. It is not production monetization configuration.
- Update URL defaults to a placeholder `https://YOUR-DOMAIN/peakride/updates`; release update infrastructure is not production-ready without configuration.
- Root/Shizuku operations must remain allowlisted, permission-checked, timed and fail-closed.

## Duplicate project copy

The ZIP includes both the outer project and `booster-master/booster-master/`. At least the Android Gradle file and Android manifest differ between the two copies. This is a release-integrity risk: the inner copy may be stale or a prior snapshot. It has been preserved unchanged; the outer root is the active build target.

## Build attempt

Command attempted from the outer project root:

```bash
./gradlew :core-common:test :android-app:assembleDebug --no-daemon
```

Result: **not started**. The wrapper attempted to download Gradle 8.4 and failed with `java.net.UnknownHostException: services.gradle.org`. `ANDROID_HOME` was unset. No APK was produced and no test result is claimed.

## Files/areas to preserve

Preserve the current application ID/namespace, shared-core engines and tests, Shizuku allowlist and fail-closed behavior, Accessibility service configuration, overlay lifecycle, game detector, telemetry source validation, session/profile persistence, update provider and existing settings/screens. Any replacement must include a regression plan and data migration.

## Recommended implementation sequence

1. Resolve canonical-root and nested-copy provenance; establish reproducible CI build.
2. Preserve application ID; apply NEXOS visible branding (initial branding patch only).
3. Add six-state capability registry and permission-intelligence adapters around existing scanner/readers.
4. Add explicit game-session state machine and lifecycle cleanup.
5. Implement native input-device diagnostics, then mapping data model/editor, then only supported injection adapters.
6. Expand overlay into the Gaming Swipe Panel with permission/state gating.
7. Add recording with MediaProjection consent/FGS handling and native floating utilities.
8. Add telemetry provenance/time-series/session reports and network diagnostics.
9. Add unit/integration/UI tests and actual target-device test matrix.
10. Configure production signing/update/ad policy and create release artifacts only after verification.
