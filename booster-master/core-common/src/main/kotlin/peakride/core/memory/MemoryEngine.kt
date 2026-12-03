package peakride.core.memory

/** Physical RAM vs zRAM vs storage. Never call virtual memory physical RAM. */
data class MemoryPressure(val usedBytes: Long, val totalBytes: Long, val pressurePercent: Int, val zRamBytes: Long? = null, val coldStorageUsed: Boolean = false)

enum class MemoryClass { HOT, WARM, COLD, UNAVAILABLE }

object MemoryEngine {
    fun pressure(used: Long?, total: Long?): MemoryPressure? {
        if (used == null || total == null || total <= 0) return null
        val pct = (100.0 * used / total).toInt().coerceIn(0, 100)
        return MemoryPressure(used, total, pct)
    }
    fun shouldReclaim(pressure: MemoryPressure, gameForeground: Boolean): Boolean =
        pressure.pressurePercent >= 85 && gameForeground // reclaim only when useful; never kill system
}
