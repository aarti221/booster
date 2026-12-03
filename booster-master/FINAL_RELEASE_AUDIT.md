# PeakRide 1.1.0 — Final Release Audit

## Included
- Android + Windows source
- Deep AMOLED / Liquid Glass / Frosty Glass UI system
- Portrait UI + dedicated landscape Game Command Center
- Real Android game detection and launch intent
- LOCK → GO → LIVE launch cinematic and original PeakRide whoosh
- Launch animation and sound settings
- Optional Shizuku elevated session; app remains usable without Shizuku
- ADB & Elevated settings and allowlisted elevated operations
- Adaptive optimization pipeline and automatic optimization when explicitly enabled
- Android Game Mode performance attempt on supported Android versions
- Active standby bucket attempt
- One-time speed-profile compilation per game/session
- Real telemetry pipeline including FPS/frame time where supported, CPU/RAM/temperature/refresh and network probe
- Real sensor-based Gyro Center
- Floating Game Turbo overlay with live telemetry
- Thermal safety and fail-closed behavior
- Premium entitlement architecture
- Rewarded premium: +4 hours per completed ad
- Rewarded premium: maximum 2 completed ads per local calendar day
- Rewarded ad failures do not consume an attempt
- Pricing catalog: ₹49/7d, ₹99/15d, ₹199/3mo, ₹999/lifetime
- Development owner coupon hash
- In-app update download + SHA-256 verification + native installer handoff
- Game profiles, diagnostics, reports, visual lab and capability matrix

## Deliberate platform limitations
- Standard Android apps cannot universally inject modified gyro values into another game's private sensor stream.
- GPU telemetry is reported only when the device/API exposes it; PeakRide does not fabricate GPU numbers.
- Normal Android apps cannot silently install their own APK update; the native package installer remains user-confirmed.
- Paid checkout is a catalog until a real Play Billing/backend product configuration is supplied.
- Production owner coupons and paid entitlements should be server validated; the bundled coupon is development-only.

## Build verification
The source was statically audited and packaged. Full Gradle compilation could not be completed in the execution environment because the Gradle 8.4 distribution download was unavailable (DNS/network restriction).
