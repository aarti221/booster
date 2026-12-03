# NEXOS Changelog — Initial Migration Pass

## 2026-12-03 — Source audit and visible rebrand

- Inspected the supplied ZIP and selected the outer `booster-master/` as the canonical project root.
- Recorded the nested project copy and its Android build/manifest differences; retained it unchanged.
- Added NEXOS source audit, architecture, permission intelligence, capability matrix, keymapper guide, gaming panel guide, device compatibility, test report, build report and changelog documents.
- Changed Android launcher/app display label to NEXOS.
- Changed the main Compose header wordmark to NEXOS and added the requested tagline.
- Updated primary accent token to electric blue and overlay handle branding to NEXOS.
- Preserved package namespace, application ID, module layout, existing screens, overlay, telemetry, Shizuku and storage code.
- Build not verified because Gradle 8.4 could not be downloaded in the environment; no APK generated.
- Updated remaining user-facing PeakRide text in Android Kotlin string literals to NEXOS; retained the legacy coupon input prefix and established Gradle update-property name for compatibility.
