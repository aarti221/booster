# TESTING

Coverage required: capability detection, device profiles, bottleneck detection, optimization,
rollback, thermal safety, memory, display, refresh, game detection, session recording, scoring,
permissions, Shizuku, root, unsupported OEM, old/new Android, Windows, subscription, feature gates,
coupons, owner entitlement.

## Current state
- JVM unit tests in `core-common` (engines, entitlement, coupons, benchmark, versions).
- Android instrumentation (emulator) + lint + build CI.
- Windows JVM tests.

## Not implemented yet
- Shizuku execution/rollback/reboot test matrix, thermal-emergency test, UI a11y/screenshot matrix,
  full compatibility matrix (Android 6–17), owner entitlement simulation matrix.

## Never
- Fake telemetry/permissions/optimizations/benchmark results; skip safety tests.
