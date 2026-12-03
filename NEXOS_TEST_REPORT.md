# NEXOS Test Report

## Executed in this environment
- Compiled all `core-common/src/main/kotlin` sources with `kotlinc` targeting JVM 17: **PASS** (exit code 0).
- Standalone Kotlin verification harness (`nexos_verify.jar`) executed via `java -jar`: **PASS (7/7 groups)** covering:
  1. `CoordinateMapper` & `DisplayViewport` inset-aware round-trip
  2. `MouseMath` dead-zone & smoothing + `AnalogMath.applySensitivityCurve`
  3. `PermissionManager` settings-flow tracking & status recording
  4. `GameProfileDocument` v1 -> v2 schema migration & validation
  5. `SessionCoordinator` lifecycle (`IDLE -> ACTIVE -> PAUSED -> ACTIVE -> IDLE`) & guaranteed resource cleanup
  6. `MappingRuntime` hold/toggle/release & `releaseAll()`
  7. `AutomationEngine` rule evaluation & `NetworkDiagnostics` summary
- Added `NexosReleaseTests.kt` under `core-common/src/test/kotlin/peakride/core/implementation/`.

## Not executed (Blocked by environment)
- `./gradlew test`, `./gradlew lint`, `./gradlew assembleDebug`: **NOT EXECUTED** (no local Android SDK `platforms;android-34` / `build-tools;34.0.0` or cached Gradle 8.4 distribution in this Termux environment).
- Android instrumentation/UI tests (`NavigationTest.kt`) and device tests (Realme GT 6T, Android 16, Realme UI 7): **NOT TESTED**.
