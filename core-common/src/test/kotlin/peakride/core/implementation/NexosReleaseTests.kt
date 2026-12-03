package peakride.core.implementation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import peakride.core.input.AnalogMath
import peakride.core.input.BindingMode
import peakride.core.input.CoordinateMapper
import peakride.core.input.DisplayViewport
import peakride.core.input.MappingElement
import peakride.core.input.MappingInputKind
import peakride.core.input.MouseMath
import peakride.core.input.NormalizedPoint
import peakride.core.input.NormalizedRect
import peakride.core.permissions.AccessState
import peakride.core.permissions.PermissionManager
import peakride.core.profiles.GameProfileDocument
import peakride.core.report.SessionReport

class NexosReleaseTests {
    @Test
    fun coordinateMapperHandlesInsetsAndRoundTrip() {
        val viewport = DisplayViewport(widthPx = 2400, heightPx = 1080, insetLeftPx = 100, insetTopPx = 20, insetRightPx = 40, insetBottomPx = 20)
        val p = NormalizedPoint(0.5f, 0.5f)
        val (sx, sy) = CoordinateMapper.toScreenPoint(p, viewport)
        assertEquals(100f + 0.5f * 2260f, sx, 0.5f)
        assertEquals(20f + 0.5f * 1040f, sy, 0.5f)
        val back = CoordinateMapper.toNormalizedPoint(sx, sy, viewport)
        assertEquals(0.5f, back.x, 0.001f)
        assertEquals(0.5f, back.y, 0.001f)
    }

    @Test
    fun mouseMathAppliesDeadZoneAndSmoothing() {
        val (zx, zy) = MouseMath.transformDelta(1.5f, 1.5f, 1f, 1f, deadZone = 3f)
        assertEquals(0f, zx, 0.001f)
        assertEquals(0f, zy, 0.001f)

        val (mx, my) = MouseMath.transformDelta(10f, 0f, 2f, 1.5f, deadZone = 0f, acceleration = 1f, smoothing = 0.5f, prevX = 10f, prevY = 0f)
        assertEquals(15f, mx, 0.01f)
        assertEquals(0f, my, 0.01f)
    }

    @Test
    fun analogSensitivityCurveRespectsDeadZone() {
        assertEquals(0f, AnalogMath.applySensitivityCurve(0.05f, 0.1f, 1.5f, 1.5f), 0.001f)
        assertTrue(AnalogMath.applySensitivityCurve(0.8f, 0.1f, 1.0f, 2.0f) > 0f)
    }

    @Test
    fun permissionManagerTracksRequestsAndStatuses() {
        val mgr = PermissionManager()
        mgr.startSettingsFlow("overlay")
        val resumed = mgr.onReturnFromSettings()
        assertTrue(resumed.contains("overlay"))
        assertFalse(mgr.onReturnFromSettings().contains("overlay"))
        mgr.record("overlay", AccessState.GRANTED, 1234L, "Verified")
        assertEquals(AccessState.GRANTED, mgr.status("overlay")?.state)
    }

    @Test
    fun profileDocumentMigratesFromV1ToCurrent() {
        val v1 = GameProfileDocument(
            schemaVersion = 1,
            gamePackage = "com.tencent.ig",
            profileName = "PUBG",
            mappings = listOf(
                MappingElement("k1", MappingInputKind.KEYBOARD_KEY, "KEY_W", NormalizedRect(0.1f, 0.1f, 0.2f, 0.2f), bindingMode = BindingMode.HOLD)
            ),
            createdAtMs = 100L,
            updatedAtMs = 200L
        )
        assertTrue(v1.validate().isEmpty())
        val migrated = v1.migrated()
        assertEquals(GameProfileDocument.CURRENT_SCHEMA, migrated.schemaVersion)
        assertTrue(migrated.validate().isEmpty())
    }

    @Test
    fun sessionReportPreservesUnavailableFrameDataAndHistory() {
        val report = SessionReport(
            durationMs = 60_000L,
            gameName = "Test Game",
            averageFps = null,
            medianFps = null,
            minFps = null,
            onePercentLow = null,
            pointOnePercentLow = null,
            frameTimeStability = null,
            majorDrops = 0,
            stutterCount = 0,
            timeBelowTargetMs = 0L,
            peakTempC = 41.2,
            avgTempC = 39.5,
            batteryConsumedPercent = 2.0,
            networkQuality = "ping 24 ms, loss 0%",
            primaryBottleneck = "NONE",
            confidencePercent = 80,
            optimizationActions = emptyList(),
            successfulActions = emptyList(),
            rolledBackActions = emptyList(),
            performanceScore = 0,
            frameDataAvailable = false,
            gamePackage = "com.example.game",
            cpuHistory = listOf(22.0, 35.0),
            ramHistory = listOf(60.0, 61.0),
            thermalHistory = listOf(39.0, 41.2),
            recordingUsed = true
        )
        assertFalse(report.frameDataAvailable)
        assertTrue(report.recordingUsed)
        assertEquals(2, report.cpuHistory.size)
    }
}
