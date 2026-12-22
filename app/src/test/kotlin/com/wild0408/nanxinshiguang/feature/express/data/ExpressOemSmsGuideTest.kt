package com.wild0408.nanxinshiguang.feature.express.data

import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.platform.oem.RomInfo
import com.wild0408.nanxinshiguang.core.platform.oem.RomType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpressOemSmsGuideTest {

    private fun rom(type: RomType) = RomInfo(
        type = type,
        versionName = "test",
        manufacturer = "test",
        brand = "test",
        model = "test",
        sdkInt = 35,
    )

    @Test
    fun xiaomi_blockedStatus_alwaysShowsWarningEvenWithSomeSms() {
        val hint = ExpressOemSmsGuide.resolveHint(
            romInfo = rom(RomType.HYPER_OS),
            status = OemNotificationSmsStatus.BLOCKED,
            hasSmsPermission = true,
            scannedSmsCount = 2,
            dismissed = false,
        )
        assertNotNull(hint)
        assertEquals(R.string.express_oem_xiaomi_blocked_title, hint.titleRes)
        assertTrue(hint.opensOemPermissionSettings)
        assertTrue(hint.isWarning)
    }

    @Test
    fun xiaomi_allowedStatus_returnsNull() {
        val hint = ExpressOemSmsGuide.resolveHint(
            romInfo = rom(RomType.HYPER_OS),
            status = OemNotificationSmsStatus.ALLOWED,
            hasSmsPermission = true,
            scannedSmsCount = 2,
            dismissed = false,
        )
        assertNull(hint)
    }

    @Test
    fun colorOs_originOs_huawei_honor_showHintOnlyWhenScanCountIsLow() {
        val cases = listOf(
            RomType.COLOR_OS to R.string.express_oem_coloros_title,
            RomType.ORIGIN_OS to R.string.express_oem_originos_title,
            RomType.HARMONY_OS to R.string.express_oem_huawei_honor_title,
            RomType.EMUI to R.string.express_oem_huawei_honor_title,
            RomType.MAGIC_OS to R.string.express_oem_huawei_honor_title,
        )

        cases.forEach { (romType, expectedTitle) ->
            val lowHint = ExpressOemSmsGuide.resolveHint(
                romInfo = rom(romType),
                status = OemNotificationSmsStatus.UNKNOWN,
                hasSmsPermission = true,
                scannedSmsCount = 2,
                dismissed = false,
            )
            assertNotNull(lowHint, "Expected low-scan hint for $romType")
            assertEquals(expectedTitle, lowHint.titleRes)
            assertTrue(lowHint.opensOemPermissionSettings)

            val normalHint = ExpressOemSmsGuide.resolveHint(
                romInfo = rom(romType),
                status = OemNotificationSmsStatus.UNKNOWN,
                hasSmsPermission = true,
                scannedSmsCount = 40,
                dismissed = false,
            )
            assertNull(normalHint, "Should stay quiet when inbox scan count is normal for $romType")
        }
    }

    @Test
    fun harmonyContainer_showsPasteFallbackEvenWithoutSmsPermission() {
        val hint = ExpressOemSmsGuide.resolveHint(
            romInfo = rom(RomType.HARMONY_CONTAINER),
            status = OemNotificationSmsStatus.UNSUPPORTED_CONTAINER,
            hasSmsPermission = false,
            scannedSmsCount = null,
            dismissed = false,
        )
        assertNotNull(hint)
        assertEquals(R.string.express_oem_container_title, hint.titleRes)
        assertFalse(hint.opensOemPermissionSettings)
    }

    @Test
    fun aosp_onlyShowsHintWhenZeroSmsScanned() {
        assertNull(
            ExpressOemSmsGuide.resolveHint(
                romInfo = rom(RomType.AOSP),
                status = OemNotificationSmsStatus.UNKNOWN,
                hasSmsPermission = true,
                scannedSmsCount = 2,
                dismissed = false,
            ),
        )
        val emptyHint = ExpressOemSmsGuide.resolveHint(
            romInfo = rom(RomType.AOSP),
            status = OemNotificationSmsStatus.UNKNOWN,
            hasSmsPermission = true,
            scannedSmsCount = 0,
            dismissed = false,
        )
        assertNotNull(emptyHint)
        assertEquals(R.string.express_oem_aosp_empty_title, emptyHint.titleRes)
        assertFalse(emptyHint.opensOemPermissionSettings)
    }
}
