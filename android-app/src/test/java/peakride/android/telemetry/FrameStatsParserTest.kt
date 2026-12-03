package peakride.android.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FrameStatsParserTest {
    @Test fun parsesSurfaceFlingerPresentedTimestamps() {
        val output = """
            16666666
            0 1000000000 0
            0 1016666666 0
            0 1033333332 0
            0 1050000000 0
        """.trimIndent()
        val stats = FrameStatsCollector.parseSurfaceFlinger(output)
        assertNotNull(stats)
        assertEquals(60.0, stats!!.averageFps!!, 0.2)
        assertEquals(3, stats.frameCount)
    }

    @Test fun rejectsMalformedOrEmptyFrameData() {
        assertNull(FrameStatsCollector.parseSurfaceFlinger("no frame timestamps"))
        assertNull(FrameStatsCollector.parse("dumpsys gfxinfo returned no profile data"))
    }

    @Test fun parsesAverageFpsFallback() {
        val stats = FrameStatsCollector.parseFpsLine("fps=59.94")
        assertNotNull(stats)
        assertEquals(59.94, stats!!.averageFps!!, 0.001)
    }
}
