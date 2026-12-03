# GAME PROFILES

Game detection, profiles and learned sessions.

## Current state
- `GameDetector` interface + Android implementation (`AndroidGameDetector`): Usage Access-based
  foreground detection, known-game catalog, `CATEGORY_GAME`, honest `null` when unavailable.
- `GameProfile` model with target FPS / preferred refresh / FPS stats / bottleneck / learned profile.

## Not implemented yet
- Persisted per-game learning, learned optimization profile storage, auto-launch adaptive stack.
- PeakRide-integrated games with HOT/WARM/DISTANT/COLD memory tiers.

## Never
- Invent FPS numbers, fake game detection, or control third-party game internals without platform
  capability (e.g. arbitrary NPC/asset forcing).
