package com.wild0408.nanxinshiguang.feature.settings.ui

import com.wild0408.nanxinshiguang.core.ui.platform.PlatformCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AboutSharedContentTest {

    @Test
    fun sharedLicenseCatalogIsSortedAndComplete() {
        val libraries = SharedOpenSourceLicenses.defaultLibraries
        assertTrue(libraries.isNotEmpty())
        assertEquals(
            libraries.map { it.name.lowercase() }.sorted(),
            libraries.map { it.name.lowercase() },
        )
        assertEquals(libraries.size, libraries.map { it.id }.distinct().size)
        assertTrue(libraries.all { it.id.isNotBlank() && it.name.isNotBlank() && it.license.isNotBlank() })
        assertTrue(libraries.any { it.name == "NexioUI" })
        assertTrue(libraries.any { it.name == "SoftGlass" })
        assertTrue(libraries.any { it.name.startsWith("Ktor Client") })
    }

    @Test
    fun sharedDiagnosticsStateMapsCapabilitiesAndEnvironment() {
        val state = SharedSystemDiagnostics.createState(
            versionName = "2.17.0",
            versionCode = 35,
            platformLabel = "iOS 18.2",
            dataDirectory = "/var/mobile/Containers/Data/App",
            capabilities = PlatformCapabilities(
                supportsHomeScreenWidgets = true,
                supportsSystemShare = true,
                supportsKeyFileTransfer = true,
            ),
            environmentDetails = listOf("设备：iPhone 16 Pro"),
            extraItems = listOf(
                SystemDiagnosticsItem(
                    id = "storage",
                    label = "本地数据存储",
                    value = "可读写",
                ),
            ),
        )

        assertEquals("iOS 18.2", state.environmentTitle)
        assertEquals("南信拾光 v2.17.0 (35)", state.environmentSubtitle)
        assertEquals(
            listOf(
                "数据目录：/var/mobile/Containers/Data/App",
                "设备：iPhone 16 Pro",
            ),
            state.environmentDetails,
        )

        val itemsById = state.items.associateBy { it.id }
        assertTrue(itemsById.getValue("cap_home_screen_widgets").healthy)
        assertTrue(itemsById.getValue("cap_system_share").healthy)
        assertTrue(itemsById.getValue("cap_key_file_transfer").healthy)
        assertTrue(!itemsById.getValue("cap_alipay_app_pay").healthy)
        assertEquals("本地数据存储", itemsById.getValue("storage").label)

        assertTrue(state.diagnosticsText.contains("南信拾光 v2.17.0 (35)"))
        assertTrue(state.diagnosticsText.contains("平台：iOS 18.2"))
        assertTrue(state.diagnosticsText.contains("数据目录：/var/mobile/Containers/Data/App"))
        assertTrue(state.diagnosticsText.contains("本地数据存储：可读写"))
    }

    @Test
    fun customDiagnosticsTextOverridesGeneratedText() {
        val state = SharedSystemDiagnostics.createState(
            versionName = "2.17.0",
            versionCode = 35,
            platformLabel = "Desktop",
            diagnosticsText = "自定义诊断文本",
        )
        assertEquals("自定义诊断文本", state.diagnosticsText)
        assertTrue(state.environmentDetails.isEmpty())
    }
}
