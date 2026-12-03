# NEXOS Build Report — Initial Attempt

- Build root: `booster-master/` (outer project)
- Command: `./gradlew :core-common:test :android-app:assembleDebug --no-daemon`
- Java: OpenJDK 21.0.12
- Gradle wrapper requested: 8.4
- Android SDK environment: `ANDROID_HOME` unset
- Result: **NOT BUILT**
- Failure: wrapper attempted to fetch `https://services.gradle.org/distributions/gradle-8.4-bin.zip`; network name resolution failed with `java.net.UnknownHostException: services.gradle.org`.
- APK path: none
- Version in source: `2.1.0` / versionCode `5`
- Application ID: `peakride.peakride` (preserved)
- Signing: not performed

Do not distribute an APK based on this report. Re-run the build on a machine/CI runner with Gradle distribution and Android SDK dependencies available. Record actual test, signing and install outcomes there.
