package com.wild0408.nanxinshiguang.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PlatformTest {

    @Test
    fun randomUuidV4ProducesValidUniqueRfc4122Strings() {
        val uuidRegex = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
        val a = randomUuidV4()
        val b = randomUuidV4()
        assertTrue(uuidRegex.matches(a), "Invalid UUID v4: $a")
        assertTrue(uuidRegex.matches(b), "Invalid UUID v4: $b")
        assertNotEquals(a, b)
    }

    @Test
    fun currentTimeMillisReturnsPositiveEpoch() {
        assertTrue(currentTimeMillis() > 1_700_000_000_000L)
    }

    @Test
    fun deviceProfileProviderSupportsHostBridgeOverrideAndReset() {
        val custom = DeviceProfile(
            manufacturer = "TestOEM",
            brand = "TestBrand",
            model = "TestModel",
            device = "dev0",
            board = "b0",
            hardware = "hw0",
            fingerprint = "fp0",
            osVersion = "15",
        )
        try {
            DeviceProfileProvider.install { custom }
            assertEquals(custom, DeviceProfileProvider.current())
        } finally {
            DeviceProfileProvider.reset()
        }
        assertNotEquals("TestModel", DeviceProfileProvider.current().model)
    }
}
