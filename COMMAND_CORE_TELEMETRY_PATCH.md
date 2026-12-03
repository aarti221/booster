# PeakRide Command Core + telemetry patch

## What changed

- Added an embedded terminal panel to Performance / Diagnostics.
- The terminal accepts only a small allowlisted, read-only vocabulary: `help`, `status`, `inspect`, `cpu`, `foreground`, and `gfxinfo <package.name>`. It does not execute arbitrary shell text, pipes, redirects, scripts, or destructive commands.
- Added a Shizuku-backed foreground-activity diagnostic using a fixed `dumpsys activity activities` invocation. The returned package is checked against PeakRide's installed-game detector before being used for frame collection. This gives foreground detection a Shizuku fallback when Usage Access is not granted.
- Added aggregate CPU counter diagnostics and corrected Linux `/proc/stat` accounting so guest/guest_nice are not double-counted.
- Made the gfxinfo PROFILEDATA parser more tolerant of OEM header spelling and non-data lines before the header; median frame time now uses the true even/odd median.
- Kept unavailable telemetry as unavailable. GPU utilisation, clocks and temperatures are not fabricated.

## Existing automatic optimization

The existing Elevated Session flow remains the automatic optimization path. It uses PeakRide's allowlisted Game Mode / app-standby / speed-profile commands when supported. This patch does not add arbitrary sysfs writes, kernel overclocking, thermal-limit bypasses, or undocumented vendor controls.

## Important limits

- Shizuku permission and a connected Shizuku user-service Binder are separate states. The terminal displays both.
- Android `dumpsys gfxinfo` does not expose a usable frame timeline for every game engine or rendering path. Some games render through surfaces for which this source may return no frame rows; those games need a separate device/OEM frame source.
- CPU utilisation is delta-based. The first sample establishes a baseline; a later sample is needed to calculate a percentage.
- This patch has not been built or run on a physical Realme GT 6T. Gradle could not download its wrapper distribution in this environment (network unavailable), so a successful Android compile/APK is not claimed.

## Device verification steps

1. Open PeakRide > Performance / Diagnostics > Command Core.
2. Run `status`; verify the shell service reports CONNECTED.
3. Run `inspect`; confirm the model and Android API match the phone.
4. Run `cpu` twice, at least one second apart. Compare the aggregate counters; the dashboard CPU percentage should populate after sampling.
5. Launch a game and run `foreground`; it should return that game's package.
6. Run `gfxinfo <returned.package>` and inspect whether the device returns a `PROFILEDATA` block with frame-completion timestamps.
7. If foreground works but gfxinfo has no frame rows, the remaining FPS limitation is the device/game rendering path, not the game detector.
