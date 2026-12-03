# Shizuku telemetry fix + in-app shell terminal

Symptom: Shizuku permission granted, but fps / frameTimeMs / cpuUtilPercent / gpuUtilPercent were "unavailable".

Root causes found
1. The "SHELL" badge only checked Shizuku permission (`isAvailable`), not whether the user service
   actually connected (`shellReady`). It showed SHELL while the service was down.
2. `bindShell()` set `shellBinding = true` and never reset it if the service process died before the
   callback, so it was never retried.
3. No Shizuku binder / permission listeners, so a late Shizuku start was not noticed.
4. fps used only `dumpsys gfxinfo`, which has no data for games (they draw to their own surface).
5. GPU was hard-coded to null and never read.

Changes
- PeakShellService / IPeakShell.aidl: added `execute()` (terminal), `info()`, ops `gpu.busy` and `sf.latency`.
- ShizukuManager: service version 2 (forces Shizuku to restart the old service), bind timeout + retry,
  listeners, `lastError`, `statusLine()`, `restartShell()`, `runTerminal()`.
- FrameStatsCollector: SurfaceFlinger latency fallback.
- AndroidTelemetryCollector: GPU util from kgsl counters.
- AdvancedSettings: badge now reflects the real service state.
- New Settings -> Shell Terminal screen (disabled until armed).

## Round 2: sensors, verified boost, thermal overlay
- New service op `sensors`: CPU/GPU frequency, CPU/GPU/skin temperatures (thermal zones), disk throughput.
  Values show in the Performance diagnostics list and the overlay (CPU TEMP, GPU TEMP, CPU CLK, GPU CLK).
- Boost now reads back game mode (`cmd game mode <pkg>`) and standby bucket (`am get-standby-bucket`) and
  reports "verified" only when the system confirms it.
- Overlay shows a red "THERMAL LIMITING" banner when Android reports thermal status 2 or higher.
- Shell service version 5.

## Round 3: Shizuku status + GPU sources
- Device screen showed Shizuku "Unavailable" while the shell was connected: the capability scan ran once at
  launch and only checked permission+binder. It now waits (up to 4 s, off the main thread) for the shell
  service and re-scans automatically whenever the service connects/disconnects (`ShizukuManager.shellState`).
  Shizuku, Game Mode and Active standby rows now follow the real shell state.
- GPU load: `PeakShellService.readGpuBusy()` tries Adreno, Samsung, Mali, MediaTek and devfreq counters.
  If none is readable it falls back to ESTIMATES (`gpu.source=estimate:trans_stat` = time above lowest GPU
  frequency since last sample; `estimate:frequency` = current frequency position). Estimates are labelled
  in `ShizukuManager.gpuSource`, never reported as a measured counter.
- Shell service version 6 (forces Shizuku to restart the old service).

## Round 4: Landscape Game Command redesign
- Wide CPU and GPU live-load panels (big %, load bar, MHz/temp, rolling 60-sample graph). GPU shows a
  MEASURED / ESTIMATE / UNAVAILABLE badge.
- Fixed clipped/wrapping text ("System load" per-letter wrap, cut-off TEMP, wrapped RESCAN LIBRARY): single-line
  `ActionChip` buttons, ellipsised names, safe-area insets, compact stat chips (FPS, FRAME, BATTERY, RAM).
- Ambient cyan/violet background glow; load colour turns amber at 75% and red at 90%.
