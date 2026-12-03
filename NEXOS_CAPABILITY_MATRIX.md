# NEXOS Capability Matrix (Source-Audit Baseline)

Statuses below describe source support, not a verified result on the Realme GT 6T. Runtime state must be detected on-device.

| Capability | Source baseline | Limitation / verification needed |
|---|---|---|
| Overlay permission | Implemented reader/service | Verify special access and window creation per API/OEM |
| Accessibility service | Declared and implemented | User must enable it; not a universal injection backend |
| Shizuku | Implemented manager/provider/service | Service + permission + binder + shell service must all verify |
| Root | Detection hook exists | Root operations are optional and not a stock-device feature |
| Usage Access | Implemented reader | Required for UsageStats foreground detection |
| Keyboard detection | Partial settings/device references | Full device observer and diagnostics needed |
| Mouse detection | Partial settings/device references | Full pointer/button/axis diagnostics needed |
| Gamepad detection | Partial references | Full device-specific capability model needed |
| Touch injection | No complete runtime found | Must be separately proven for each backend; overlay permission is insufficient |
| CPU telemetry | Existing collector | Source and process/system scope must be shown |
| GPU telemetry | Best-effort source | Often unavailable; never infer utilization from GPU name/frequency |
| FPS/frame time | Best-effort shell/SurfaceFlinger collectors | Not guaranteed to expose game-internal frames; may return unavailable |
| Thermal | Android thermal adapter and shared engine | Sensor/thermal headroom differs by device |
| Battery | Battery adapter/collector | Session drain requires timestamped samples |
| Network | Network probe/shared engine | Endpoint, route and local-vs-internet latency must be explicit |
| Recording | Not found | MediaProjection implementation required |
| Internal audio capture | Not found | Android capture policy and user consent apply |
| DND access | Not found as complete feature | Notification Policy Access required |
| Notification access | Notifications permission reader exists | Notification listener access is distinct and not implemented as such |
| PiP | Not found | App-specific PiP support only |
| Floating app windows | Existing app overlay only | Not equivalent to arbitrary third-party app windows |
| Refresh modes | Supported rates detected | Detection does not establish control over another app's refresh rate |

## State-model migration

The existing shared `CapabilityState` has `SUPPORTED`, `LIMITED`, `UNAVAILABLE`, `REQUIRE_SHIZUKU`, `REQUIRE_ROOT`, `REQUIRES_PERMISSION`, `DEVICE_SPECIFIC`, `OEM_SPECIFIC`, `FAILED`, and other values. The NEXOS UI contract requires `FULL`, `LIMITED`, `UNSUPPORTED`, `PERMISSION_REQUIRED`, `TEMPORARILY_UNAVAILABLE`, and `ERROR`. Implement an explicit adapter/migration; do not rename enum values in place until all stored/serialized uses and tests are reviewed.
