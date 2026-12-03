package peakride.android.engine

import android.content.Context
import peakride.android.settings.SettingsStore
import peakride.android.shizuku.ShizukuManager
import peakride.core.games.GameProfile

/** Best-effort automatic elevated optimization. Runs only when the user enabled Elevated Session. */
object AutoOptimizer {
    private const val LAST = "autoopt.last"
    private const val COMPILED_PREFIX = "autoopt.compiled."

    fun maybeOptimize(context: Context, game: GameProfile?) {
        if (game == null) return
        // Works without Shizuku or root.
        if (SettingsStore.getBoolean(context, "memory.autoClean", false)) {
            peakride.android.engine.RamCleaner.maybeAutoClean(context, game.packageOrExecutable)
        }
        if (!SettingsStore.getBoolean(context, "elevated.session", false)) return
        if (!ShizukuManager.isAvailable || !ShizukuManager.shellReady) return
        val now = System.currentTimeMillis()
        val last = SettingsStore.getString(context, LAST, "0").toLongOrNull() ?: 0L
        if (now - last < 15_000L) return
        SettingsStore.setString(context, LAST, now.toString())
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            ShizukuManager.applyPerformanceOperation("gamemode.performance", game.packageOrExecutable)
        }
        ShizukuManager.applyPerformanceOperation("standby.active", game.packageOrExecutable)
        val key = COMPILED_PREFIX + game.packageOrExecutable
        if (!SettingsStore.getBoolean(context, key, false)) {
            val result = ShizukuManager.applyPerformanceOperation("compile.speed-profile", game.packageOrExecutable)
            if (result?.ok == true) SettingsStore.setBoolean(context, key, true)
        }
    }
}
