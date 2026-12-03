package peakride.core.common

import kotlin.test.Test
import kotlin.test.assertEquals

class VersionTest {
    @Test
    fun `version name is set`() {
        assertEquals("1.1.0", Version.NAME)
    }
}
