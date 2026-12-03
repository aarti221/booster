package peakride.android

import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import peakride.android.engine.AdaptiveEngineAdapter
import peakride.android.engine.AutoOptimizer
import peakride.core.capabilities.DevicePerformanceProfile
import peakride.android.permissions.LivePermissions
import peakride.android.session.AndroidSessionManager
import peakride.android.session.SessionRecorder
import peakride.android.settings.SettingsStore
import peakride.android.telemetry.LiveMetrics
import peakride.android.ui.glass.GlassController
import peakride.android.ui.glass.PeakGlassProvider
import peakride.android.ui.nav.NavDestination
import peakride.android.ui.nav.PeakNavigationShell
import peakride.android.ui.screens.BoostScreen
import peakride.android.ui.screens.GamesScreen
import peakride.android.ui.screens.HomeScreen
import peakride.android.ui.screens.InsightsScreen
import peakride.android.ui.screens.OnboardingScreen
import peakride.android.ui.screens.settings.SettingsDestination
import peakride.android.ui.screens.settings.SettingsHub
import peakride.android.ui.theme.PeakTheme
import android.content.pm.ActivityInfo
import peakride.android.ui.screens.LandscapeGameCenterScreen

class MainActivity : ComponentActivity() {
    private val metricsHandler = Handler(Looper.getMainLooper())
    private val telemetryThread = HandlerThread("AETHERTelemetry", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
    private val telemetryHandler = Handler(telemetryThread.looper)
    private val sampleInProgress = AtomicBoolean(false)
    private var metricsRunning = false

    private val metricsTicker = object : Runnable {
        override fun run() {
            if (sampleInProgress.compareAndSet(false, true)) {
                telemetryHandler.post {
                    try {
                        val metrics = LiveMetrics.read(this@MainActivity)
                        val permissions = LivePermissions.read(this@MainActivity)
                        metricsHandler.post {
                            if (!isFinishing && !isDestroyed) {
                                LiveMetrics.publish(metrics)
                                LivePermissions.publish(permissions)
                                AutoOptimizer.maybeOptimize(this@MainActivity, metrics.game)
                                SessionRecorder.onSample(this@MainActivity, metrics.game, metrics.telemetry)
                                AndroidSessionManager.onGameTick(this@MainActivity, metrics.game, metrics.telemetry)
                            }
                        }
                    } catch (_: Exception) {
                        // Keep the last valid reading; a failed probe does not fabricate values.
                    } finally {
                        sampleInProgress.set(false)
                    }
                }
            }
            metricsHandler.postDelayed(this, 2000L)
        }
    }

    private fun startMetricsIfOnboarded() {
        val onboardingDone = runCatching {
            SettingsStore.getBoolean(this, "onboarding.complete", false)
        }.getOrDefault(false)
        if (onboardingDone && !metricsRunning) {
            metricsRunning = true
            metricsHandler.post(metricsTicker)
        }
    }

    override fun onStart() {
        super.onStart()
        startMetricsIfOnboarded()
    }

    override fun onResume() {
        super.onResume()
        // Re-query special app access after returning from Android Settings; grants may be revoked.
        runCatching { LivePermissions.refresh(this) }
        LiveMetrics.onShizukuChanged()
    }

    override fun onStop() {
        metricsRunning = false
        metricsHandler.removeCallbacks(metricsTicker)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        peakride.android.shizuku.ShizukuManager.init(this)
        peakride.android.shizuku.ShizukuManager.verifyService()
        setContent {
            val glassController = remember { GlassController(this@MainActivity) }
            PeakGlassProvider(glassController) {
                PeakTheme(dark = true) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xFF05070A)
                    ) {
                        // Read the first-run marker once for this Activity instance.
                        val onboardingDone = runCatching {
                            SettingsStore.getBoolean(
                                this@MainActivity, "onboarding.complete", false
                            )
                        }.getOrDefault(false)
                        var showOnboarding by rememberSaveable { mutableStateOf(!onboardingDone) }

                        var selectedTab by rememberSaveable { mutableIntStateOf(NavDestination.HOME.ordinal) }
                        var selectedSetting by rememberSaveable { mutableStateOf<String?>(null) }

                        // Capability scanning is isolated from composition and performed off
                        // the main thread. A failed scan leaves the dashboard usable.
                        // Re-scan whenever the Shizuku shell service connects/disconnects.
                        val shellTick by peakride.android.shizuku.ShizukuManager.shellState
                            .collectAsState()
                        val profile by produceState<peakride.core.capabilities.DevicePerformanceProfile?>(
                            initialValue = null,
                            key1 = this@MainActivity,
                            key2 = shellTick
                        ) {
                            value = withContext(Dispatchers.Default) {
                                runCatching { CapabilityScanner.scan(this@MainActivity) }.getOrNull()
                            }
                        }
                        val engine = profile?.let { safeProfile ->
                            remember(safeProfile) {
                                runCatching { AdaptiveEngineAdapter(safeProfile) }.getOrNull()
                            }
                        }
                        val destination = NavDestination.values()[
                            selectedTab.coerceIn(NavDestination.values().indices)
                        ]
                        BackHandler(enabled = destination != NavDestination.HOME || selectedSetting != null) {
                            if (selectedSetting != null) {
                                selectedSetting = null
                            } else {
                                selectedTab = NavDestination.HOME.ordinal
                            }
                        }
                        val configuration = LocalConfiguration.current

                        Box(modifier = Modifier.fillMaxSize()) {
                            // Onboarding screen — always composed, visibility controlled by height
                            // to keep the Compose slot table balanced and prevent
                            // ArrayIndexOutOfBoundsException in ComposerImpl.endGroup.
                            OnboardingScreen(
                                profile = null,
                                onComplete = {
                                    // Persist synchronously, then switch the Compose branch in the
                                    // same Activity. Recreating the Activity here caused the first-
                                    // run screen to be entered again on devices where the async
                                    // SharedPreferences write had not reached disk yet.
                                    runCatching {
                                        SettingsStore.setBooleanSync(
                                            this@MainActivity, "onboarding.complete", true
                                        )
                                    }
                                    showOnboarding = false
                                    startMetricsIfOnboarded()
                                },
                                modifier = if (showOnboarding) Modifier.fillMaxHeight() else Modifier.height(0.dp)
                            )

                            // Dashboard — always composed, visibility controlled by height
                            Column(modifier = if (!showOnboarding) Modifier.fillMaxHeight() else Modifier.height(0.dp)) {
                                if (configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                                    LandscapeGameCenterScreen(
                                        onExit = { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED },
                                        onNavigate = { selected ->
                                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                            selectedTab = selected.ordinal
                                            selectedSetting = null
                                        },
                                        onOpenGyro = {
                                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                            selectedTab = NavDestination.SETTINGS.ordinal
                                            selectedSetting = "Gyro Center"
                                        },
                                        onOpenProfiles = {
                                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                            selectedTab = NavDestination.GAMES.ordinal
                                            selectedSetting = null
                                        },
                                        modifier = Modifier.fillMaxHeight()
                                    )
                                } else {
                                    LandscapeGameCenterScreen(
                                        onExit = { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED },
                                        modifier = Modifier.height(0.dp)
                                    )
                                }
                                PeakNavigationShell(
                                    modifier = Modifier.fillMaxSize(),
                                    selected = destination,
                                    onDestinationSelected = { selected ->
                                        selectedTab = selected.ordinal
                                        if (selected != NavDestination.SETTINGS) selectedSetting = null
                                    },
                                    showNavigation = !(destination == NavDestination.SETTINGS && selectedSetting != null),
                                    content = { zone ->
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            // All zones are always composed to keep the Compose slot table balanced.
                                            // Visibility is controlled by height to prevent composition imbalance crashes.
                                            HomeScreen(
                                                profile = profile,
                                                engine = engine,
                                                onNavigate = { target ->
                                                    selectedTab = target.ordinal
                                                    selectedSetting = null
                                                },
                                                modifier = if (zone == NavDestination.HOME) Modifier.fillMaxHeight() else Modifier.height(0.dp)
                                            )
                                            GamesScreen(
                                                modifier = if (zone == NavDestination.GAMES) Modifier.fillMaxHeight() else Modifier.height(0.dp)
                                            )
                                            BoostScreen(
                                                profile = profile,
                                                engine = engine,
                                                onOpenPermissions = {
                                                    selectedTab = NavDestination.SETTINGS.ordinal
                                                    selectedSetting = "Permissions"
                                                },
                                                modifier = if (zone == NavDestination.BOOST) Modifier.fillMaxHeight() else Modifier.height(0.dp)
                                            )
                                            InsightsScreen(
                                                modifier = if (zone == NavDestination.INSIGHTS) Modifier.fillMaxHeight() else Modifier.height(0.dp)
                                            )
                                            SettingsHub(
                                                onOpenCategory = { selectedSetting = it },
                                                modifier = if (zone == NavDestination.SETTINGS && selectedSetting == null) {
                                                    Modifier.fillMaxHeight()
                                                } else {
                                                    Modifier.height(0.dp)
                                                }
                                            )
                                            SettingsDestination(
                                                title = selectedSetting ?: "About",
                                                profile = profile ?: DevicePerformanceProfile(),
                                                onBack = { selectedSetting = null },
                                                onRedeem = { selectedSetting = "Redeem Coupon" },
                                                modifier = if (selectedSetting != null) Modifier.fillMaxHeight() else Modifier.height(0.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        metricsHandler.removeCallbacks(metricsTicker)
        telemetryHandler.removeCallbacksAndMessages(null)
        telemetryThread.quitSafely()
        super.onDestroy()
    }
}
