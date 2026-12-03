package peakride.android.entitlement

import android.content.Context
import java.security.MessageDigest
import java.time.LocalDate

/** Local development entitlement layer. Production purchases/coupons must be server validated. */
object LocalEntitlementStore {
    private const val PREFS = "peakride_entitlements"
    private const val PLAN = "plan"
    private const val AD_UNTIL = "ad_until"
    private const val AD_DAY = "ad_day"
    private const val AD_COUNT = "ad_count"
    const val AD_DURATION_MS = 4L * 60L * 60L * 1000L
    const val MAX_ADS_PER_DAY = 2
    const val OWNER_PLAN = "OWNER"

    fun plan(context: Context): String = prefs(context).getString(PLAN, "FREE") ?: "FREE"
    fun isPremium(context: Context): Boolean = plan(context) != "FREE" || premiumUntil(context) > System.currentTimeMillis()
    fun premiumUntil(context: Context): Long = prefs(context).getLong(AD_UNTIL, 0L)

    fun remainingAdsToday(context: Context): Int {
        resetDayIfNeeded(context)
        return (MAX_ADS_PER_DAY - prefs(context).getInt(AD_COUNT, 0)).coerceAtLeast(0)
    }

    fun canWatchAd(context: Context): Boolean = remainingAdsToday(context) > 0

    fun grantAd(context: Context, durationMs: Long = AD_DURATION_MS) {
        resetDayIfNeeded(context)
        if (!canWatchAd(context)) return
        val now = System.currentTimeMillis()
        val current = premiumUntil(context)
        val base = maxOf(now, current)
        prefs(context).edit()
            .putLong(AD_UNTIL, base + durationMs)
            .putInt(AD_COUNT, prefs(context).getInt(AD_COUNT, 0) + 1)
            .apply()
    }

    fun redeemDevCoupon(context: Context, code: String): Boolean {
        // Stored as SHA-256 so the plaintext owner code is not kept in this source file.
        val accepted = setOf("c50c1d1df88c7a4de1ac833fb8d7b071cc5565119586510caaa360b177caffd9")
        val digest = sha256(code.trim().uppercase())
        if (digest !in accepted) return false
        prefs(context).edit().putString(PLAN, OWNER_PLAN).putLong(AD_UNTIL, Long.MAX_VALUE).apply()
        return true
    }

    fun resetDayIfNeeded(context: Context) {
        val today = LocalDate.now().toString()
        val p = prefs(context)
        if (p.getString(AD_DAY, null) != today) {
            p.edit().putString(AD_DAY, today).putInt(AD_COUNT, 0).apply()
        }
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
