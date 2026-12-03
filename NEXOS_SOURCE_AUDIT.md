# NEXOS Source Audit

## Scope and baseline
- Source of truth: `booster-master/` from `NEXOS_COMPLETE_SOURCE.zip` (preserved identity: `peakride.android` / `peakride.peakride`).
- Modules: `android-app`, `core-common`, and `windows-app` (desktop module, excluded from Android release).
- Stack: Kotlin 1.9.25, AGP 8.3.2, Compose BOM 2024.09.00, minSdk 23, compileSdk 34, targetSdk 34.

## Implemented & Wired Subsystems
1. **Device Capability Engine**: `DeviceCapabilityEngine`, `CapabilityRegistry`, `CapabilityDiagnosticService`, `DeviceCompatibilityReport` with explicit states (`FULL`, `LIMITED`, `UNSUPPORTED`, `PERMISSION_REQUIRED`, `TEMPORARILY_UNAVAILABLE`, `ERROR`) wired into `CapabilityMatrixScreen`.
2. **Permission Intelligence**: `PermissionCatalog`, `PermissionRegistry`, `PermissionManager`, `PermissionStateRepository`, `PermissionRequestCoordinator`, and `LivePermissions` wired into `PermissionCenter` (including Overlay, Usage, Accessibility, Notifications, MediaProjection, Microphone, DND, Notification Listener, Shizuku, Root).
3. **Game Session Manager**: `AndroidSessionManager` implements `SessionResourceController` over `SessionCoordinator` & `GameSessionStateMachine`, wired into `MainActivity` telemetry ticks, `ACTION_SCREEN_OFF` / `ACTION_USER_PRESENT` lifecycle, and `SessionRecorder` (recording CPU, RAM, thermal histories, and MediaProjection usage).
4. **Input Backends & Keymapper**: `NativeAndroidInputBackend`, `AccessibilityGestureBackend` (single-stroke gestures only, explicitly `LIMITED`), `ShizukuInputBackend`, `RootInputBackend`, `InputCoordinator` (hotplug listener, `MappingRuntime`, stuck-key protection, `emergencyReleaseAll`), `CoordinateMapper`, `MouseMath`, and `AnalogMath.applySensitivityCurve`.
5. **Mapping Editor & Profiles**: `MappingEditorScreen` (normalized canvas, drag-to-move, Edit vs Play/Test Mode with live key event capture, undo/redo, duplicate, sensitivity/dead-zone/opacity/rotation sliders, JSON import/export) + `AndroidProfilePersistence` (schema v2 with v1 migration).
6. **Gaming Swipe Panel & Floating Tools**: `PeakRideOverlayService` with left/right edge docking, inward/outward swipe, compact HUD strip, configurable refresh rate/opacity/handle size/haptics, all 8 categories (Performance, Monitoring, Keymapper, Network, Floating Tools, Recording, Convenience, Automation), and `FloatingToolsManager` (Calculator, Notes, Mini Browser, Music Controls, Chat Shortcuts).
7. **Screen Recording**: `ScreenRecordingService`, `RecordingConsentActivity`, `RecordingController` using `MediaProjection` + `VirtualDisplay` + `MediaRecorder` / `ImageReader` with per-session consent, resolution/FPS selection, optional mic, notification with Stop action, and MediaStore export.
8. **Network Diagnostics & Automation**: `NetworkProbe` (`ConnectivityManager`, `TrafficStats`, TCP probe to `1.1.1.1:443`, diagnostic burst) wired into `NetworkSettings`, and `AndroidAutomationCoordinator` wired into `AutomationSettings` and `AndroidSessionManager`.

## Honest Limitations & Unverified Items
- Android Gradle build (`./gradlew test`, `./gradlew lint`, `./gradlew assembleDebug`) could not run locally because Android SDK and Gradle 8.4 distribution are not installed in this Termux environment.
- No physical Realme GT 6T / Android 16 device test was run in this session.
- Universal cross-application multi-touch injection is not claimed; `NativeAndroidInputBackend` operates within NEXOS/Test Pad, and `AccessibilityGestureBackend` is explicitly `LIMITED` to single-stroke `GestureDescription`.
