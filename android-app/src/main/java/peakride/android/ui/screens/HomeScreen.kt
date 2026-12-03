package peakride.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import peakride.android.engine.AdaptiveEngineAdapter
import peakride.android.CapabilityScanner
import peakride.android.shizuku.ShizukuManager
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.design.PeakBackground
import peakride.android.ui.design.PeakRideHeader
import peakride.android.ui.design.PeakStatus
import peakride.android.ui.design.StatusPill
import peakride.android.ui.glass.DeviceStatusStrip
import peakride.android.ui.glass.EmptyState
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassButtonState
import peakride.android.ui.glass.GlassCard
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.LocalGlassConfig
import peakride.android.ui.glass.MetricTile
import peakride.android.ui.glass.PeakCore
import peakride.android.ui.glass.PeakGraph
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.nav.NavDestination
import peakride.android.ui.tokens.PeakTokens
import peakride.core.adaptive.AdaptiveEngine
import peakride.core.adaptive.OperatingState
import peakride.core.capabilities.DevicePerformanceProfile
import peakride.core.performance.BottleneckAnalyzer
import java.util.Locale

/**
 * PeakRide command centre. Every value is measured telemetry or an honest unavailable state;
 * the glass styling never invents numbers, and launch feedback reflects the real outcome.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    profile: DevicePerformanceProfile? = null,
    engine: AdaptiveEngineAdapter? = null,
    onNavigate: (NavDestination) -> Unit = {}
) {
    val telemetry = LiveMetrics.state.value
    val game = LiveMetrics.gameState.value
    val glass = LocalGlassConfig.current

    val assessment = remember(telemetry, game?.targetFps) {
        runCatching {
            BottleneckAnalyzer.analyze(telemetry, game?.targetFps?.toDouble() ?: 60.0)
        }.getOrElse {
            peakride.core.performance.BottleneckAssessment(
                peakride.core.performance.Bottleneck.NO_SIGNIFICANT_BOTTLENECK,
                0,
                listOf("telemetry unavailable during startup")
            )
        }
    }
    val decision = engine?.let { adapter ->
        runCatching { adapter.decide(telemetry, gameForeground = game != null) }.getOrNull()
    }

    val fpsHistory = remember { mutableStateListOf<Float>() }
    val cpuHistory = remember { mutableStateListOf<Float>() }
    val tempHistory = remember { mutableStateListOf<Float>() }

    // IMPORTANT: do not use SideEffect here. SideEffect runs after *every* recomposition,
    // including every animation frame from PeakCore/LiquidSweep. Mutating snapshot lists from
    // SideEffect therefore creates a self-sustaining recomposition loop and can exhaust memory
    // or kill the process immediately when Home first appears. Samples belong to telemetry
    // changes, not render frames.
    LaunchedEffect(telemetry.fps, telemetry.cpuUtilPercent, telemetry.batteryTempC) {
        telemetry.fps?.let { pushSample(fpsHistory, it.toFloat(), 120) }
        telemetry.cpuUtilPercent?.let { pushSample(cpuHistory, it.toFloat(), 90) }
        telemetry.batteryTempC?.let { pushSample(tempHistory, it.toFloat(), 90) }
    }

    val peakStatus = statusFor(decision, gameForeground = game != null)
    val statusLabel = when {
        engine == null -> "Analysis unavailable"
        game == null -> "Waiting for game"
        else -> decision?.state?.name?.replace('_', ' ') ?: "Monitoring"
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var launchState by remember { mutableStateOf(GlassButtonState.IDLE) }
    var launchError by remember { mutableStateOf<String?>(null) }
    var diagnosticRunning by remember { mutableStateOf(false) }
    var diagnosticReport by remember { mutableStateOf<String?>(null) }

    fun runDeviceDiagnostic() {
        if (diagnosticRunning) return
        diagnosticRunning = true
        diagnosticReport = "Inspecting hardware and elevated capabilities…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                var scan = runCatching { CapabilityScanner.scan(context) }.getOrNull()
                val shizukuGranted = runCatching { ShizukuManager.verifyService() }.getOrDefault(false)
                // User-service binding is asynchronous. Give the binder a short window to arrive.
                repeat(8) {
                    if (shizukuGranted && !ShizukuManager.shellReady) Thread.sleep(250)
                }
                val shellConnected = shizukuGranted && ShizukuManager.shellReady
                // Re-scan after the binder callback so the report reflects the current connection.
                scan = runCatching { CapabilityScanner.scan(context) }.getOrNull() ?: scan
                val lines = mutableListOf<String>()
                lines += "DEVICE: ${scan?.manufacturer ?: android.os.Build.MANUFACTURER} ${scan?.deviceModel ?: android.os.Build.MODEL}"
                lines += "CPU: ${scan?.cpuArch ?: android.os.Build.SUPPORTED_ABIS.firstOrNull()} · ${scan?.cpuCores ?: Runtime.getRuntime().availableProcessors()} cores"
                lines += "GPU: ${scan?.gpu ?: "Unavailable from Android graphics query"}"
                lines += "RAM: ${scan?.ramTotalBytes?.let { String.format(Locale.ROOT, "%.1f GB", it / 1073741824.0) } ?: "Unavailable"}"
                lines += "DISPLAY: ${scan?.displayResolution ?: "Unavailable"} · ${scan?.currentRefreshRate?.let { "${it.toInt()} Hz" } ?: "refresh unavailable"}"
                lines += "STORAGE: ${scan?.storageTotalBytes?.let { String.format(Locale.ROOT, "%.1f GB", it / 1073741824.0) } ?: "Unavailable"}"
                lines += "ANDROID: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
                lines += "SHIZUKU: ${if (shizukuGranted) "permission granted" else "not connected / permission missing"}"
                lines += "ELEVATED SHELL: ${if (shellConnected) "connected" else "waiting for Shizuku user-service binder"}"
                scan?.capabilities?.forEach { cap -> lines += "${cap.name}: ${cap.state.name.replace('_', ' ')}${cap.reason?.let { " — $it" } ?: ""}" }
                val activeGame = game
                if (activeGame == null) {
                    lines += "OPTIMIZATION: skipped — launch a game first so PeakRide can target the correct package."
                } else if (!shellConnected) {
                    lines += "OPTIMIZATION: skipped — Shizuku shell is not ready. Reopen Shizuku and run diagnosis again."
                } else if ((telemetry.thermalSeverity ?: 0) >= 3) {
                    lines += "OPTIMIZATION: blocked — device thermal status is severe; cooling takes priority."
                } else {
                    val pkg = activeGame.packageOrExecutable
                    val mode = ShizukuManager.applyPerformanceOperation("gamemode.performance", pkg)
                    val standby = ShizukuManager.applyPerformanceOperation("standby.active", pkg)
                    lines += "GAME MODE PERFORMANCE: ${if (mode?.ok == true) "applied" else mode?.output?.ifBlank { "not supported by OEM" } ?: "unavailable"}"
                    lines += "ACTIVE STANDBY: ${if (standby?.ok == true) "applied" else standby?.output?.ifBlank { "not supported by OEM" } ?: "unavailable"}"
                    lines += "THERMAL GUARD: enabled; PeakRide will not raise clocks, disable throttling, or force unsafe voltage settings."
                }
                lines.joinToString("\n")
            }
            diagnosticReport = result
            diagnosticRunning = false
        }
    }

    fun launchGame() {
        val target = game
        if (target == null) {
            launchError = "PeakRide has not detected an active game yet."
            launchState = GlassButtonState.ERROR
            return
        }
        val intent = context.packageManager.getLaunchIntentForPackage(target.packageOrExecutable)
        if (intent == null) {
            launchError = "Android did not expose a launch intent for ${target.name}."
            launchState = GlassButtonState.ERROR
            return
        }
        launchState = GlassButtonState.LOADING
        launchError = null
        scope.launch {
            delay(420)
            val ok = runCatching { context.startActivity(intent) }.isSuccess
            launchState = if (ok) GlassButtonState.SUCCESS else GlassButtonState.ERROR
            if (!ok) launchError = "Android blocked the launch. Open the app manually or check permissions."
            delay(1100)
            launchState = GlassButtonState.IDLE
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        PeakBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 104.dp)
        ) {
            PeakRideHeader(
                status = peakStatus,
                statusLabel = statusLabel,
                deviceLabel = profile?.deviceModel
            )

            Spacer(modifier = Modifier.height(12.dp))
            GlassSection(title = "Device diagnosis", subtitle = "Inspect hardware, Shizuku access and safe game optimizations") {
                GlassButton(
                    text = if (diagnosticRunning) "INSPECTING DEVICE…" else "DIAGNOSE DEVICE + OPTIMIZE",
                    onClick = { runDeviceDiagnostic() },
                    state = if (diagnosticRunning) GlassButtonState.LOADING else GlassButtonState.IDLE,
                    primary = true,
                    modifier = Modifier.fillMaxWidth()
                )
                diagnosticReport?.let { report ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = report,
                        color = PeakTokens.Color.TextSecondary,
                        fontSize = 10.sp,
                        lineHeight = 15.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            val fpsText = telemetry.fps?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—"
            val progress = telemetry.fps?.let {
                ((it / (game?.targetFps?.toDouble() ?: 60.0)).coerceIn(0.0, 1.0)).toFloat()
            }
            // The hero shows the strongest metric the device actually reports. Without Shizuku
            // there are no frame samples, so it falls back to measured CPU load or battery
            // rather than displaying a permanent dash.
            val hero = when {
                telemetry.fps != null -> HeroMetric(fpsText, "FPS", progress)
                telemetry.cpuUtilPercent != null ->
                    HeroMetric(String.format(Locale.ROOT, "%.0f", telemetry.cpuUtilPercent), "CPU LOAD", null)
                telemetry.batteryPercent != null ->
                    HeroMetric(String.format(Locale.ROOT, "%.0f", telemetry.batteryPercent), "BATTERY", null)
                else -> HeroMetric("—", "STANDBY", null)
            }
            val liveSeries = if (fpsHistory.isNotEmpty()) fpsHistory else cpuHistory
            val liveTitle = if (fpsHistory.isNotEmpty()) "Live frame rate" else "Live CPU load"
            val liveUnit = if (fpsHistory.isNotEmpty()) "FPS" else "%"

            PeakGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                spec = GlassSpec(
                    material = peakride.android.ui.glass.GlassMaterial.LIQUID,
                    depth = GlassDepth.HOLOGRAPHIC,
                    glow = 0.55f,
                    cornerRadius = 26f
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PeakCore(
                            active = game != null,
                            value = hero.value,
                            label = hero.label,
                            sublabel = game?.name ?: "Waiting for game",
                            progress = hero.progress,
                            coreSize = 232.dp,
                            reducedMotion = glass.reducedMotion,
                            quality = glass.quality
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    StatusPill(
                        status = peakStatus,
                        label = if (game != null) "GAME DETECTED" else "SCANNING FOR GAME"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DeviceStatusStrip(
                        items = listOf(
                            "Battery" to (telemetry.batteryPercent?.let { "${it.toInt()}%" } ?: "—"),
                            "Temp" to (telemetry.batteryTempC?.let { String.format(Locale.ROOT, "%.0f°C", it) } ?: "—"),
                            "Refresh" to (telemetry.refreshRateHz?.let { String.format(Locale.ROOT, "%.0fHz", it) } ?: "—"),
                            "RAM" to ramSummary(telemetry.ramUsedBytes, telemetry.ramTotalBytes)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            PeakGraph(
                points = liveSeries,
                title = liveTitle,
                unit = liveUnit,
                graphHeight = 120,
                emptyMessage = if (fpsHistory.isEmpty()) {
                    "CPU load is sampled live. Frame rate needs Shizuku plus a detected game, so it is not shown until it is measured."
                } else {
                    "Frame samples appear once Shizuku is granted and a game is in the foreground."
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            GlassSection(title = "Telemetry", subtitle = "Measured on this device") {
                MetricTile(
                    label = "FPS",
                    value = fpsText,
                    unit = "FPS",
                    status = if (telemetry.fps != null) "MEASURED" else "Waiting",
                    trend = fpsHistory,
                    icon = Icons.Filled.Speed,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Frame time",
                        value = telemetry.frameTimeMs?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—",
                        unit = "ms",
                        status = if (telemetry.frameTimeMs != null) "MEASURED" else "Waiting",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "CPU",
                        value = telemetry.cpuUtilPercent?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—",
                        unit = "%",
                        status = if (telemetry.cpuUtilPercent != null) "MEASURED" else "Waiting",
                        trend = cpuHistory,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "RAM",
                        value = ramPercentValue(telemetry.ramUsedBytes, telemetry.ramTotalBytes),
                        unit = "%",
                        status = if (telemetry.ramTotalBytes != null) "MEASURED" else "Waiting",
                        icon = Icons.Filled.Memory,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Battery",
                        value = telemetry.batteryPercent?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—",
                        unit = "%",
                        status = if (telemetry.batteryPercent != null) "MEASURED" else "Waiting",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Temp",
                        value = telemetry.batteryTempC?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—",
                        unit = "°C",
                        status = if (telemetry.batteryTempC != null) "MONITORED" else "Waiting",
                        trend = tempHistory,
                        accent = peakride.core.thermal.ThermalEngine.classify(
                            null, null, null, null, false, telemetry.thermalSeverity
                        ).let { if (it.name == "HOT" || it.name == "THERMAL_LIMITING") PeakTokens.Color.Warning else PeakTokens.Color.Success },
                        icon = Icons.Filled.Thermostat,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Refresh",
                        value = telemetry.refreshRateHz?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—",
                        unit = "Hz",
                        status = if (telemetry.refreshRateHz != null) "MEASURED" else "Waiting",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Ping",
                        value = telemetry.pingMs?.let { String.format(Locale.ROOT, "%.0f", it) } ?: "—",
                        unit = "ms",
                        status = if (telemetry.pingMs != null) "MEASURED" else "Waiting",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            GlassSection(title = "Game intelligence", subtitle = "Detected from system usage access") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    EmptyState(
                        title = "NO ACTIVE GAME",
                        message = "PeakRide is standing by. Launch a supported game to begin intelligent monitoring.",
                        actionLabel = "Open game library",
                        onAction = { onNavigate(NavDestination.GAMES) },
                        modifier = Modifier.height(if (game == null) 400.dp else 0.dp)
                    )
                    GamePanel(
                        name = game?.name ?: "Unknown",
                        packageName = game?.packageOrExecutable ?: "—",
                        targetFps = game?.targetFps ?: 60,
                        averageFps = game?.averageFps,
                        score = game?.score,
                        performanceLabel = decision?.state?.name?.replace('_', ' '),
                        modifier = Modifier.height(if (game != null) 400.dp else 0.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            GlassSection(title = "PeakRide intelligence", subtitle = "Derived from measured bottlenecks") {
                GlassCard(
                    spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.30f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)
                ) {
                    Text(
                        text = if (assessment.confidencePercent < 50) "COLLECTING DATA" else assessment.bottleneck.name.replace('_', ' '),
                        color = if (assessment.confidencePercent < 50) PeakTokens.Color.Warning else PeakTokens.Color.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (assessment.evidence.isEmpty()) {
                            "Collecting more gameplay data before drawing a conclusion."
                        } else {
                            assessment.evidence.joinToString(" · ")
                        },
                        color = PeakTokens.Color.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "CONFIDENCE",
                            color = PeakTokens.Color.TextMuted,
                            fontSize = 9.sp,
                            letterSpacing = 1.6.sp
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "${assessment.confidencePercent}%",
                            color = PeakTokens.Color.AccentPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            GlassSection(title = "Quick actions") {
                GlassButton(
                    text = when (launchState) {
                        GlassButtonState.LOADING -> "LAUNCHING…"
                        GlassButtonState.SUCCESS -> "GAME LAUNCHED"
                        GlassButtonState.ERROR -> "LAUNCH FAILED"
                        else -> "LAUNCH GAME"
                    },
                    onClick = { launchGame() },
                    state = if (game == null && launchState == GlassButtonState.IDLE) GlassButtonState.DISABLED else launchState,
                    modifier = Modifier.fillMaxWidth()
                )
                if (launchError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = launchError ?: "",
                        color = PeakTokens.Color.Warning,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        text = "GAME LIBRARY",
                        onClick = { onNavigate(NavDestination.GAMES) },
                        primary = false,
                        modifier = Modifier.weight(1f)
                    )
                    GlassButton(
                        text = "BOOST",
                        onClick = { onNavigate(NavDestination.BOOST) },
                        primary = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                GlassButton(
                    text = "INSIGHTS & REPORTS",
                    onClick = { onNavigate(NavDestination.INSIGHTS) },
                    primary = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun GamePanel(
    name: String,
    packageName: String,
    targetFps: Int,
    averageFps: Double?,
    score: Int?,
    performanceLabel: String?,
    modifier: Modifier = Modifier
) {
    GlassCard(
        spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.40f),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.VideogameAsset,
                    contentDescription = name,
                    tint = PeakTokens.Color.AccentPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = packageName,
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 10.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(PeakTokens.Color.AccentPrimary, CircleShape)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat("TARGET", "$targetFps FPS")
            MiniStat("AVG", averageFps?.let { String.format(Locale.ROOT, "%.0f FPS", it) } ?: "—")
            MiniStat("SCORE", score?.toString() ?: "—")
        }
        if (performanceLabel != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = performanceLabel,
                color = PeakTokens.Color.AccentPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label, color = PeakTokens.Color.TextMuted, fontSize = 8.sp, letterSpacing = 1.2.sp)
        Text(value, color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** The single strongest measured metric, used for the hero core and its label. */
private data class HeroMetric(val value: String, val label: String, val progress: Float?)

private fun pushSample(list: MutableList<Float>, value: Float, max: Int) {
    if (list.isEmpty() || list.last() != value) list.add(value)
    while (list.size > max) list.removeAt(0)
}

private fun ramPercentValue(used: Long?, total: Long?): String {
    if (used == null || total == null || total <= 0L) return "—"
    return String.format(Locale.ROOT, "%.0f", 100.0 * used / total)
}

private fun ramSummary(used: Long?, total: Long?): String {
    if (used == null || total == null || total <= 0L) return "—"
    val usedGb = used / 1_073_741_824.0
    val totalGb = total / 1_073_741_824.0
    return String.format(Locale.ROOT, "%.1f/%.0fGB", usedGb, totalGb)
}

/** Maps an adaptive operating state onto the design system status indicator. */
private fun statusFor(decision: AdaptiveEngine.Decision?, gameForeground: Boolean): PeakStatus = when {
    decision == null -> PeakStatus.SYSTEM
    !gameForeground -> PeakStatus.IDLE
    decision.state == OperatingState.THERMAL_CONTROL -> PeakStatus.WARNING
    decision.state == OperatingState.RECOVERY -> PeakStatus.WARNING
    decision.state == OperatingState.RESPONSIVE ||
        decision.state == OperatingState.SUSTAINED_PERFORMANCE -> PeakStatus.OPTIMAL
    else -> PeakStatus.ACTIVE
}
