package peakride.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import peakride.core.capabilities.*

class DeviceCapabilityTest {
    @Test fun `permission is not confused with unsupported`() {
        assertEquals(DeviceCapabilityState.PERMISSION_REQUIRED,
            CapabilityStateResolver.resolve(true, true, false, false))
        assertEquals(DeviceCapabilityState.UNSUPPORTED,
            CapabilityStateResolver.resolve(false, true, true, false))
    }

    @Test fun `full requires verified operation`() {
        assertEquals(DeviceCapabilityState.LIMITED,
            CapabilityStateResolver.resolve(true, true, true, null))
        assertEquals(DeviceCapabilityState.FULL,
            CapabilityStateResolver.resolve(true, true, true, true))
    }

    @Test fun `registry replaces by id and snapshots`() {
        val registry = CapabilityRegistry()
        val value = DeviceCapability("overlay", "Overlay", DeviceCapabilityState.FULL,
            emptyList(), "test", 1L)
        registry.update(value)
        assertNotNull(registry.get("overlay"))
        assertEquals(1, registry.snapshot("test device", 35, 2L).capabilities.size)
    }
}
