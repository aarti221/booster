# PeakRide Final Feature Set

## Android
- Deep AMOLED black + Liquid/Frosty Glass UI architecture
- Adaptive glass density / Glass Lab
- Game detection and real launch intents
- LOCK -> GO -> LIVE cinematic launch sequence
- Original bundled PeakRide launch whoosh with independent sound toggle
- Live CPU/RAM/battery/thermal/refresh telemetry; gfxinfo frame telemetry when Shizuku is verified
- Real floating Game Turbo overlay service with draggable HUD
- Shizuku optional; core app remains usable without it
- Elevated Session defaults OFF and is persisted only when explicitly enabled
- Verified Shizuku Game Mode performance / standby-bucket operations
- One-time-per-game speed-profile compilation attempt in automatic elevated optimization
- Safe thermal gates; no disabling thermal protection, SELinux or trip points
- Gyro Center with live Android sensor data, sensitivity, reverse-axis preferences
- ADB & Elevated command reference and Wireless Debugging entry point
- Game profiles, diagnostics, reports and adaptive engine architecture

## Monetization
- FREE / PRO / ULTIMATE / OWNER model in core
- Rewarded ad: +4 hours premium per completed ad
- Maximum 2 completed rewarded ads per calendar day
- Failed/unavailable ads do not consume an attempt
- Rewarded time stacks from current expiry
- Displayed plans: ₹49/7 days, ₹99/15 days, ₹199/3 months, ₹999/lifetime
- Development owner coupon is hash-checked locally; production must move validation server-side
- Google official test AdMob IDs are used and must be replaced before publishing

## Safety / honesty
Unsupported OEM-specific GPU control, private-game input injection, universal game-mode control without elevated access, and arbitrary root sysfs writes are not faked.
