# NEXOS Permission Intelligence

This document is a mandatory implementation gate for every new feature.

## Required review before coding

1. Identify the exact Android API used and its API-level guard.
2. Classify access: normal, dangerous runtime, special app access, bound service authorization, Shizuku authorization, root, or user-mediated consent.
3. Check existing manifest declarations and avoid duplicate/unnecessary permissions.
4. Identify Android-version and OEM restrictions.
5. Identify foreground-service type/permission requirements if background work is involved.
6. Determine whether Accessibility is genuinely required; do not use it as a universal input-injection substitute.
7. Determine whether Shizuku has a specific supported operation; Shizuku presence is not root.
8. Implement contextual rationale and request/Settings handoff.
9. Re-read the actual system state after the user returns/grants access.
10. Register the capability and its diagnostic result.
11. Test grant, denial, revocation, process death and unsupported API paths.

## Permission classes

| Access | Example | Correct handling |
|---|---|---|
| Normal | INTERNET | Manifest declaration; system grants automatically |
| Dangerous runtime | POST_NOTIFICATIONS on API 33+; microphone when recording | Contextual runtime request and denial handling |
| Special app access | SYSTEM_ALERT_WINDOW, Usage Access, DND policy access | Explain use, open the appropriate Settings page, verify on return |
| Accessibility authorization | AccessibilityService | Explicit explanation and user enablement in Settings; verify enabled service |
| Shizuku | Shizuku service + app permission + bound user service | Verify all states independently; fail closed on binder death |
| Root | Root manager/su authorization | Optional; detect, verify operation and never assume |
| MediaProjection consent | Screen capture | Obtain per-session user consent; handle revocation and foreground-service lifecycle |
| Input hardware | Keyboard/mouse/controller | Device discovery is not a permission; injection remains separately capability-gated |

## Current-source notes

The current project already has `LivePermissions` for overlay, usage access, notifications, accessibility, phone state, Shizuku and root. It is a reader/state snapshot, not yet the complete registry/coordinator/repository framework described in the directive. The manifest currently declares broad package visibility and install-package access; justify each against the shipping distribution policy before release.

## Feature-specific rules

- **Overlay panel/HUD:** request overlay special access only when the user enables the overlay. Verify `Settings.canDrawOverlays` before adding windows.
- **Game detection:** Usage Access is a special app access; without it, foreground-game detection must report unavailable rather than infer a title.
- **Accessibility:** request only for a user-visible feature that genuinely needs it. Explain observed event scope and provide an immediate disable route.
- **Shizuku:** verify service, permission, binder and user-service readiness independently. No arbitrary shell command execution.
- **Recording:** request MediaProjection consent at the time of capture; declare the appropriate foreground service type/permissions for target SDK; stop on revocation.
- **Microphone/audio:** request microphone permission only when microphone capture is selected. Internal playback capture follows Android's capture policy and user consent; protected audio may remain unavailable.
- **DND:** require Notification Policy Access and verify it; do not silently change interruption settings.
- **Notifications:** POST_NOTIFICATIONS is runtime-gated on Android 13+.
- **Floating third-party apps:** use supported multi-window/PiP or app-provided mechanisms; do not promise arbitrary forced floating windows.

## Denial and revocation

Declining must leave the rest of the app usable. Show the exact blocked capability, why it is needed, how to grant it later and what remains functional. Re-check state when returning from Settings and before each privileged operation. On revocation, stop the affected feature, release held inputs, remove windows and record a diagnostic reason.
