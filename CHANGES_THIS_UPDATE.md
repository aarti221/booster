# This update

Not compiled here (no Android SDK or Gradle plugins offline). Build with CI and test on a device.

## Bug fixes
- Bottleneck.kt: evidence text printed a literal "$temp"; now shows real values ("temperature high: 47°C"). Test: BottleneckEvidenceTest.
- LandscapeGameCenterScreen.kt: CPU/GPU cards 92dp -> 118dp, stat tiles 48dp -> 60dp, game cards 50dp -> 60dp, status text up to 6 lines.
- ShizukuManager.applyAndVerifyBoost: "Game Mode rejected (...)" replaced by a plain explanation when a game does not offer Performance mode.
- BoostScreen: subtitle reworded in plain language.

## Performance
- GlassPerformance.kt (new): measures real frame times (FrameMetrics) and lowers/raises an effect ceiling; one shared animation clock for all glass sweeps; settings switch "Adaptive smoothness".
- PeakGlassSurface / PeakCore / GlassGlow: animation phase is read in the draw phase, so it no longer recomposes every frame; per-card infinite transitions removed.
- MainActivity: handles configuration changes (no restart on resize/floating window).

## Edge panel and floating windows
- overlay/EdgePanel.kt (new): edge handle, swipe/tap opens a side drawer: boost, restore, live stats, open app, float app, list of apps to open in floating windows.
- overlay/FloatingWindows.kt (new): ActivityOptions.setLaunchBounds with capability detection. Needs freeform windows on the device and a resizable target app.
- Settings > Overlay: Edge Swipe Panel, side, Adaptive smoothness.

## Theme
- GlassSwitch rewritten: liquid pill toggle with stretch animation, gradient track, travelling glow, haptic tick.

## Rename
- Visible app name changed to "Nexos" (launcher label, screens, notifications, overlay). Application ID (peakride.peakride), Kotlin packages and the coupon format are unchanged so installed copies can still update.

## Real optimization on Apply Performance (landscape and edge panel)
- Clears cached background processes (am kill-all, safe kill only) and reports the RAM actually freed, measured before/after.
- Sets the system refresh-rate floor to the screen's maximum through Shizuku, reads the setting back to verify it, and says plainly if the phone ignores it.
- Existing Game Mode (only for games that support it) and Standby bucket steps stay.
- Restore resets the standby bucket and refresh rate. Shizuku service version bumped to 7 so the new shell operations load.
- Capability "Refresh-rate selection" is now SUPPORTED when the Shizuku shell is connected (was always yellow LIMITED).
