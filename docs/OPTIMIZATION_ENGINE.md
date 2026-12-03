# OPTIMIZATION ENGINE

Every optimization must answer: what does it change, why should it help, what capability enables
it, how is it verified, how is improvement measured, how is it rolled back?

## Current state
- Transaction model: snapshot → validate capability → apply → verify → monitor → commit, or rollback.
- Safety priority: hardware safety → system stability → game stability → thermal stability → frame
  pacing → sustained FPS → battery efficiency → peak benchmark.
- Allowlisted candidate operations only; safety features never paywalled.

## Not implemented yet
- Platform executor wiring that consumes ranked optimization candidates and runs the transaction
  per platform (Android via Shizuku/root/Game Mode, Windows via admin APIs).
- Real keep/rollback learning loop.

## Never
- Run arbitrary commands; blind tweaks; thermal protection disabling; placebo optimizations.
