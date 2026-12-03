package peakride.android.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassButtonState
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakCore
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens
import peakride.core.common.Version

/**
 * About. Shows the real build identity of the installed package and can copy a diagnostic summary
 * to the clipboard — an action that actually does something, not a decorative link.
 */
@Composable
fun AboutSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
    }
    @Suppress("DEPRECATION")
    val versionCode = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionCode.toString()
        }.getOrNull()
    }
    var copyState by remember { mutableStateOf(GlassButtonState.IDLE) }
    var copyMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        PeakGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            spec = GlassSpec(depth = GlassDepth.HOLOGRAPHIC, glow = 0.28f, cornerRadius = 22f),
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PeakCore(
                    active = true,
                    value = Version.NAME,
                    label = "PEAKRIDE",
                    sublabel = "Build phase ${Version.PHASE}",
                    coreSize = 148.dp,
                    reducedMotion = true,
                    quality = peakride.android.ui.glass.EffectQuality.LOW
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Measured performance control. No invented numbers.",
                    color = PeakTokens.Color.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Build", subtitle = "Read from the installed package") {
            InfoLine("Version name", versionName ?: "Unavailable")
            InfoLine("Version code", versionCode ?: "Unavailable")
            InfoLine("Package", context.packageName)
            InfoLine("Phase", Version.PHASE.toString())
            InfoLine("Min SDK", "23 (Android 6.0)")
            InfoLine("Target SDK", "34 (Android 14)")
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Device runtime", subtitle = "Reported by Android") {
            InfoLine("Android", "API ${Build.VERSION.SDK_INT} · ${Build.VERSION.RELEASE}")
            InfoLine("ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "Unavailable")
            InfoLine("Manufacturer", Build.MANUFACTURER ?: "Unavailable")
            InfoLine("Model", Build.MODEL ?: "Unavailable")
            InfoLine("Security patch", Build.VERSION.SECURITY_PATCH.ifEmpty { "Unavailable" })
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Diagnostics", subtitle = "Copy a summary for a bug report") {
            GlassButton(
                text = when (copyState) {
                    GlassButtonState.SUCCESS -> "COPIED TO CLIPBOARD"
                    GlassButtonState.ERROR -> "COPY FAILED"
                    else -> "COPY DIAGNOSTIC SUMMARY"
                },
                onClick = {
                    val ok = copyDiagnostics(context, versionName)
                    copyState = if (ok) GlassButtonState.SUCCESS else GlassButtonState.ERROR
                    copyMessage = if (ok) {
                        "A text summary was placed on the clipboard. It contains no telemetry history."
                    } else {
                        "The clipboard is unavailable in this environment."
                    }
                },
                state = copyState,
                primary = false,
                modifier = Modifier.fillMaxWidth()
            )
            copyMessage?.let { text ->
                Spacer(modifier = Modifier.height(9.dp))
                Text(
                    text = text,
                    color = if (copyState == GlassButtonState.ERROR) PeakTokens.Color.Warning else PeakTokens.Color.Success,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Licences & privacy", subtitle = "What the app does with your data") {
            Text(
                text = "PeakRide stores settings, appearance and measured session summaries in its own " +
                    "private storage. Nothing is uploaded. Telemetry is sampled on the device and " +
                    "discarded when the process ends, except the session summary you can delete " +
                    "from Data & Storage.",
                color = PeakTokens.Color.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Built with Kotlin, Jetpack Compose and AndroidX. AndroidX and Kotlin are " +
                    "licensed under Apache 2.0; the app source is available from the project repository.",
                color = PeakTokens.Color.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp
        )
        Text(
            text = value,
            color = PeakTokens.Color.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun copyDiagnostics(context: Context, versionName: String?): Boolean {
    val summary = buildString {
        appendLine("PeakRide ${Version.NAME} (${versionName ?: "unknown"})")
        appendLine("Package: ${context.packageName}")
        appendLine("Android: API ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}")
        appendLine("Min SDK: 23 · Target SDK: 34")
        append("Telemetry: local only, no upload")
    }
    return runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("PeakRide diagnostics", summary))
    }.isSuccess
}
