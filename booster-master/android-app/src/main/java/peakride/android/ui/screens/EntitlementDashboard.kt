package peakride.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.MetricTile
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens

/**
 * Entitlement overview. Plans are resolved by EntitlementManager on the shared core; this screen
 * only displays the resolved value and never grants anything by itself.
 */
@Composable
fun EntitlementDashboard(modifier: Modifier = Modifier, plan: String = "FREE", owner: Boolean = false) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        PeakGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            spec = GlassSpec(
                depth = GlassDepth.FLOATING,
                glow = if (owner) 0.42f else 0.18f,
                cornerRadius = 20f
            ),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "CURRENT PLAN",
                        color = PeakTokens.Color.TextMuted,
                        fontSize = 9.sp,
                        letterSpacing = 1.3.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (owner) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(PeakTokens.Color.Success, CircleShape)
                            )
                            Spacer(modifier = Modifier.size(5.dp))
                            Text(
                                text = "OWNER ACCESS",
                                color = PeakTokens.Color.Success,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = plan.uppercase(),
                    color = if (owner) PeakTokens.Color.Success else PeakTokens.Color.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Entitlements resolve centrally through EntitlementManager.canUse(FEATURE_ID) — " +
                        "subscription, then coupon, then owner.",
                    color = PeakTokens.Color.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Always included", subtitle = "Never paywalled, on every plan") {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "THERMAL PROTECTION",
                    value = "On",
                    status = "Always on",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "ROLLBACK",
                    value = "On",
                    status = "Always on",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "CORE TELEMETRY",
                    value = "On",
                    status = "Always on",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "DIAGNOSTICS",
                    value = "On",
                    status = "Always on",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Plan behaviour", subtitle = "What the current plan changes") {
            PeakGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.10f, cornerRadius = 15f),
                shape = RoundedCornerShape(15.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = PeakTokens.Color.Success,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = "Safety features stay on regardless of plan. A plan can gate extras " +
                            "such as extended history or advanced automation — never protection.",
                        color = PeakTokens.Color.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}
