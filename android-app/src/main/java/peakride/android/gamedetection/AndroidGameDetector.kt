package peakride.android.gamedetection

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Process
import peakride.core.games.GameDetector
import peakride.core.games.GameProfile

/**
 * Real Android game detection.
 *
 * - Foreground game: UsageStatsManager activity-resume events, only when the user has granted
 *   Usage Access. Returns null otherwise — never a guessed game.
 * - Installed games: the system's own application category (API 26+) plus a small catalog of
 *   well-known titles whose category field is often unset. Unknown titles are not invented.
 */
class AndroidGameDetector(private val context: Context) : GameDetector {

    private val packageManager get() = context.packageManager

    /** Packages whose Play category is frequently left UNDEFINED. Display names from the catalog. */
    private val knownGames = mapOf(
        "com.dts.freefireth" to "Garena Free Fire",
        "com.dts.freefiremax" to "Free Fire MAX",
        "com.pubg.imobile" to "BATTLEGROUNDS MOBILE INDIA",
        "com.tencent.ig" to "PUBG MOBILE",
        "com.pubg.newstate" to "NEW STATE MOBILE",
        "com.activision.callofduty.shooter" to "Call of Duty: Mobile",
        "com.mobile.legends" to "Mobile Legends: Bang Bang",
        "com.mojang.minecraftpe" to "Minecraft",
        "com.epicgames.fortnite" to "Fortnite",
        "com.supercell.clashofclans" to "Clash of Clans",
        "com.supercell.clashroyale" to "Clash Royale",
        "com.firsttouchgames.dls7" to "Dream League Soccer",
        "com.kiloo.subwaysurf" to "Subway Surfers",
        "com.riotgames.league.wildrift" to "Wild Rift",
        "com.kurogame.wutheringwaves.global" to "Wuthering Waves",
        "com.kurogame.wutheringwaves" to "Wuthering Waves",
        "com.plarium.mechlegion" to "Mech Arena Legion",
        "com.miHoYo.GenshinImpact" to "Genshin Impact",
        "com.HoYoverse.hkrpgoversea" to "Honkai: Star Rail",
        "com.HoYoverse.Nap" to "Zenless Zone Zero",
        "com.levelinfinite.sgameGlobal" to "Honor of Kings",
        "com.garena.game.codm" to "Call of Duty: Mobile (Garena)",
        "com.roblox.client" to "Roblox",
        "com.innersloth.spacemafia" to "Among Us",
        "com.king.candycrushsaga" to "Candy Crush Saga",
        "com.ea.gp.fifamobile" to "EA SPORTS FC Mobile",
        "com.gameloft.android.ANMP.GloftA9HM" to "Asphalt 9",
        "com.netease.lztgglobal" to "Rules of Survival"
    )

    /** Native libraries that ship with the common mobile game engines. Real evidence, not a guess. */
    private val engineLibs = listOf(
        "libunity.so", "libil2cpp.so", "libUE4.so", "libUnreal.so", "libcocos2djs.so",
        "libcocos2dcpp.so", "libcocos.so", "libgodot_android.so", "libGameActivity.so", "libAkSoundEngine.so"
    )

    // Foreground tracking is incremental. The old code only looked at the last 15 s of events, so a
    // game that had been in the foreground for longer than that was reported as "no game".
    private var trackedForeground: String? = null
    private var lastEventQuery = 0L

    override fun currentForegroundGame(): GameProfile? {
        if (!hasUsageAccess()) return null
        val usageStats = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val now = System.currentTimeMillis()
        val from = if (lastEventQuery == 0L) now - INITIAL_WINDOW_MS else lastEventQuery - 2_000L
        val events = usageStats.queryEvents(from, now) ?: return null
        lastEventQuery = now

        val resumedType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        val pausedType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_PAUSED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_BACKGROUND
        }

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                resumedType -> trackedForeground = event.packageName
                pausedType -> if (event.packageName == trackedForeground) trackedForeground = null
            }
        }

        val pkg = trackedForeground ?: return null
        if (pkg == context.packageName || !isGame(pkg)) return null
        return GameProfile(name = gameName(pkg), packageOrExecutable = pkg)
    }

    override fun installedGames(): List<GameProfile> {
        val apps = try {
            @Suppress("DEPRECATION")
            packageManager.getInstalledApplications(0)
        } catch (e: Exception) {
            return emptyList()
        }

        return apps.mapNotNull { info ->
            val pkg = info.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            if (packageManager.getLaunchIntentForPackage(pkg) == null) return@mapNotNull null
            if (!isGame(info, pkg)) return@mapNotNull null
            GameProfile(name = gameName(info, pkg), packageOrExecutable = pkg)
        }.distinctBy { it.packageOrExecutable }
            .sortedBy { it.name.lowercase() }
    }

    private fun isGame(pkg: String): Boolean = try {
        isGame(packageManager.getApplicationInfo(pkg, 0), pkg)
    } catch (e: Exception) {
        false
    }

    private fun isGame(info: ApplicationInfo, pkg: String): Boolean {
        if (knownGames.containsKey(pkg)) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info.category == ApplicationInfo.CATEGORY_GAME) return true
        @Suppress("DEPRECATION")
        val flaggedGame = (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        if (flaggedGame) return true
        // Sideloaded / non-Play installs often have no category. Fall back to the game engine
        // the APK actually ships with, but never for system apps.
        if ((info.flags and ApplicationInfo.FLAG_SYSTEM) != 0) return false
        // Some OEM stores and sideloaded titles omit CATEGORY_GAME and FLAG_IS_GAME.
        // Keep a conservative name/package fallback so those installed games still appear.
        if (looksLikeGame(info, pkg)) return true
        return shipsGameEngine(info)
    }


    private fun looksLikeGame(info: ApplicationInfo, pkg: String): Boolean {
        val label = runCatching { packageManager.getApplicationLabel(info).toString() }
            .getOrDefault("")
            .lowercase(java.util.Locale.ROOT)
        val packageId = pkg.lowercase(java.util.Locale.ROOT)
        val gameTerms = listOf(
            "game", "gaming", "racing", "racer", "battle", "warzone", "pubg",
            "free fire", "minecraft", "roblox", "asphalt", "genshin", "wuthering",
            "honkai", "clash", "subway surfers", "call of duty", "mobile legends",
            "dream league", "fortnite", "arena", "survival", "simulator"
        )
        return gameTerms.any { term -> label.contains(term) || packageId.contains(term.replace(" ", "")) }
    }

    private fun shipsGameEngine(info: ApplicationInfo): Boolean {
        val paths = buildList {
            info.sourceDir?.let { add(it) }
            info.splitSourceDirs?.let { addAll(it) }
        }
        for (path in paths) {
            val hit = try {
                java.util.zip.ZipFile(path).use { zip ->
                    val names = zip.entries().asSequence().map { it.name.substringAfterLast('/') }
                    names.any { it in engineLibs }
                }
            } catch (_: Throwable) {
                false
            }
            if (hit) return true
        }
        return false
    }

    private fun gameName(pkg: String): String = try {
        gameName(packageManager.getApplicationInfo(pkg, 0), pkg)
    } catch (e: Exception) {
        knownGames[pkg] ?: "Unknown game"
    }

    private fun gameName(info: ApplicationInfo, pkg: String): String {
        knownGames[pkg]?.let { return it }
        return try {
            packageManager.getApplicationLabel(info).toString().ifBlank { pkg }
        } catch (e: Exception) {
            pkg
        }
    }

    private fun hasUsageAccess(): Boolean = try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) {
        false
    }

    private companion object {
        const val INITIAL_WINDOW_MS = 6 * 60 * 60 * 1000L
    }
}
