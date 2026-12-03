# Feature merge map

This is a selective feature merge, not a feature-for-feature port. The goal is one stable Android app with overlapping, useful capabilities and fewer risky controls.

| Source project | Selected capability | AETHER implementation | Decision |
|---|---|---|---|
| NEXOS / PeakRide | Adaptive performance engine | Capability-aware decision and verified transaction pipeline | Included |
| NEXOS / PeakRide | Shizuku shell and permission checks | Optional Shizuku UserService with fail-closed diagnostics | Included |
| NEXOS / PeakRide | Thermal and battery intelligence | Android thermal status + sensor reads where accessible | Included |
| NEXOS / PeakRide | Session reports and overlay | Session manager, reports and optional overlay | Included |
| CatSmoker | Game library and per-game workflow | Installed-game detection, launch and profiles | Included |
| CatSmoker | FPS / frame-time diagnostics | gfxinfo and SurfaceFlinger telemetry with honest unavailable state | Included |
| CatSmoker | Wuthering Waves awareness | Known package detection and game profile support | Included |
| Game Booster | CPU / RAM / thermal monitoring | Live telemetry collector and dashboard | Included |
| Game Booster | Shizuku session operations | Allowlisted Android Game Mode / standby operations | Included, verified and reversible |
| Game Booster | Aggressive process killing | Background cleanup is opt-in and disabled by default | Restricted for safety |
| CatSmoker | Device spoofing / crosshair / game file patches | Not part of this build | Excluded |
| All | CPU governor, GPU clock and thermal trip-point forcing | Not supported on ordinary Shizuku shell and unsafe to pretend otherwise | Excluded |

## Deliberate behavior changes

- The Boost button no longer kills background apps automatically.
- `memory.autoClean` defaults to `false`.
- Telemetry sampling is reduced from 1 second to 2 seconds while AETHER is foregrounded, to reduce needless shell calls and battery overhead.
- Any unavailable OEM metric remains unavailable; no synthetic FPS or GPU load is shown as measured data.
