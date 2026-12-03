package peakride.android.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ads.RewardedAdController
import peakride.android.entitlement.LocalEntitlementStore
import peakride.android.ui.glass.*
import peakride.android.ui.tokens.PeakTokens

@Composable
fun PremiumCenterScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var adsLeft by remember { mutableIntStateOf(LocalEntitlementStore.remainingAdsToday(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableLongStateOf(0L) }
    LaunchedEffect(refresh) { adsLeft = LocalEntitlementStore.remainingAdsToday(context) }
    val until = LocalEntitlementStore.premiumUntil(context)
    val plan = LocalEntitlementStore.plan(context)

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        GlassSection(title = "Premium", subtitle = "PeakRide performance command center") {
            PeakGlassSurface(spec = GlassSpec(material = GlassMaterial.LIQUID, depth = GlassDepth.HOLOGRAPHIC, glow = .4f), contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, null, tint = PeakTokens.Color.AccentPrimary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (plan == "FREE") "FREE" else plan, color = PeakTokens.Color.TextPrimary, fontSize = 22.sp)
                        Text(if (until > System.currentTimeMillis() && plan == "FREE") "Rewarded access active" else "Choose your access", color = PeakTokens.Color.TextSecondary, fontSize = 10.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        GlassSection(title = "Rewarded access", subtitle = "Two completed ads maximum per calendar day") {
            GlassButton(
                text = if (adsLeft > 0) "WATCH AD · +4H PREMIUM" else "DAILY AD LIMIT REACHED",
                onClick = {
                    RewardedAdController.show(context as Activity) { success, text -> message = text; refresh++ }
                },
                state = if (adsLeft > 0) GlassButtonState.IDLE else GlassButtonState.DISABLED,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text("${adsLeft} ad${if (adsLeft == 1) "" else "s"} remaining today", color = PeakTokens.Color.TextMuted, fontSize = 10.sp)
            message?.let { Spacer(Modifier.height(8.dp)); Text(it, color = PeakTokens.Color.AccentPrimary, fontSize = 11.sp) }
        }
        Spacer(Modifier.height(14.dp))
        GlassSection(title = "Plans", subtitle = "Displayed catalog; checkout provider must be connected before publishing") {
            listOf("₹49  ·  7 days", "₹99  ·  15 days", "₹199  ·  3 months", "₹999  ·  Lifetime").forEach { item ->
                PeakGlassSurface(spec = GlassSpec(depth = GlassDepth.RAISED), contentPadding = PaddingValues(13.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(item, color = PeakTokens.Color.TextPrimary, fontSize = 13.sp)
                }
                Spacer(Modifier.height(7.dp))
            }
        }
    }
}
