# NEXOS Gaming Swipe Panel Guide — Implementation Status

## Existing state

The source has `PeakRideOverlayService`, a foreground overlay with a draggable handle/toggle and telemetry panel. It is not yet the requested edge-inward swipe panel with category navigation, per-game settings and full tool integration.

## Target behavior

- Start only when enabled and an eligible game session is active.
- Require and verify overlay access before window creation.
- Support configurable left/right edge, handle dimensions, transparency and sensitivity.
- Use a lightweight gesture detector; do not consume system navigation or emergency gestures.
- Provide compact/expanded layouts and categories: Performance, Monitoring, Keymapper, Network, Floating Tools, Recording, Convenience and Automation.
- Each item must display actual capability and permission state; unsupported actions must be disabled with an explanation.
- Stop collectors and remove windows on session exit, permission revocation, screen lock where appropriate, process teardown and service failure.

## Rendering/performance

Use event-driven updates where practical. Keep sampling frequency bounded and configurable. Avoid rebuilding the entire panel for each metric sample. Pause hidden widgets and release handlers when closed. Test touch pass-through/focus behavior on real OEM firmware.

## Current limitation

The existing overlay refresh loop samples once per second. That is a HUD refresh, not proof of a high-frequency game monitoring or edge gesture subsystem. Preserve it until a replacement passes regression tests.
