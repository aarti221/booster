# NEXOS Keymapper Guide

## Architecture
- **Input Detection**: `AndroidInputDeviceRepository` enumerates physical keyboards, mice, and gamepads/joysticks with per-axis `MotionRange` metadata and registers `InputManager.InputDeviceListener` for hotplug/disconnect recovery.
- **Mapping Runtime**: `MappingRuntime` handles `HOLD`, `TOGGLE`, and `REPEAT` modes, modifier keys, conflict detection (`MappingConflictDetector`), and `releaseAll()` stuck-key protection.
- **Analog & Mouse Math**: `AnalogMath.applyDeadZone` / `applySensitivityCurve` and `MouseMath.transformDelta` (H/V sensitivity, dead zone, acceleration, smoothing).
- **Mapping Editor**: Accessible via Settings -> `Mapping Editor`. Supports normalized coordinates (`0..1`), drag-to-move, add Key/Stick/Aim Zone, Edit Mode vs Play/Test Mode, undo/redo, duplicate, and validated JSON import/export (`AndroidProfilePersistence` schema v2).

## Input Backends & Honesty
- `native`: Handles physical input events inside NEXOS / Test Pad (`supportsTouch = false`).
- `accessibility`: Single-stroke `GestureDescription` taps when Accessibility Service is enabled (`LIMITED`; not a universal multi-touch gaming backend).
- `shizuku` / `root`: Verified capability checks only; never bypasses game anti-cheat.
- **Emergency Release**: Available in `InputSettings`, Gaming Swipe Panel -> Keys, and automatically triggered on controller disconnect or screen lock.
