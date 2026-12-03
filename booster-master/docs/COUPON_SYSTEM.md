# COUPON SYSTEM

Coupon manager with HMAC-SHA256 hashed codes, coupon lifecycle, redemption states, owner coupon
handling, production server-side validation.

## Current state
- `CouponManager`, `Coupon`, `CouponType`, `CouponStatus`, `RedeemResult`, `CouponCodes`
  (salted HMAC-SHA256 + SecureRandom generation) implemented and JVM-tested in shared core.

## Not implemented yet
- Server-side redemption backend; persisted redemption store; protected dev-secret owner coupon
  delivery; production integration.

## Never
- Store plaintext codes; embed usable production owner coupon in client/source/docs; use predictable codes.
- Treat editable local subscription flags as truth.
