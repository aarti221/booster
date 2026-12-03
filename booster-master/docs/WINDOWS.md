# Windows

## Current implementation

The Windows target is a Kotlin/JVM command-line diagnostic prototype. It reads system CPU load and physical memory through the JDK `OperatingSystemMXBean`, processor count from the JVM, the current display mode through AWT when available, and accessible volume capacity. Values remain unavailable when the host API cannot provide them. The Windows CI job tests and packages this JVM distribution.

It does not yet have a desktop UI, foreground-game detection, frame-time/FPS collection, GPU utilization or VRAM telemetry, thermal sensors, refresh-rate control, power-plan control, or process optimization. The adaptive engine remains idle when no game detector is available. It does not terminate processes or modify system settings.

## Next Windows work

Add platform adapters for process/game detection, PDH/DXGI telemetry and display mode enumeration, with explicit capability checks and tests on supported Windows versions. Any future process, power, or display change must be reversible and verified after application. Administrative access must remain optional and limited to operations that require it.
