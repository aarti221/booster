# NEXOS Device Compatibility

## Declared target

- First validation target: Realme GT 6T, Android 16 / Realme UI 7, stock non-rooted.
- Project currently declares minSdk 23, compileSdk 34 and targetSdk 34. The directive's Android 10+ release target therefore requires a deliberate compatibility policy change; compile/target SDK updates must be accompanied by manifest/FGS/permission testing.

## Known platform constraints

- Overlay access is special app access and may be restricted by OEM power/background policies.
- Usage Access is required for UsageStats-based foreground app detection.
- Accessibility must be user-enabled and is not a general-purpose, high-frequency multi-touch injection API.
- Shizuku is an authorization/binder mechanism, not root; only verified allowlisted operations may run.
- Root-only behavior is not available on a stock Realme GT 6T.
- Game-internal FPS/GPU utilization is not universally exposed to ordinary apps.
- Android Game Mode availability and controls vary by OS/OEM; detection is not a guarantee of a performance boost.
- MediaProjection requires user consent and correct foreground-service handling; protected content/audio may be excluded.
- Arbitrary third-party apps cannot universally be forced into resizable floating windows.
- Display mode discovery does not mean an app can force a game's refresh rate.

## Test status

No physical Android device or emulator was available during this source audit. Realme GT 6T compatibility is **NOT TESTED**. No claims are made for Android 10–16 OEM matrices, wired/Bluetooth input devices, root, or Shizuku hardware tests.
