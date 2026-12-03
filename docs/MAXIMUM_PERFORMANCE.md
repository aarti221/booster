# MAXIMUM PERFORMANCE ENGINE

PeakRide's Maximum Performance Engine is the adaptive decision pipeline behind the
"Maximum Performance" feature (`MAXIMUM_PERFORMANCE`, tier `ULTIMATE`).

## Current state
Decision pipeline (`peakride.core.adaptive.AdaptiveEngine`, `peakride.core.performance.BottleneckAnalyzer`)
is implemented and JVM-tested. It performs:

Measure → Analyze → Detect bottleneck → Check capabilities → Generate candidates → Safety → Rank → Apply → Measure → Keep/Rollback → Learn → Repeat

## Implemented today
- Bottleneck classification with confidence (`Bottleneck` enum + `BottleneckAssessment`).
- Candidate optimization IDs gated through the capability matrix.
- Transaction semantics via `peakride.core.safety` (`SafetyGuard`, `Watchdog`, `OptimizationTransaction`).

## Not implemented yet (must not fake it)
- Real executor that runs ranked candidate stacks through the per-platform optimization backend.
- Measure-after-apply loop feeding keep/rollback decisions.
- Learning integration feeding the next decision.

No optimization is applied or claimed until the full loop exists. Until then, the engine reports
candidates only and never fabricates improvements.
