# PeakRide NEXUS 2.1.0 — release preparation

## Included in this source update

- Landscape Game Command Center now scans the installed-game library and presents selectable game cards.
- Selected game is shown separately from the foreground game. PeakRide itself being foreground while the command center is open is no longer presented as proof that no game is installed.
- Launch selected game uses the package launch intent and starts the floating HUD only when overlay permission is already granted.
- Game Center navigation buttons route to the Games, Boost, Gyro Center settings, and game library destinations.
- Performance action invokes only the existing allowlisted Android game-mode and standby-bucket operations through a connected Shizuku user-service. Each result is reported as applied or unavailable/failed.
- Restore action attempts to return Android game mode and standby bucket to standard/working-set values.
- Shizuku capability state now distinguishes Shizuku permission from a live shell Binder connection; the gfxinfo capability is unavailable until the user-service is actually connected.
- Added Settings → Update Center with Stable/Beta/Dev manifest selection, HTTPS-only release metadata and APK download, SHA-256 verification, and Android's explicit package-install confirmation.
- Version metadata prepared as 2.1.0 / versionCode 5.

## Not claimed as complete

- No GPU clock/voltage overclock, kernel tuning, thermal-limit bypass, or fabricated GPU/FPS telemetry is implemented.
- Actual FPS/frame-time data remains dependent on Android/Shizuku gfxinfo support and game visibility.
- Update publishing is not live: the owner must configure an HTTPS host, upload the signed APK and real manifest checksum, and preserve the same signing certificate used by installed builds.
- No APK was built in this environment because the Gradle 8.4 distribution could not be downloaded (`services.gradle.org` DNS/network unavailable).
- Runtime tests on physical devices remain required, including Realme GT 6T landscape, overlay permission, Shizuku binding, game launch, and package update.
