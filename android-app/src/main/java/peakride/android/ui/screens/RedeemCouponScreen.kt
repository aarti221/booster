package peakride.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassButtonState
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens

/**
 * Coupon redemption. Codes are validated server-side in production; with no validation service
 * configured the screen says so and changes no entitlement.
 */
@Composable
fun RedeemCouponScreen(
    modifier: Modifier = Modifier,
    onRedeem: (String) -> String = { "Coupon validation is unavailable. No entitlement was changed." }
) {
    var code by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        PeakGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.18f, cornerRadius = 20f),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "REDEEM A COUPON",
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Enter the code exactly as issued. This source build supports its bundled development coupon; " +
                        "production coupon validation requires a configured server and is not active here.",
                    color = PeakTokens.Color.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        if (result != null) result = null
                    },
                    label = { Text(text = "Coupon code") },
                    placeholder = { Text(text = "PEAKRIDE-XXXX-XXXX") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PeakTokens.Color.TextPrimary,
                        unfocusedTextColor = PeakTokens.Color.TextPrimary,
                        focusedBorderColor = PeakTokens.Color.AccentPrimary,
                        unfocusedBorderColor = PeakTokens.Color.GlassBorder,
                        focusedLabelColor = PeakTokens.Color.AccentPrimary,
                        unfocusedLabelColor = PeakTokens.Color.TextMuted,
                        cursorColor = PeakTokens.Color.AccentPrimary,
                        focusedContainerColor = PeakTokens.Color.SurfaceDeep,
                        unfocusedContainerColor = PeakTokens.Color.SurfaceDeep
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlassButton(
                    text = if (checking) "CHECKING…" else "REDEEM",
                    onClick = {
                        checking = true
                        result = onRedeem(code.trim())
                        checking = false
                    },
                    state = when {
                        code.isBlank() -> GlassButtonState.DISABLED
                        checking -> GlassButtonState.LOADING
                        else -> GlassButtonState.IDLE
                    },
                    primary = true,
                    modifier = Modifier.fillMaxWidth()
                )
                result?.let { message ->
                    Spacer(modifier = Modifier.height(12.dp))
                    val success = message.contains("success", ignoreCase = true)
                    Text(
                        text = message,
                        color = if (success) PeakTokens.Color.Success else PeakTokens.Color.Warning,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "A rejected code leaves your current entitlement unchanged. Development coupons are local-only " +
                "and must not be treated as production payment or subscription validation.",
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}
