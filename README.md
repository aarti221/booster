# AETHER Gaming Suite

A single Android gaming companion that combines selected, practical capabilities from the three supplied projects. It is designed around measured telemetry, reversible Android game-mode operations, and thermal-safe behavior—not fake FPS boosts or forced hardware clocks.

## Included feature set

### Game library and profiles
- Detect Android-reported games and a conservative catalog of known games, including Wuthering Waves.
- Launch installed games from the library.
- Track game sessions and per-game performance history.
- Keep game profile targets and learned measurements separate from device-wide settings.

### Live performance monitoring
- Battery level, charging state and battery temperature.
- Android thermal status and available thermal sensors.
- CPU utilization and frequency where readable.
- GPU utilization/frequency only when the device exposes a real readable source; unavailable data stays unavailable.
- RAM usage and refresh rate.
- FPS/frame-time sampling through Shizuku `dumpsys gfxinfo` / SurfaceFlinger paths when supported by the OEM build.
- Session summaries and bottleneck diagnosis from measured data.

### Shizuku integration
- Optional Shizuku shell service; the app remains usable without Shizuku.
- Permission and Binder state are checked before elevated operations.
- Android Game Mode PERFORMANCE and app standby changes are applied only through allowlisted operations and read-back checks.
- Standard game mode restoration is available when a session ends.
- No arbitrary command is run by the automatic optimizer.

### Adaptive boost and safety
- Uses measured bottleneck and device capability data to decide whether a supported operation is worthwhile.
- Reports unsupported operations honestly; no fake success state.
- Thermal protection is never disabled.
- Background-app cleanup is **off by default** and remains user-configurable. Boost does not kill apps as a side effect.
- No CPU governor, GPU clock, voltage, thermal trip-point, SELinux or kernel modifications.

### Game overlay and utilities
- Optional game overlay with supported telemetry and session controls.
- Network diagnostics distinguish the app's probe result from actual game-server ping.
- Settings for display, input, notifications, permissions, privacy and data storage.

## Target device profile

The initial tuning target is the Realme GT 6T (Snapdragon 7+ Gen 3 / Adreno 732 / 8 GB RAM), but capability detection is used instead of assuming every OEM exposes the same interfaces. Android 14–16 builds should be tested on-device; unsupported readings will be shown as unavailable.

## Build with GitHub Actions

1. Extract this ZIP.
2. Create a new GitHub repository.
3. Upload the **contents** of this folder to the repository root (the `.github` directory must also be at the root).
4. Push to `main` or `master`, or open **Actions → AETHER Android CI → Run workflow**.
5. Download the `AETHER-Gaming-Suite-debug` artifact from the successful run.

The workflow runs shared-core unit tests, Android lint, and `assembleDebug` using JDK 17 and Android SDK 34.

## Local build

Requirements: JDK 17, Android SDK platform 34 and build-tools 34.0.0.

```bash
chmod +x gradlew
./gradlew :core-common:test
./gradlew :android-app:lintDebug
./gradlew :android-app:assembleDebug
```

APK output:

```text
android-app/build/outputs/apk/debug/android-app-debug.apk
```

## Shizuku setup

1. Install and start Shizuku using its official setup instructions.
2. Open AETHER and enter Permission Center.
3. Grant AETHER Shizuku permission.
4. Return to AETHER and wait for the shell service status to become ready.
5. Grant Usage Access only if you want automatic foreground-game detection.

Shizuku permission alone does not guarantee every diagnostic is available. OEM builds can restrict SurfaceFlinger, GPU and sensor nodes.

## Important limitations

- FPS is read from system graphics diagnostics where available. Some games/OEM builds expose no per-game frame data; the app must show unavailable rather than estimate.
- Android does not provide a universal API to force a game's internal graphics quality or FPS cap. AETHER does not claim to unlock unsupported game settings.
- Thermal management is advisory/adaptive. Android and the device firmware retain final control of hardware throttling.
- GitHub CI can prove compilation and tests in its environment, not compatibility with every phone. The first APK must still be installed and tested on the target device.

## Project identity

- Application ID: `com.aether.gamingsuite`
- Android namespace: `peakride.android` (retained for internal source compatibility)
- Version: `1.0.0` (versionCode 1)
- Minimum SDK: 23 (Android 6.0; Shizuku-dependent features require a supported Shizuku version)
- Compile SDK: 34

## Credits and permissions

See `THIRD_PARTY_NOTICES.md` and `LICENSE-NEXOS-ORIGINAL`. The project incorporates the authorized NEXOS/PeakRide Android codebase and reimplements selected feature concepts from CatSmoker and Game Booster. No CatSmoker or Game Booster source files are copied into this build.
