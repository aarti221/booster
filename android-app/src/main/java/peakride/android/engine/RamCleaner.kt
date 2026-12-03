package peakride.android.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.runtime.mutableStateOf
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Frees RAM with the one public API an ordinary app has: ActivityManager.killBackgroundProcesses.
 * It only stops background/cached processes of user-installed apps (apps running a foreground
 * service, e.g. music or navigation, are left alone by the system). No Shizuku, no root.
 * The reported number is the measured change in available RAM, which can be zero.
 */
object RamCleaner {
    data class Result(
        val packagesSignalled: Int,
        val availBeforeBytes: Long,
        val availAfterBytes: Long,
        val atMillis: Long
    ) {
        val freedBytes: Long get() = (availAfterBytes - availBeforeBytes).coerceAtLeast(0L)
    }

    val last = mutableStateOf<Result?>(null)

    private val running = AtomicBoolean(false)
    @Volatile private var lastRunAt = 0L
    @Volatile private var lastGame: String? = null

    private const val SETTLE_MS = 1_200L
    private const val PRESSURE_COOLDOWN_MS = 60_000L
    private const val PRESSURE_PERCENT = 80

    private fun avail(am: ActivityManager): Pair<Long, Long> {
        val m = ActivityManager.MemoryInfo()
        am.getMemoryInfo(m)
        return m.availMem to m.totalMem
    }

    /** Blocking (sleeps briefly to let the kernel reclaim). Call from a worker thread. */
    fun clean(context: Context, protectedPackage: String?): Result? {
        if (!running.compareAndSet(false, true)) return null
        try {
            val app = context.applicationContext
            val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val before = avail(am).first
            val keep = protectedPackages(app) + listOfNotNull(protectedPackage, app.packageName)
            var count = 0
            @Suppress("DEPRECATION")
            for (info in app.packageManager.getInstalledApplications(0)) {
                if (info.packageName in keep) continue
                if ((info.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
                if ((info.flags and ApplicationInfo.FLAG_STOPPED) != 0) continue
                runCatching { am.killBackgroundProcesses(info.packageName); count++ }
            }
            Thread.sleep(SETTLE_MS)
            val result = Result(count, before, avail(am).first, System.currentTimeMillis())
            lastRunAt = result.atMillis
            last.value = result
            return result
        } finally {
            running.set(false)
        }
    }

    /**
     * Called on every telemetry tick while a game is foreground. Cleans when the game just
     * started, and again (rate limited) whenever RAM use climbs back above the pressure line.
     */
    fun maybeAutoClean(context: Context, gamePackage: String) {
        val now = System.currentTimeMillis()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val (avail, total) = avail(am)
        val usedPercent = if (total > 0) (100.0 * (total - avail) / total).toInt() else 0
        val newSession = gamePackage != lastGame
        val underPressure = usedPercent >= PRESSURE_PERCENT && now - lastRunAt >= PRESSURE_COOLDOWN_MS
        if (!newSession && !underPressure) return
        if (running.get()) return
        lastGame = gamePackage
        Thread({ clean(context, gamePackage) }, "AETHERRamClean").start()
    }

    /** Never touched: launcher, keyboard, dialer, and anything bound as accessibility or notification service. */
    private fun protectedPackages(context: Context): Set<String> {
        val out = mutableSetOf<String>()
        val pm = context.packageManager
        runCatching {
            pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                ?.activityInfo?.packageName?.let(out::add)
        }
        fun secure(key: String): List<String> =
            runCatching { Settings.Secure.getString(context.contentResolver, key) }.getOrNull()
                ?.split(':')?.mapNotNull { it.substringBefore('/').trim().takeIf(String::isNotEmpty) }.orEmpty()
        out += secure(Settings.Secure.DEFAULT_INPUT_METHOD)
        out += secure(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        out += secure("enabled_notification_listeners")
        runCatching {
            (context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage
        }.getOrNull()?.let(out::add)
        return out
    }
}
