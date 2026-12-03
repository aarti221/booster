# NEXUS Landscape Game Center update

## What changed
- The landscape command center now scans the installed game library and shows horizontally scrollable game launch cards.
- When PeakRide itself is foreground, it no longer presents `No game detected` as though the detector failed. It explains that Android foreground-app detection sees PeakRide while PeakRide is open, and offers games to launch.
- Launching a game from the landscape library uses the real package launch intent and starts the floating overlay service only when the user has granted overlay permission and enabled the Gaming Overlay setting.
- Added a direct route to Android's Display-over-other-apps settings when that permission is missing.
- Metric labels distinguish measured frame data from unavailable frame access.

## Important Android behavior
Android's UsageStats foreground event reports the app currently on top. While the user is looking at PeakRide's own full-screen landscape command center, a different game cannot simultaneously be the foreground app. The game must be launched from the library (or the user must return to PeakRide after leaving the game) for the launcher and overlay flows to make sense. The floating overlay service performs its own telemetry sampling after PeakRide's Activity goes to the background.

## Remaining verification
- Build with the project's configured Gradle 8.4 distribution and Android SDK.
- Test game list visibility on Android 13–16, including OEM package visibility behavior.
- Test overlay permission granted/denied and service startup on a physical device.
- Verify frame diagnostics with Usage Access and Shizuku separately; FPS/frame time remain unavailable when Android does not expose the data.
