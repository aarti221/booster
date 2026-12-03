package peakride.core.thermal

enum class ThermalState { NORMAL, WARM, HOT, THERMAL_LIMITING, RECOVERY }

object ThermalEngine {
    /** Highest available temp wins; unknown => NORMAL but reported honestly by caller. */
    fun classify(
        cpuC: Double?,
        gpuC: Double?,
        batteryC: Double?,
        skinC: Double?,
        throttlingHint: Boolean,
        thermalSeverity: Int? = null
    ): ThermalState {
        if (thermalSeverity != null) {
            when {
                thermalSeverity >= 3 -> return ThermalState.THERMAL_LIMITING
                thermalSeverity == 2 -> return ThermalState.HOT
                thermalSeverity == 1 -> return ThermalState.WARM
            }
        }
        val t = listOfNotNull(cpuC, gpuC, batteryC, skinC).maxOrNull()
        if (throttlingHint) return ThermalState.THERMAL_LIMITING
        if (t == null) return ThermalState.NORMAL // unknown; do not invent heat
        return when {
            t >= 50 -> ThermalState.THERMAL_LIMITING
            t >= 45 -> ThermalState.HOT
            t >= 38 -> ThermalState.WARM
            else -> ThermalState.NORMAL
        }
    }
    /** Cooler mode only exploits real headroom; never disables hardware protection. */
    fun coolerModeAllowsExtraLoad(state: ThermalState): Boolean = state == ThermalState.NORMAL || state == ThermalState.WARM
}
