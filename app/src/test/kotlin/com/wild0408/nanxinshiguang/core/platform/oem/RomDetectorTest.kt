package com.wild0408.nanxinshiguang.core.platform.oem

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RomDetectorTest {

    @Test
    fun `detects HyperOS and normalizes version label`() {
        val info = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "Xiaomi",
                brand = "Xiaomi",
                model = "24129PN74C",
                sdkInt = 36,
                hyperOsVersion = "OS2.0.10.0.VNACNXM",
                miuiVersion = "V816",
            ),
        )
        assertEquals(RomType.HYPER_OS, info.type)
        assertEquals("2.0", info.versionName)
        assertEquals("小米澎湃 OS 2.0", info.formattedLabel)
        assertEquals("实况通知 / 超级岛", info.liveNotificationFeatureName)
        assertTrue(info.supportsNativeLiveUpdate)
        assertTrue(info.isChineseOem)
    }

    @Test
    fun `detects ColorOS and prefers DND on OnePlus and OPPO devices`() {
        val info = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "OnePlus",
                brand = "OnePlus",
                model = "PJZ110",
                sdkInt = 36,
                oplusRomVersion = "V15.0.0",
            ),
        )
        assertEquals(RomType.COLOR_OS, info.type)
        assertEquals("15.0.0", info.versionName)
        assertEquals("实况通知 / 流体云", info.liveNotificationFeatureName)
        assertTrue(info.prefersDndOverSilent)
        assertTrue(info.supportsNativeLiveUpdate)
    }

    @Test
    fun `detects OriginOS for vivo and iQOO devices`() {
        val info = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "vivo",
                brand = "iQOO",
                model = "V2408A",
                sdkInt = 35,
                vivoOsVersion = "OriginOS 5",
            ),
        )
        assertEquals(RomType.ORIGIN_OS, info.type)
        assertEquals("5", info.versionName)
        assertEquals("实况通知 / 原子岛", info.liveNotificationFeatureName)
        assertFalse(info.supportsNativeLiveUpdate)
    }

    @Test
    fun `detects HarmonyOS 4 and distinguishes HarmonyOS 5 container environment`() {
        val harmony4 = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "HUAWEI",
                brand = "HUAWEI",
                model = "ALN-AL00",
                sdkInt = 31,
                harmonyVersion = "4.2.0",
                emuiVersion = "EmotionUI_14.2.0",
            ),
        )
        assertEquals(RomType.HARMONY_OS, harmony4.type)
        assertEquals("4.2.0", harmony4.versionName)
        assertFalse(harmony4.isContainerEnvironment)

        val container = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "HUAWEI",
                brand = "HUAWEI",
                model = "PLA-AL10",
                sdkInt = 33,
                harmonyVersion = "5.0",
                isHarmonyContainerSignal = true,
            ),
        )
        assertEquals(RomType.HARMONY_CONTAINER, container.type)
        assertTrue(container.isContainerEnvironment)
        assertFalse(container.supportsNativeLiveUpdate)

        val zhuoyiByInstaller = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "HUAWEI",
                brand = "HUAWEI",
                model = "ALN-AL00",
                sdkInt = 33,
                installerPackageName = "com.zhuoyi.appstore.lite",
            ),
        )
        assertEquals(RomType.HARMONY_CONTAINER, zhuoyiByInstaller.type)
        assertTrue(zhuoyiByInstaller.isContainerEnvironment)

        val ancoByHardware = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "HUAWEI",
                brand = "HUAWEI",
                model = "PURA70",
                hardware = "anco_kirin",
                sdkInt = 33,
            ),
        )
        assertEquals(RomType.HARMONY_CONTAINER, ancoByHardware.type)
        assertTrue(ancoByHardware.isContainerEnvironment)
    }

    @Test
    fun `detects Honor MagicOS separately from Huawei EMUI`() {
        val info = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "HONOR",
                brand = "HONOR",
                model = "BVL-AN16",
                sdkInt = 35,
                magicOsVersion = "MagicOS 9.0",
                emuiVersion = "EmotionUI_11.0",
            ),
        )
        assertEquals(RomType.MAGIC_OS, info.type)
        assertEquals("9.0", info.versionName)
        assertEquals("实况通知 / 灵动胶囊", info.liveNotificationFeatureName)
    }

    @Test
    fun `falls back cleanly to AOSP on Pixel and generic devices`() {
        val info = RomDetector.detect(
            SystemPropertiesSnapshot(
                manufacturer = "Google",
                brand = "google",
                model = "Pixel 9",
                sdkInt = 36,
            ),
        )
        assertEquals(RomType.AOSP, info.type)
        assertFalse(info.isChineseOem)
        assertFalse(info.prefersDndOverSilent)
        assertTrue(info.supportsNativeLiveUpdate)
    }

    @Test
    fun `OEM settings navigator builds non-empty candidates for all major Chinese ROMs`() {
        val pkg = "com.wild0408.nanxinshiguang"
        listOf(
            RomType.HYPER_OS,
            RomType.COLOR_OS,
            RomType.ORIGIN_OS,
            RomType.HARMONY_OS,
            RomType.MAGIC_OS,
        ).forEach { rom ->
            assertTrue(
                OemSettingsNavigator.buildBatteryCandidates(rom, pkg, "南信拾光").isNotEmpty(),
                "Expected battery candidates for $rom",
            )
            assertTrue(
                OemSettingsNavigator.buildAutoStartCandidates(rom, pkg).isNotEmpty(),
                "Expected autostart candidates for $rom",
            )
        }
        assertTrue(OemSettingsNavigator.buildBatteryCandidates(RomType.AOSP, pkg, "南信拾光").isEmpty())
    }
}
