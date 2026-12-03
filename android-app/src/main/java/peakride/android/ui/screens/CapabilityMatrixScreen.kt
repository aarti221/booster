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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.platform.LocalContext
import peakride.android.CapabilityScanner
import peakride.android.capabilities.DeviceCapabilityEngine
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.glass.EmptyState
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens
import peakride.core.capabilities.Capability
import peakride.core.capabilities.DevicePerformanceProfile
import peakride.core.capabilities.DeviceCompatibilityReport
import peakride.core.capabilities.DeviceCapability
import peakride.core.capabilities.DeviceCapabilityState
import peakride.core.entitlement.CapabilityState

/**
 * Capability matrix. Each row reports the state the platform actually returned — supported,
 * limited, gated behind Shizuku/root, or unavailable. PeakRide never upgrades a state for display.
 */
@Composable
fun CapabilityMatrixScreen(modifier: Modifier = Modifier, profile: DevicePerformanceProfile? = null) {
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    val diagnosticReport = remember(context, resumeTick) { runCatching { DeviceCapabilityEngine(context).inspect() }.getOrNull() }
    val caps = profile?.capabilities ?: emptyList()
    val supported = caps.count { it.state == CapabilityState.SUPPORTED }
    val limited = caps.count { it.state == CapabilityState.LIMITED }
    val gated = caps.count {
        it.state == CapabilityState.REQUIRE_SHIZUKU ||
            it.state == CapabilityState.REQUIRE_ROOT ||
            it.state == CapabilityState.REQUIRES_PERMISSION ||
            it.state == CapabilityState.REQUIRES_ADMIN
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        if (caps.isEmpty() && diagnosticReport == null) {
            EmptyState(
                title = "CAPABILITY SCAN PENDING",
                message = "AETHER has not returned a capability scan yet. Nothing is assumed supported."
            )
        }
        if (profile != null) HardwareReport(profile)
        diagnosticReport?.let { DeviceCapabilitySection(it) }
        if (caps.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
            CapabilityCount("SUPPORTED", supported.toString(), PeakTokens.Color.Success, Modifier.weight(1f))
            CapabilityCount("LIMITED", limited.toString(), PeakTokens.Color.Warning, Modifier.weight(1f))
            CapabilityCount("GATED", gated.toString(), PeakTokens.Color.AccentPrimary, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        GlassSection(
            title = "Control surface",
            subtitle = "What AETHER can actually change on this device"
        ) {
            caps.forEachIndexed { index, cap ->
                CapabilityCard(cap)
                if (index != caps.lastIndex) Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        }
        Text(
            text = "A capability marked unavailable stays unavailable. AETHER does not simulate support or disable thermal protection.",
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun DeviceCapabilitySection(report: DeviceCompatibilityReport) {
    GlassSection(
        title = "Live device capabilities",
        subtitle = "API, permission and operational evidence · API ${report.apiLevel}"
    ) {
        report.capabilities.forEachIndexed { index, capability ->
            DeviceCapabilityCard(capability)
            if (index != report.capabilities.lastIndex) Spacer(modifier = Modifier.height(7.dp))
        }
    }
    Spacer(modifier = Modifier.height(14.dp))
}

@Composable
private fun DeviceCapabilityCard(capability: DeviceCapability) {
    val stateColor = when (capability.state) {
        DeviceCapabilityState.FULL -> PeakTokens.Color.Success
        DeviceCapabilityState.LIMITED -> PeakTokens.Color.Warning
        DeviceCapabilityState.PERMISSION_REQUIRED -> PeakTokens.Color.AccentSecondary
        DeviceCapabilityState.TEMPORARILY_UNAVAILABLE, DeviceCapabilityState.ERROR -> PeakTokens.Color.Warning
        DeviceCapabilityState.UNSUPPORTED -> PeakTokens.Color.TextMuted
    }
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.08f, cornerRadius = 13f),
        shape = RoundedCornerShape(13.dp),
        contentPadding = PaddingValues(11.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(capability.displayName, color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(capability.state.name.replace('_', ' '), color = stateColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
            Text(capability.source, color = PeakTokens.Color.TextMuted, fontSize = 8.sp)
            capability.limitations.forEach { limitation ->
                Text("• $limitation", color = PeakTokens.Color.TextSecondary, fontSize = 9.sp, lineHeight = 13.sp)
            }
        }
    }
}

@Composable
private fun CapabilityCount(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    PeakGlassSurface(
        modifier = modifier,
        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.12f, cornerRadius = 16f),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = value,
                color = color,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                color = PeakTokens.Color.TextMuted,
                fontSize = 8.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun CapabilityCard(cap: Capability) {
    val stateColor = when (cap.state) {
        CapabilityState.SUPPORTED -> PeakTokens.Color.Success
        CapabilityState.LIMITED -> PeakTokens.Color.Warning
        CapabilityState.UNAVAILABLE, CapabilityState.FAILED, CapabilityState.ROLLED_BACK -> PeakTokens.Color.TextMuted
        CapabilityState.REQUIRE_SHIZUKU, CapabilityState.REQUIRE_ROOT,
        CapabilityState.REQUIRES_PERMISSION, CapabilityState.REQUIRES_ADMIN -> PeakTokens.Color.AccentSecondary
        CapabilityState.DEVICE_SPECIFIC, CapabilityState.OEM_SPECIFIC, CapabilityState.WINDOWS_ONLY -> PeakTokens.Color.AccentPrimary
        else -> PeakTokens.Color.TextMuted
    }
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.10f, cornerRadius = 15f),
        shape = RoundedCornerShape(15.dp),
        contentPadding = PaddingValues(13.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(stateColor, CircleShape)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = cap.name,
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = cap.state.name.replace('_', ' '),
                    color = stateColor,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
            }
            cap.reason?.let { reason ->
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = reason,
                    color = PeakTokens.Color.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
            cap.requiredPermission?.let { permission ->
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "NEEDS $permission".uppercase(),
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 8.sp,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}


/** Real hardware report: every value comes from the platform; a value it won't give stays "Unavailable". */
@Composable
private fun HardwareReport(profile: DevicePerformanceProfile?) {
    val context = LocalContext.current
    val p = profile ?: DevicePerformanceProfile()
    val battery = runCatching {
        val i = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
        val temp = i?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val pct = if (level >= 0 && scale > 0) "${level * 100 / scale}%" else null
        val t = if (temp != Int.MIN_VALUE) String.format(java.util.Locale.ROOT, "%.1f °C", temp / 10f) else null
        listOfNotNull(pct, t).joinToString(" · ").ifBlank { null }
    }.getOrNull()

    fun gb(b: Long?) = if (b == null || b <= 0) "Unavailable" else String.format(java.util.Locale.ROOT, "%.1f GB", b / 1073741824.0)
    val rates = if (p.supportedRefreshRates.isEmpty()) "Unavailable"
        else p.supportedRefreshRates.joinToString(" / ") { "${it.toInt()}" } + " Hz"

    GlassSection(title = "Hardware", subtitle = "Read from this device, never estimated") {
        val rows = listOf(
            "DEVICE" to "${p.manufacturer} ${p.deviceModel}".trim(),
            "SOC" to CapabilityScanner.socName(),
            "CPU" to (if (p.cpuCores != null) "${p.cpuCores} cores · ${p.cpuArch}" else p.cpuArch),
            "GPU" to p.gpu,
            "RAM" to gb(p.ramTotalBytes),
            "STORAGE" to gb(p.storageTotalBytes),
            "DISPLAY" to p.displayResolution,
            "REFRESH" to rates,
            "SYSTEM" to (p.os + (p.apiLevel?.let { " (API $it)" } ?: "")),
            "BATTERY" to (battery ?: "Unavailable")
        )
        PeakGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.10f, cornerRadius = 16f),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, (label, value) ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = PeakTokens.Color.TextMuted, fontSize = 9.sp, letterSpacing = 1.4.sp, modifier = Modifier.weight(0.32f))
                        Text(value, color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.68f))
                    }
                    if (index != rows.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
