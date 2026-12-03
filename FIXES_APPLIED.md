# PeakRide UI and Game Space fixes

Changes in this patch:
- Fixed the root cause of navigation appearing unresponsive: SettingsHub was being laid out over every destination whenever no settings subpage was selected. It is now visible only on the SETTINGS destination.
- Increased the bottom navigation's allocated height and made each tab occupy an equal, full-height touch target; tab taps now provide haptic feedback.
- Improved game discovery for installed titles whose Android app category/FLAG_IS_GAME metadata is missing, using conservative title/package matching and the existing game-engine library fallback.
- Replaced generic game tiles with the installed app's actual launcher icon where Android provides it.
- Reworked the floating overlay into a draggable, expandable Game Space HUD with live metrics, configurable metric visibility, an Open App shortcut, and a Hide HUD action.
- The overlay service now samples telemetry while the game is in the foreground instead of depending on MainActivity remaining visible.
- Removed the premium-only gate from the basic overlay service so the basic floating HUD can be used after granting Android's overlay permission.
- Added a navigation instrumentation test for the five current destinations.

Build status:
- Source changes are applied.
- A fresh APK could not be compiled in this environment because the Gradle 8.4 wrapper distribution was not cached and outbound access to services.gradle.org was unavailable.
- The pre-existing APK has intentionally been omitted from this patched source archive so it is not mistaken for a newly fixed build.
