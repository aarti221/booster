# NEXOS Build Report

## Project configuration
- Application ID: `peakride.peakride` (preserved)
- Namespace: `peakride.android` (preserved)
- Kotlin: `1.9.25`, AGP: `8.3.2`, Gradle wrapper: `8.4`, `minSdk 23`, `compileSdk 34`, `targetSdk 34`

## Local Build Status
- `core-common` JVM 17 compilation (`kotlinc`) & standalone verification harness: **PASS**.
- `./gradlew test`, `./gradlew lint`, `./gradlew assembleDebug`: **BLOCKED** in local Termux environment because Android SDK (`ANDROID_HOME`) and Gradle 8.4 distribution are not installed locally.
- No `NEXOS_RELEASE.apk` was generated locally.

## CI / Next Build Environment
- `.github/workflows/peakride-apk.yml` is configured for `ubuntu-latest` with Java 17, Android SDK `platforms;android-34` + `build-tools;34.0.0`, running `./gradlew test :android-app:lintDebug :android-app:assembleDebug --no-daemon`.
