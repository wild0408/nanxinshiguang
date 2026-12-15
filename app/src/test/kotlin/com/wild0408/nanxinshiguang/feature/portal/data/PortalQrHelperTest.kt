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
        assertNull(PortalQrHelper.extractNuistQrUuid("https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-123%26evil%3D1"))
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

    @Test
    fun parsesConfirmScriptWithContextPath() {
        val html = """
            <script>
            var contextPath = "/authserver";
            function confirmLogin() {
                $.ajax({
                    type: "GET",
                    url: contextPath+"/qrCode/qrCodeConfirm.do",
                    dataType: "json",
                    data: {"uuid": "", "gid": ""},
                });
            }
            </script>
        """.trimIndent()
        val spec = PortalQrHelper.parseQrConfirmSpec(
            landedUrl = "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-abc",
            html = html,
            uuid = "QR-abc",
        )
        assertNotNull(spec)
        assertEquals("https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeConfirm.do", spec.actionUrl)
        assertEquals("GET", spec.method)
        assertEquals("", spec.fields["uuid"])
        assertEquals("", spec.fields["gid"])
    }
}
