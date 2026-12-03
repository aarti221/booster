package peakride.android.ads

import android.app.Activity
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import peakride.android.entitlement.LocalEntitlementStore

/** Rewarded-ad gate: two completed rewarded ads per local calendar day, +4h each. */
object RewardedAdController {
    // Official Google test rewarded unit. Replace with a production unit before publishing.
    private const val TEST_UNIT = "ca-app-pub-3940256099942544/5224354917"

    fun show(activity: Activity, onResult: (Boolean, String) -> Unit) {
        LocalEntitlementStore.resetDayIfNeeded(activity)
        if (!LocalEntitlementStore.canWatchAd(activity)) {
            onResult(false, "Daily ad limit reached. Come back tomorrow.")
            return
        }
        MobileAds.initialize(activity)
        RewardedAd.load(activity, TEST_UNIT, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                ad.show(activity) {
                    LocalEntitlementStore.grantAd(activity)
                    onResult(true, "Premium extended by 4 hours.")
                }
            }
            override fun onAdFailedToLoad(error: LoadAdError) {
                onResult(false, "Ad unavailable right now. No daily attempt was consumed.")
            }
        })
    }
}
