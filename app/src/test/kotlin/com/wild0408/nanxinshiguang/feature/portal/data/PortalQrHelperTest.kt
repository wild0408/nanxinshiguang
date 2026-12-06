package com.wild0408.nanxinshiguang.feature.portal.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PortalQrHelperTest {

    @Test
    fun extractsUuidFromOfficialNuistQrUrl() {
        val url = "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-vA0WR0WhJwDJK1sXRYC"
        assertEquals("QR-vA0WR0WhJwDJK1sXRYC", PortalQrHelper.extractNuistQrUuid(url))
    }

    @Test
    fun rejectsNonNuistHosts() {
        assertNull(PortalQrHelper.extractNuistQrUuid("https://evil.example.com/authserver/qrCode/qrCodeLogin.do?uuid=QR-123"))
        assertNull(PortalQrHelper.extractNuistQrUuid("https://authserver.nuist.edu.cn/authserver/login"))
        assertNull(PortalQrHelper.extractNuistQrUuid("not-a-url"))
    }

    @Test
    fun parsesConfirmFormFromHtml() {
        val html = """
            <html><body>
              <form action="/authserver/qrCode/confirm.do" method="post">
                <input type="hidden" name="uuid" value="QR-abc" />
                <input type="hidden" name="lt" value="LT-123" />
              </form>
            </body></html>
        """.trimIndent()
        val spec = PortalQrHelper.parseQrConfirmForm(
            landedUrl = "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-abc",
            html = html,
            uuid = "QR-abc",
        )
        assertNotNull(spec)
        assertEquals("https://authserver.nuist.edu.cn/authserver/qrCode/confirm.do", spec.actionUrl)
        assertEquals("POST", spec.method)
        assertEquals("QR-abc", spec.fields["uuid"])
        assertEquals("LT-123", spec.fields["lt"])
    }
}
