package peakride.core.simulation

/** Development test mode: inject synthetic conditions WITHOUT faking real telemetry output. */
enum class SimScenario { GPU_OVERLOAD, CPU_OVERLOAD, RAM_PRESSURE, THERMAL_THROTTLING, NETWORK_LATENCY, PACKET_LOSS, LOW_BATTERY, HIGH_REFRESH, LOW_REFRESH, NONE }

object SimulationEngine {
    /** Returns a synthetic snapshot for TESTING the adaptive engine; clearly labeled source="simulation". */
    fun snapshot(scenario: SimScenario, baseFps: Double = 60.0): peakride.core.telemetry.TelemetrySnapshot {
        val base = peakride.core.telemetry.TelemetrySnapshot(fps = baseFps, frameTimeMs = 1000.0 / baseFps, cpuUtilPercent = 40.0, gpuUtilPercent = 50.0, ramUsedBytes = 4_000_000_000, ramTotalBytes = 8_000_000_000, batteryPercent = 75.0, refreshRateHz = 120f)
        return when (scenario) {
            SimScenario.GPU_OVERLOAD -> base.copy(gpuUtilPercent = 98.0, fps = baseFps * 0.6, frameTimeMs = 1000.0 / (baseFps * 0.6))
            SimScenario.CPU_OVERLOAD -> base.copy(cpuUtilPercent = 98.0, fps = baseFps * 0.6, frameTimeMs = 1000.0 / (baseFps * 0.6))
            SimScenario.RAM_PRESSURE -> base.copy(ramUsedBytes = 7_800_000_000, ramTotalBytes = 8_000_000_000)
            SimScenario.THERMAL_THROTTLING -> base.copy(cpuTempC = 52.0, gpuTempC = 50.0, fps = baseFps * 0.7)
            SimScenario.NETWORK_LATENCY -> base.copy(pingMs = 150.0)
            SimScenario.PACKET_LOSS -> base.copy(packetLossPercent = 3.0, jitterMs = 40.0)
            SimScenario.LOW_BATTERY -> base.copy(batteryPercent = 8.0)
            SimScenario.HIGH_REFRESH -> base.copy(refreshRateHz = 144f)
            SimScenario.LOW_REFRESH -> base.copy(refreshRateHz = 60f)
            SimScenario.NONE -> base
        }
    }
}
