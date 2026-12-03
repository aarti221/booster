# NEXOS Permission Intelligence

## Components
- `core-common`: `PermissionCatalog`, `PermissionRegistry`, `PermissionStateRepository`, `PermissionRequestCoordinator`, `PermissionManager`.
- `android-app`: `LivePermissions` (reads live system state on resume and tick), `PermissionCenter` (contextual UI with purpose, enable instructions, verification, and declined behavior).

## Tracked Permissions & Special Access
| ID | Permission / Access | Purpose | Declined / Unavailable Behavior |
|---|---|---|---|
| `overlay` | `SYSTEM_ALERT_WINDOW` | Gaming Swipe Panel, Live HUD, Floating Tools | Overlay and floating windows cannot open |
| `usage_access` | `PACKAGE_USAGE_STATS` | Foreground game detection | Automatic game launch/exit detection is limited |
| `accessibility` | `BIND_ACCESSIBILITY_SERVICE` | Window-change detection & limited single-stroke gestures | Accessibility gesture backend remains `PERMISSION_REQUIRED` |
| `notifications` | `POST_NOTIFICATIONS` (API 33+) | Foreground service, recording, thermal/battery alerts | Notifications may be suppressed by Android |
| `media_projection` | `MediaProjection` consent | Screenshot & screen recording | Capture cannot start; consent requested per session |
| `record_audio` | `RECORD_AUDIO` | Microphone commentary during recording | Recording proceeds without mic audio |
| `dnd` | Notification Policy Access | DND quick toggle in Gaming Swipe Panel | DND toggle unavailable in panel |
| `notification_listener` | Notification Listener | Optional notification capability check | Listener features remain disabled |
| `shizuku` | Shizuku Binder | Optional elevated shell diagnostics | Elevated shell features unavailable |
