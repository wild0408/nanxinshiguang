package com.wild0408.nanxinshiguang.core.ui.platform

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlatformUiHostTest {

    @Test
    fun windowMetricsClassifiesCompactMediumAndExpanded() {
        assertTrue(PlatformWindowMetrics(390, 844).isCompact)
        assertTrue(PlatformWindowMetrics(700, 1024).isMedium)
        assertTrue(PlatformWindowMetrics(1200, 800).isExpanded)
    }

    @Test
    fun defaultCapabilitiesAreSafelyDisabled() {
        val caps = NoOpPlatformUiHost.capabilities
        assertFalse(caps.supportsSmsExpressSync)
        assertFalse(caps.supportsHomeScreenWidgets)
        assertFalse(caps.supportsAlipayAppPay)
    }

    @Test
    fun decodeImageBitmapReturnsNullForEmptyOrGarbageBytes() {
        assertNull(decodeImageBitmap(ByteArray(0)))
        assertNull(decodeImageBitmap(byteArrayOf(1, 2, 3, 4)))
    }
}
