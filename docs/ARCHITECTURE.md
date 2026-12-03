# PeakRide Architecture

## Core Philosophy
"Optimize the workload, not blindly optimize the phone/PC."
Maximum sustainable performance > unstable peak benchmark numbers.

## Platform Support
- Android 6.0 (API 23) through Android 17
- Modern Windows desktop systems

## Shared Intelligence (core/)
- Telemetry model with adaptive sampling frequency
- Device Performance Profile (CPU/GPU/RAM/storage/display/thermal/battery/OEM/APIs)
- Capability model with states: SUPPORTED, LIMITED, UNAVAILABLE, REQUIRE_SHIZUKU, REQUIRE_ROOT, DEVICE_SPECIFIC, WINDOWS_ONLY
- Adaptive Performance Engine (measure → analyze → detect bottleneck → check capabilities → generate candidates → validate safety → rank → apply → verify → measure → keep/rollback → learn)
- Smoothness Engine (frame pacing, input latency, consistent feel)
- Visual Quality Engine (auto-reduce effects under thermal/UI/game pressure)
- Game Detection + Game Profiles
- Performance Advisor with evidence and confidence scoring
- Session Reports + Transparent performance score
- Safety primitives: watchdog, emergency restore, rollback, optimization history

## Platform-Specific Layers
- Android: Compose UI, Kotlin Coroutines/Flow/StateFlow, ViewModel, Room, DataStore, runtime API guards, Shizuku integration, root (optional)
- Windows: Kotlin/JVM diagnostics prototype; JDK system CPU/RAM readings and best-effort current display/storage scan. No desktop UI or game optimization backend yet; see [WINDOWS.md](WINDOWS.md).

## Architecture Levels
Level 0: Normal app, no advanced permissions
Level 1: Standard Android/Windows capabilities
Level 2: Special permissions (overlay, usage access, etc.)
Level 3: Shizuku backend
Level 4: Root/admin (optional)

## Build Phases (29 total)
PHASE 1-2: Foundation (repo, CI, architecture, capability model, entitlement)
PHASE 3-4: Android + Windows diagnostics
PHASE 5-14: Telemetry, FPS/frame-time, Smoothness, Display/refresh, Adaptive Performance, Thermal/Battery, Memory, Game Detection/Profiles, Advisor, Reports
PHASE 15-16: Shizuku backend + Maximum Performance Engine
PHASE 17: Root backend (optional)
PHASE 18-20: Overlay, Input, Gaming Call Mode
PHASE 21: Windows optimization backend
PHASE 22: Learning engine
PHASE 23: Visual Lab + full UI
PHASE 24: Permission system
PHASE 25: Accessibility
PHASE 26-27: Compatibility testing + Security audit
PHASE 28: Overhead reduction
PHASE 29: Release packaging

## Key Principles
- Capability-first: never assume a feature exists
- Transactional optimizations: snapshot → apply → verify → monitor → keep/rollback
- Safety priority: hardware safety > system stability > game stability > thermal stability > frame pacing > sustained FPS > battery > peak benchmark
- No placebo: no fake RAM boosters, fake FPS, fake telemetry, fake permission states
- Adaptive quality: visual effects reduce under load; responsiveness never sacrificed
- Privacy-first: telemetry local by default; no uploads without explicit consent
