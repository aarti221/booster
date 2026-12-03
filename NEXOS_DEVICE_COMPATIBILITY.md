# NEXOS Device Compatibility

## Declared Android range
- Minimum SDK: 23 (Android 6.0) in the supplied Gradle configuration.
- Compile SDK: 34.
- Target SDK: 34.
- Android 10+ APIs are guarded where required; OEM restrictions can differ.

## Primary requested target
Realme GT 6T / Android 16 / Realme UI 7 / stock non-rooted: **NOT TESTED** in this build environment. No compatibility certification is made.

## Expected constraints
- Overlay, usage access, notification access, accessibility and DND are user-controlled settings.
- Background process and foreground-service policies vary across OEM builds.
- GPU utilization and FPS may not be available through public APIs.
- Touch injection is not guaranteed for ordinary third-party apps.
- Shizuku availability depends on user setup and active authorization; it is not root.
- Controller axes and button layouts must be discovered from each device.

## Verification required
Install, launch, grant/revoke permissions, attach real keyboard/mouse/controller, test overlay lifecycle, record a MediaProjection session, and exercise thermal/battery/network telemetry on the physical target.
