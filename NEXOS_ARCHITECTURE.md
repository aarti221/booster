# NEXOS Architecture

## Modules
- `core-common`: Platform-independent Kotlin models, state machines, reducers, math, validation, and repositories.
- `android-app`: Android platform adapters, Jetpack Compose UI, foreground services (`PeakRideOverlayService`, `ScreenRecordingService`), `PeakRideAccessibilityService`, `ShizukuManager`, and `WindowManager` overlays.

## Core Subsystems & Integration
- **Session Lifecycle**: `MainActivity` & `AndroidGameDetector` -> `AndroidSessionManager` (`SessionCoordinator` + `GameSessionStateMachine`) -> loads `AndroidProfilePersistence` v2 profile, starts/stops `PeakRideOverlayService`, initializes/releases `InputCoordinator`, and logs `SessionRecorder` histories.
- **Input & Keymapper**: `InputCoordinator` -> `InputBackendManager` (`NativeAndroidInputBackend`, `AccessibilityGestureBackend`, `ShizukuInputBackend`, `RootInputBackend`) + `MappingRuntime` + `AndroidInputDeviceRepository` hotplug listener.
- **Gaming Swipe Panel & Floating Tools**: `PeakRideOverlayService` (8 categories, left/right edge dock, compact/expanded HUD) + `FloatingToolsManager` (Calculator, Notes, Mini Browser, Music Controls, Chat Shortcuts).
- **Screen Capture**: `RecordingController` -> `RecordingConsentActivity` (fresh `MediaProjection` consent) -> `ScreenRecordingService` (`MediaRecorder` / `ImageReader` + `MediaStore`).
- **Automation**: `AndroidAutomationCoordinator` wraps `AutomationEngine` with enum-only allow-listed triggers/actions and persists rule states in `SettingsStore`.
