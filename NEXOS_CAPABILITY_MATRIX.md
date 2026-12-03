# NEXOS Capability Matrix

States used by the shared model: `FULL`, `LIMITED`, `UNSUPPORTED`, `PERMISSION_REQUIRED`, `TEMPORARILY_UNAVAILABLE`, `ERROR`.

| Capability | Detection / evidence | Current honest limitation |
|---|---|---|
| Overlay | `Settings.canDrawOverlays` | OEM restrictions may still affect runtime window behavior |
| Accessibility | Enabled-service secure setting | Service currently observes window changes; no universal touch injection |
| Shizuku | Binder/service verification | Not root; each operation must be independently authorized |
| Root | Existing root detector | Root backend operations remain limited/unverified |
| Keyboard/mouse/controller | Physical `InputDevice` enumeration and axis ranges | Detection is not cross-app remapping/injection |
| CPU telemetry | Existing collector and `/proc/stat` source check | Per-core frequency access varies by device |
| GPU utilization | No portable public API | Unavailable unless verified vendor/privileged provider exists |
| FPS/frame time | Existing frame-stat collector where accessible | No universal public cross-app source; null when unavailable |
| Thermal | `PowerManager` API on API 29+ | Sensor details vary by OEM |
| Battery | `BatteryManager` / battery broadcasts | Drain requires time-series samples |
| Network | Connectivity service and explicit endpoint probes | Gateway latency differs from internet endpoint latency |
| MediaProjection | API presence | Fresh user consent required; not equivalent to active capture |
| Internal audio | API 29+ playback capture support | Projection consent and source-app policy required |
| DND | Notification policy access query | Special access required |
| Notification listener | Enabled-listener setting | Not enabled by default |
| PiP | OS feature query | App/window-specific PiP implementation still required |

Capability inspection is not a certification of the Realme GT 6T; that device has not been physically tested in this environment.
