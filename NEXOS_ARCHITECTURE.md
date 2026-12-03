# NEXOS Architecture (Initial Migration Plan)

## Existing architecture to retain

The outer project remains a Kotlin multi-module Gradle build: `android-app` is the Android/Compose shell, `core-common` owns platform-independent engines and models, and `windows-app` remains a separate platform module. Keep `peakride.android` namespace and `peakride.peakride` application ID during the NEXOS rebrand to protect installed-app identity and update continuity.

## Target logical boundaries

- **app/ui:** Compose navigation, NEXOS design system and screens.
- **compatibility:** device/API/OEM capability registry and diagnostics.
- **permissions:** permission registry, state repository and contextual request coordinator.
- **sessions:** game detection adapter, session state machine and cleanup coordinator.
- **overlay:** edge handle, swipe panel, HUD and window lifecycle.
- **keymapper:** input device discovery, normalized mapping model, editor, profiles and backend abstraction.
- **monitoring:** telemetry providers with value/unit/time/source/availability metadata.
- **network:** local gateway and internet endpoint diagnostics.
- **recording:** MediaProjection lifecycle and foreground-service integration.
- **storage:** versioned local persistence and validated import/export.
- **diagnostics:** structured failure events and recovery outcomes.

These are logical boundaries, not a mandate to create Gradle modules. Add source packages/modules only where they reduce coupling.

## Key interfaces (planned)

- `CapabilityProvider`: returns a diagnostic record, never an assumed boolean.
- `PermissionStateRepository`: reads current system state on demand and after settings return.
- `GameSessionCoordinator`: owns `IDLE → GAME_DETECTED → INITIALIZING → ACTIVE/PAUSED → STOPPING → IDLE`, with `ERROR` recovery.
- `InputDeviceRepository`: observes Android `InputDevice` add/remove/change events and reports device sources/capabilities.
- `InputBackend`: initializes, verifies support/authorization, submits permitted actions, releases held actions, reports errors and shuts down.
- `TelemetryProvider<T>`: returns timestamped readings with source and availability.
- `RecordingController`: owns consent token, MediaProjection, foreground service and revocation cleanup.

## Safety and reliability invariants

1. Unsupported is not permission-required; permission-required is not temporary failure.
2. No touch injection is inferred from overlay permission or Shizuku presence.
3. Native input is preferred where the game/device supports it; do not duplicate or intercept unnecessarily.
4. Every mapping backend has an emergency release path and disconnect cleanup.
5. No game anti-cheat bypass, arbitrary shell, hidden privileged operation or undocumented OEM assumption.
6. Sampling and overlays are disabled when the relevant feature/session is inactive.
7. Every metric carries its source and timestamp; stale data is not presented as live.
8. Keep hardware thermal safeguards and existing transactional rollback behavior.

## Migration strategy

Implement adapters around existing `CapabilityScanner`, `LivePermissions`, `AndroidGameDetector`, `FrameStatsCollector`, telemetry adapters, Shizuku manager, overlay service and shared-core models. Do not duplicate those components before determining whether an adapter is sufficient. Persisted schemas and package identity remain stable until an explicit migration is tested.
