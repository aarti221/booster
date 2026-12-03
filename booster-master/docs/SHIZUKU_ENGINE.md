# SHIZUKU ENGINE

Optional privileged backend for advanced controls on supported devices.

## Current state
- `ShizukuManager` verifies Shizuku service + permission + binder; binds `PeakShellService`
  (Shizuku user service process, shell/root identity).
- Capability matrix built only after verified connection: currently diagnostic-only
  (`shizuku`, `telemetry.gfxinfo` = LIMITED).
- `PeakShellService` allowlists typed operations (e.g. `dumpsys gfxinfo <pkg> framestats`), validates
  package identifiers, enforces timeout, fails closed.
- Not treated as root; not unlimited access.

## Required before advanced controls
- Capability scanner producing the full capability matrix.
- Performance/process/memory/display/thermal/game controllers behind a verified backend.
- Optimization pipeline: detect → select → validate safety → apply → verify → measure → keep/rollback.

## Never
- Blindly execute `setprop`, governor changes, undocumented OEM hacks, thermal disabling, destructive cache clearing.
- Claim Shizuku support that was not actually detected.
