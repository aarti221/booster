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
