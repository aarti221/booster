# PeakRide NEXUS 2.0 — Stage 1 Shizuku foundation patch

## Source inspected
`booster-master.zip` supplied for this task. Android application source is under `android-app/src/main/java/peakride/android/`.

## Changes made
- Separated Shizuku permission/binder availability (`isAvailable`) from the actual PeakRide user-service connection (`shellReady`).
- Added guarded bind-in-flight tracking so repeated permission refreshes do not issue duplicate user-service binds.
- Added binder disconnect, binding-death, and null-binding handling; stale shell binders are cleared.
- Added state listeners for connection state transitions.
- Capability scanning no longer treats Shizuku permission alone as a connected elevated shell. Game Mode and standby capabilities remain `LIMITED` until a shell exists and are still verified by actual command result when invoked.
- MainActivity performs a bounded follow-up capability scan after the asynchronous shell connection completes, avoiding a stale initial capability matrix.
- Permission Centre and ADB settings now distinguish permission granted from shell connected.
- Shell process output is drained concurrently with process waiting to avoid pipe-buffer deadlocks on larger `gfxinfo` output.
- Shell command execution now uses a bounded worker wait and returns a timeout error instead of assuming a command succeeded.
- Added a typed `identity` probe operation to the service command catalog for future connection diagnostics; no arbitrary command execution was introduced.

## Advanced Manual Mode policy
Advanced mode exposes only individually allowlisted, reversible controls and reports each command's actual result. It does not disable thermal protections, SELinux, Android security controls, or OEM safety limits; it does not claim CPU/GPU overclocking or unsupported hardware controls.

## Verification
- Source-level inspection and targeted edits completed.
- Gradle compile attempted with `./gradlew :android-app:compileDebugKotlin --no-daemon`.
- Compilation could not start because the environment could not resolve `services.gradle.org` to download Gradle 8.4 (`UnknownHostException`).
- No APK is claimed as built or device-tested. Run the build and test on a machine with Gradle/Android SDK dependencies available, then validate on the target phone with Shizuku running.
