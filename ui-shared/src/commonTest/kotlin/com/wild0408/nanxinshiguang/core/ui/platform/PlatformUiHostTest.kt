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
        assertFalse(caps.supportsKeyFileTransfer)
        assertFalse(caps.supportsImageSave)
    }

    @Test
    fun keyFileTransferDefaultsToDisabledAndNeverInvokesCallbacks() {
        assertFalse(PlatformCapabilities().supportsKeyFileTransfer)

        var pickCallbackInvoked = false
        var saveCallbackInvoked = false
        val pickStarted = NoOpPlatformUiHost.pickFileBytes { pickCallbackInvoked = true }
        val saveStarted = NoOpPlatformUiHost.saveFileBytes(
            suggestedFileName = "nanxinshiguang-portal-key.json",
            bytes = byteArrayOf(1, 2, 3),
        ) { saveCallbackInvoked = true }

        assertFalse(pickStarted)
        assertFalse(saveStarted)
        assertFalse(pickCallbackInvoked)
        assertFalse(saveCallbackInvoked)
    }

    @Test
    fun decodeImageBitmapReturnsNullForEmptyOrGarbageBytes() {
        assertNull(decodeImageBitmap(ByteArray(0)))
        assertNull(decodeImageBitmap(byteArrayOf(1, 2, 3, 4)))
    }
}
