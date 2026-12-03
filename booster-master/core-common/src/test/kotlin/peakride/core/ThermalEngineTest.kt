package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import peakride.core.thermal.ThermalEngine
import peakride.core.thermal.ThermalState

class ThermalEngineTest {

    @Test
    fun normalWhenNoSensorReportsHeat() {
        assertEquals(
            ThermalState.NORMAL,
            ThermalEngine.classify(cpuC = 33.0, gpuC = 34.0, batteryC = 33.0, skinC = 32.0, throttlingHint = false)
        )
    }

    @Test
    fun hotWhenTemperatureAboveLimit() {
        assertEquals(
            ThermalState.HOT,
            ThermalEngine.classify(cpuC = 46.0, gpuC = 40.0, batteryC = 30.0, skinC = 32.0, throttlingHint = false)
        )
    }

    @Test
    fun throttlingHintForcesThermalLimiting() {
        assertEquals(
            ThermalState.THERMAL_LIMITING,
            ThermalEngine.classify(cpuC = 40.0, gpuC = 39.0, batteryC = 30.0, skinC = 32.0, throttlingHint = true)
        )
    }

    @Test
    fun coolerModeOnlyWithThermalHeadroom() {
        assertEquals(true, ThermalEngine.coolerModeAllowsExtraLoad(ThermalState.NORMAL))
        assertEquals(false, ThermalEngine.coolerModeAllowsExtraLoad(ThermalState.THERMAL_LIMITING))
    }
}
