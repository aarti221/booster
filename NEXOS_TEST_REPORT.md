# NEXOS Test Report — Initial Source Audit

**Date:** 2026-12-03  
**Scope:** source inspection and build-attempt recording only.

## Passed

- Uploaded ZIP was readable and extracted successfully.
- Outer project structure and module build files were inspected.
- Android manifest and source inventory were inspected.
- Existing source paths for game detection, overlay, permissions, Shizuku, telemetry, profiles and reports were identified.
- NEXOS visible-branding source edits were applied (not yet compiled).

## Failed

- Build invocation could not start because Gradle wrapper download failed: `UnknownHostException: services.gradle.org`.

## Not tested

- Gradle configuration/compilation, Android resource processing, lint, JVM unit tests, instrumentation tests, APK assembly/signing/install/startup.
- Realme GT 6T / Android 16 / Realme UI 7 runtime.
- Overlay gesture/touch behavior, Shizuku binder recovery, Accessibility behavior, game detection lifecycle.
- Keyboard/mouse/controller hardware and any touch-mapping injection backend.
- MediaProjection recording, floating utilities, DND, PiP and session automation.

## Unsupported / not implemented in audited source

- Complete keymapper runtime/editor and verified input injection.
- MediaProjection screen recording.
- Complete floating app window manager.
- Complete edge swipe panel as specified.

## Permission dependent

Overlay, Usage Access, Accessibility, notifications, Shizuku and root behavior are conditional on the corresponding user/system state. Hardware discovery does not itself authorize touch injection.

## Result

No release acceptance criteria are marked complete by this report. The source audit is a baseline, not a release test pass.
