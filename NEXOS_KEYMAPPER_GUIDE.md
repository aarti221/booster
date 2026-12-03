# NEXOS Keymapper Guide — Implementation Status

## Existing state

The audited source contains an Input Settings screen and Android input-device references, but no complete keyboard/mouse/controller-to-touch mapping runtime or mapping editor. The first NEXOS implementation must not label these partial settings as a working keymapper.

## Required architecture

1. Native input diagnostics: enumerate Android `InputDevice` instances, source classes, key ranges, motion ranges, descriptors and hotplug events.
2. Shared mapping model: versioned profile, source device identifier, input code/axis, output action, normalized coordinates, sensitivity/dead zone, activation/release behavior and profile ID.
3. Mapping editor: separate Edit/Play modes; normalized coordinates; safe bounds/insets; undo/redo; validation; persistence.
4. Backend contract: capability detection, authorization verification, submission, release, disconnect handling, error reporting and shutdown.
5. Device profiles: keyboard, mouse and controller layouts; never assume all HID devices share one button layout.
6. Runtime safety: deduplicate events, order down/up correctly, release all held virtual actions on disconnect, game exit, service death or emergency stop.

## Modes

- **Native Input Mode:** observe and report connected hardware; preserve the game's native input path. Do not inject or intercept unless a specific supported feature requires it.
- **Touch Mapping Mode:** only enable when an actual backend has been verified for this device/API and use case. Accessibility gesture APIs are not a high-frequency multi-touch gaming API. Shizuku alone does not grant unrestricted input injection. Root remains optional and device-specific.

## Import/export

Use versioned JSON or another explicit schema, strict bounds/type validation, known action allowlists, maximum mapping counts and coordinate validation. Never execute commands or code from a profile. Migrate old profiles transactionally and retain a backup on failure.

## Test gate

Unit-test coordinate normalization, transforms/insets, sensitivity, dead zones, event ordering, duplicate suppression, profile validation/migration and emergency release. Hardware-test wired/Bluetooth keyboard, mouse, Xbox-style, PlayStation-style and generic HID controllers. Mark untested hardware as not tested. Do not bypass anti-cheat or game security.
