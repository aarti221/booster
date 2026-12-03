# Build validation status

Validated in the preparation environment:

- ZIP archive integrity: PASS (`unzip -t`).
- Project structure and key Gradle/manifest/workflow references: PASS.
- Shared `core-common` Kotlin/JVM sources compiled with Kotlin compiler targeting JVM 17: PASS (warnings only; no compile errors).
- Safety defaults checked: automatic background-app cleanup defaults to OFF; Boost no longer triggers cleanup unconditionally.

Not validated in this environment:

- Full Android Gradle build, Android lint and APK generation. The Gradle wrapper could not download Gradle 8.4 because this environment had no DNS/network access (`UnknownHostException: services.gradle.org`).
- Installation/runtime behavior on the Realme GT 6T, including ColorOS-specific Shizuku, SurfaceFlinger and GPU telemetry access.

The GitHub Actions workflow performs the Android SDK setup, unit tests, lint and debug APK build. A successful CI run is the next required build verification; device compatibility still requires a real-device session test.
