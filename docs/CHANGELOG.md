# CHANGELOG

## Unreleased
- Add MacroEngine (recording/playback validation) and tests (macro, BlueStacks-style).
- Wire OptimizationEngine + AdaptiveLoop into Android adaptive adapter (fail-closed apply).
- Full futuristic UI/UX redesign (AMOLED + cyan/violet, glass depth, no fake data):
  - New peakride.android.ui.design system: PeakBackground, PeakRideHeader, StatusIndicator/StatusPill, TelemetryCore, LivePerformanceGraph, MetricPod, GameIntelligenceCard, PerformanceAdvisorCard, GameCard, DiagnosticModule.
  - Redesign Home dashboard: command header, hero TelemetryCore with live dial + scanning + idle READY state, live FPS graph (peak/min), 9 telemetry pods, game intelligence, PeakRide Intelligence advisor, quick actions.
  - Floating glass bottom navigation.
  - Redesign Game Library into premium launcher cards; redesign Diagnostics/Performance into system scan + diagnostic modules + honest score.
  - Lightweight animations; responsive Compose layout; no invented measurements; no removed functionality.
- Foundation, shared core, entitlement+coupon, Android scanner, docs, CI.
- Fail-closed root optimization apply path (no fake applied state).
- Add OptimizationEngine transaction (apply/verify/keep/rollback) and AdaptiveLoop
  (decide -> optimize -> keep/rollback -> learn with outcome recording).
- Add shared engine tests: safety, thermal, memory, frame-time, network, learning, refresh, visual quality, performance scorer, optimization engine, adaptive loop.
- Add missing PeakRide docs: MAXIMUM_PERFORMANCE, SHIZUKU_ENGINE, OPTIMIZATION_ENGINE, GAME_PROFILES, MONETIZATION, COUPON_SYSTEM, TESTING.
- Add monetization, subscriptions, coupons agent skills.
- Complete AGENTS.md with architecture/shizuku/root/ui/monetization/security rules.
- CI fixes: pass QuickAction primary flag (HomeScreen), guard NotificationManager behind API 24, guard Process.waitFor/destroyForcibly behind API 26.
- Add MacroEngine (recording/playback validation) and tests (macro, BlueStacks-style).

