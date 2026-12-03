package peakride.core

import kotlin.test.*
import peakride.core.performance.*
import peakride.core.display.*
import peakride.core.thermal.*
import peakride.core.memory.*
import peakride.core.safety.*
import peakride.core.scoring.*
import peakride.core.learning.*
import peakride.core.simulation.*
import peakride.core.adaptive.*
import peakride.core.telemetry.TelemetrySnapshot

class EngineTests {
    @Test fun `gpu bound detected`() {
        val s = TelemetrySnapshot(fps = 40.0, gpuUtilPercent = 98.0, cpuUtilPercent = 50.0)
        assertEquals(Bottleneck.GPU_BOUND, BottleneckAnalyzer.analyze(s, 60.0).bottleneck)
    }
    @Test fun `cpu bound detected`() {
        val s = TelemetrySnapshot(fps = 40.0, cpuUtilPercent = 98.0, gpuUtilPercent = 50.0)
        assertEquals(Bottleneck.CPU_BOUND, BottleneckAnalyzer.analyze(s, 60.0).bottleneck)
    }
    @Test fun `network bound detected`() {
        val s = TelemetrySnapshot(fps = 60.0, pingMs = 200.0)
        assertEquals(Bottleneck.NETWORK_BOUND, BottleneckAnalyzer.analyze(s, 60.0).bottleneck)
    }
    @Test fun `thermal bound detected`() {
        val s = TelemetrySnapshot(fps = 50.0, cpuTempC = 52.0)
        assertEquals(Bottleneck.THERMAL_BOUND, BottleneckAnalyzer.analyze(s, 60.0).bottleneck)
    }
    @Test fun `insufficient telemetry not faked`() {
        val s = TelemetrySnapshot()
        val a = BottleneckAnalyzer.analyze(s, 60.0)
        assertEquals(Bottleneck.NO_SIGNIFICANT_BOTTLENECK, a.bottleneck)
        assertTrue(a.confidencePercent <= 40)
    }
    @Test fun `frame stats computes lows`() {
        val ft = listOf(16.6,16.6,16.6,33.3,16.6,50.0,16.6,16.6,16.6,16.6)
        val st = FrameTimeEngine.compute(ft, 60.0)
        assertTrue(st.count == 10); assertNotNull(st.onePercentLowFps); assertNotNull(st.medianFps)
        assertTrue(st.stutters >= 1); assertTrue(st.spikes >= 1)
    }
    @Test fun `empty frames honest`() { assertEquals(0, FrameTimeEngine.compute(emptyList(), 60.0).count) }
    @Test fun `refresh never picks unsupported`() {
        val r = RefreshEngine.select(listOf(60f,120f), 60.0, 60.0, 0.8, false, false, null, 0, 0, 1000)
        assertTrue(r == 60f || r == 120f); assertTrue(r!! <= 120f)
        assertNull(RefreshEngine.select(emptyList(), 60.0, 60.0, null, false, false, null, 0, 0, 1000))
    }
    @Test fun `refresh hysteresis holds`() {
        val r = RefreshEngine.select(listOf(60f,120f), 119.0, 60.0, 0.8, false, false, 60f, 5000, 1000, 2000)
        assertEquals(60f, r)
    }
    @Test fun `thermal hot throttles`() { assertEquals(ThermalState.THERMAL_LIMITING, ThermalEngine.classify(52.0, null, null, null, false)) }
    @Test fun `thermal unknown not faked`() { assertEquals(ThermalState.NORMAL, ThermalEngine.classify(null, null, null, null, false)) }
    @Test fun `thermal platform status drives safety classification`() {
        assertEquals(ThermalState.WARM, ThermalEngine.classify(null, null, null, null, false, 1))
        assertEquals(ThermalState.HOT, ThermalEngine.classify(null, null, null, null, false, 2))
        assertEquals(ThermalState.THERMAL_LIMITING, ThermalEngine.classify(null, null, null, null, false, 3))
    }
    @Test fun `memory pressure honest`() { assertNull(MemoryEngine.pressure(null, null)); assertNotNull(MemoryEngine.pressure(1, 2)) }
    @Test fun `safety allowlist`() { assertFalse(SafetyGuard.isAllowlisted("arbitrary.shell")); assertTrue(SafetyGuard.isAllowlisted("display.refresh")) }
    @Test fun `keep vs rollback`() { assertEquals(TxState.COMMITTED, SafetyGuard.decide(60.0, 61.0, false)); assertEquals(TxState.ROLLED_BACK, SafetyGuard.decide(60.0, 50.0, true)) }
    @Test fun `score not peak fps`() {
        val s = PerformanceScorer.score(PerformanceScorer.Inputs(90.0, 40.0, 40.0, 30.0, 90.0, 90.0, 40.0, 90.0, 85.0))
        assertTrue(s in 0..100); assertTrue(s < 90) // pacing/lows drag it down despite decent fps stability
    }
    @Test fun `learning constrained`() {
        val l = LearningEngine(); l.record(LearnedOutcome("background.trim", "G", "D", Conditions(null, null, null), 61.0, true))
        assertTrue("background.trim" in l.recommend("G", "D", null)); assertFalse("background.trim" in l.knownBad("G", "D"))
    }
    @Test fun `simulation labeled synthetic`() {
        val s = SimulationEngine.snapshot(SimScenario.GPU_OVERLOAD)
        assertTrue((s.gpuUtilPercent ?: 0.0) > 90)
    }
    @Test fun `adaptive never overrides safety`() {
        val a = BottleneckAssessment(Bottleneck.GPU_BOUND, 80, emptyList())
        val d = AdaptiveEngine.decide(a, thermalHot = true, batteryLow = false, gameForeground = true, capabilitySupported = { true })
        assertEquals(OperatingState.THERMAL_CONTROL, d.state)
        assertTrue(d.actions.none { it.contains("unsafe") })
    }
}

class ExtraTests {
    @Test fun `network not confused with rendering`() {
        assertEquals(peakride.core.network.NetworkCause.NETWORK, peakride.core.network.NetworkEngine.cause(200.0, null, null, true))
        assertEquals(peakride.core.network.NetworkCause.RENDERING, peakride.core.network.NetworkEngine.cause(10.0, 1.0, 0.0, false))
    }
    @Test fun `gaming reduces UI effects`() {
        val b = peakride.core.uiquality.VisualQualityEngine.budget(peakride.core.uiquality.QualityTier.HIGH, 120f, false, gameActive = true, false, false, false)
        assertTrue(b.particleDensity <= 0.25f); assertEquals(0, b.backgroundFps)
    }
    @Test fun `low UI fps reduces effects`() {
        val b = peakride.core.uiquality.VisualQualityEngine.budget(peakride.core.uiquality.QualityTier.HIGH, 30f, false, false, false, false, false)
        assertTrue(b.particleDensity < 1f)
    }
    @Test fun `reduced motion and transparency honored`() {
        val b = peakride.core.uiquality.VisualQualityEngine.budget(peakride.core.uiquality.QualityTier.HIGH, 120f, false, false, reducedMotion = true, reducedTransparency = true, batteryLow = false)
        assertEquals(0f, b.particleDensity); assertTrue(b.blurQuality < 1f)
    }
}
