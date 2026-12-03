# NEXOS Changelog

## First Release Completion Pass
- Added `PermissionRegistry`, `PermissionManager`, `PermissionRequestCoordinator`, and expanded `PermissionCatalog` (`record_audio`, `dnd`, `notification_listener`, `shizuku`).
- Added `CoordinateMapper`, `DisplayViewport`, `MouseMath`, `AnalogMath.applySensitivityCurve`, and `MappingElement` rotation/opacity/bindingMode/modifiers.
- Upgraded `GameProfileDocument` to schema v2 with v1 migration and updated `AndroidProfilePersistence`.
- Implemented `AndroidInputBackends` (`NativeAndroidInputBackend`, `AccessibilityGestureBackend`, `ShizukuInputBackend`, `RootInputBackend`) and `InputCoordinator` with hotplug disconnect recovery and emergency release.
- Implemented `AndroidSessionManager` (`SessionCoordinator` + `ACTION_SCREEN_OFF`/`ACTION_USER_PRESENT` lifecycle) and wired it into `MainActivity` and `SessionRecorder` (with CPU/RAM/thermal history and recording flag).
- Implemented `ScreenRecordingService`, `RecordingConsentActivity`, `RecordingController`, and `RecordingSettings` for `MediaProjection` video/screenshot capture.
- Implemented `FloatingToolsManager` (Calculator, Notes, Mini Browser, Music Controls, Chat Shortcuts) and upgraded `PeakRideOverlayService` with left/right edge docking, compact HUD, and all 8 categories.
- Implemented `MappingEditorScreen`, `AutomationSettings`, `AndroidAutomationCoordinator`, and live diagnostic bursts in `NetworkProbe` / `NetworkSettings`.
