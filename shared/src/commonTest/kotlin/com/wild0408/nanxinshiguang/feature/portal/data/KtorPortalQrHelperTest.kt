package com.wild0408.nanxinshiguang.feature.portal.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class KtorPortalQrHelperTest {

    @Test
    fun extractsUuidFromOfficialNuistQrUrl() {
        val url = "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-vA0WR0WhJwDJK1sXRYC"
        assertEquals("QR-vA0WR0WhJwDJK1sXRYC", KtorPortalQrHelper.extractNuistQrUuid(url))
    }

    @Test
    fun extractsUuidFromEncodedAndMixedCaseQuery() {
        val url = "https://AUTHSERVER.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?foo=1&UUID=QR-abc"
        assertEquals("QR-abc", KtorPortalQrHelper.extractNuistQrUuid(url))
    }

    @Test
    fun rejectsInvalidHostsPathsAndUuidValues() {
        assertNull(
            KtorPortalQrHelper.extractNuistQrUuid(
                "https://evil.example.com/authserver/qrCode/qrCodeLogin.do?uuid=QR-123",
            ),
        )
        assertNull(
            KtorPortalQrHelper.extractNuistQrUuid(
                "https://authserver.nuist.edu.cn/authserver/login?uuid=QR-123",
            ),
        )
        assertNull(KtorPortalQrHelper.extractNuistQrUuid("not-a-url"))
        assertNull(
            KtorPortalQrHelper.extractNuistQrUuid(
                "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-123%26evil%3D1",
            ),
        )
        assertNull(KtorPortalQrHelper.extractNuistQrUuid("   "))
    }

    @Test
    fun buildsLoginServiceUrlAndDefaultConfirmSpec() {
        assertEquals(
            "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-abc",
            KtorPortalQrHelper.buildQrLoginServiceUrl("QR-abc"),
        )
        val spec = KtorPortalQrHelper.buildQrConfirmSpec()
        assertEquals(
            "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeConfirm.do",
            spec.actionUrl,
        )
        assertEquals("GET", spec.method)
        assertEquals("", spec.fields["uuid"])
        assertEquals("", spec.fields["gid"])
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
        val spec = KtorPortalQrHelper.parseQrConfirmForm(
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
        val spec = KtorPortalQrHelper.parseQrConfirmSpec(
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

    @Test
    fun rejectsMissingOrNonHttpsConfirmAction() {
        assertNull(
            KtorPortalQrHelper.parseQrConfirmSpec(
                landedUrl = "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-abc",
                html = "<html><body>no confirm endpoint</body></html>",
                uuid = "QR-abc",
            ),
        )
        val evilScript = """
            <script>
            var contextPath = "/authserver";
            $.ajax({ url: "http://authserver.nuist.edu.cn/authserver/qrCode/qrCodeConfirm.do", data: {} });
            </script>
        """.trimIndent()
        assertNull(
            KtorPortalQrHelper.parseQrConfirmSpec(
                landedUrl = "https://authserver.nuist.edu.cn/authserver/qrCode/qrCodeLogin.do?uuid=QR-abc",
                html = evilScript,
                uuid = "QR-abc",
            ),
        )
    }
}
