package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.security.aesGcmDecrypt
import com.wild0408.nanxinshiguang.core.security.aesGcmEncrypt
import com.wild0408.nanxinshiguang.core.security.ecdsaSha256Sign
import com.wild0408.nanxinshiguang.core.security.generateEcP256KeyPair
import com.wild0408.nanxinshiguang.core.security.md5HexUpper
import com.wild0408.nanxinshiguang.core.security.pbkdf2HmacSha256
import com.wild0408.nanxinshiguang.core.security.secureRandomBytes
import com.wild0408.nanxinshiguang.core.security.sha256
import com.wild0408.nanxinshiguang.core.storage.FileSecureVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PortalMultiplatformAuthTest {
    @Test
    fun serviceCookiesStayOnTheirOwnHosts() {
        val jar = KtorPortalCookieJar()
        val library = "https://lib.nuist.edu.cn/"
        val portal = "https://authserver.nuist.edu.cn/authserver/login"
        jar.captureSetCookieHeaders(listOf("JSESSIONID=library; Path=/"), library)
        jar.captureSetCookieHeaders(listOf("JSESSIONID=portal; Path=/"), portal)
        assertEquals("JSESSIONID=library", jar.headerForUrl(library))
        assertEquals("JSESSIONID=portal", jar.headerForUrl(portal))
        assertEquals(null, jar.headerForUrl("https://meeting.nuist.edu.cn/"))
        jar.captureSetCookieHeaders(listOf("JSESSIONID=; Max-Age=0; Path=/"), library)
        assertEquals(null, jar.headerForUrl(library))
        assertEquals("JSESSIONID=portal", jar.headerForUrl(portal))
    }


    private val fs = FileSystem.SYSTEM

    private fun withTempDir(block: suspend CoroutineScope.(Path) -> Unit) = runBlocking {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "nanxin_portal_auth_test_${randomUuidV4()}"
        fs.createDirectories(dir)
        try {
            block(dir)
        } finally {
            runCatching { fs.deleteRecursively(dir) }
        }
    }

    @Test
    fun platformCryptoPrimitivesWorkAndVerifyIntegrity() {
        val key = secureRandomBytes(32)
        val iv = secureRandomBytes(12)
        val plain = "南信拾光 KMP AES-256-GCM 密文校验".encodeToByteArray()

        val cipher = aesGcmEncrypt(key, iv, plain)
        assertContentEquals(plain, aesGcmDecrypt(key, iv, cipher))

        val tampered = cipher.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        assertFails { aesGcmDecrypt(key, iv, tampered) }

        val salt = secureRandomBytes(16)
        val derived1 = pbkdf2HmacSha256("strong-passphrase", salt, 10_000, 256)
        val derived2 = pbkdf2HmacSha256("strong-passphrase", salt, 10_000, 256)
        assertEquals(32, derived1.size)
        assertContentEquals(derived1, derived2)

        assertEquals(32, sha256("nuist".encodeToByteArray()).size)
        assertEquals(32, md5HexUpper("nuist".encodeToByteArray()).length)

        val kp = generateEcP256KeyPair()
        assertEquals(32, kp.publicX.size)
        assertEquals(32, kp.publicY.size)
        val sig = ecdsaSha256Sign(kp.privateKeyPkcs8Der, "challenge-payload".encodeToByteArray())
        assertTrue(sig.isNotEmpty())
    }

    @Test
    fun filePortalCredentialRepositoryEncryptsAndReloads() = withTempDir { dir ->
        val vault1 = FileSecureVault(filesDir = dir)
        val repo1 = FilePortalCredentialRepository(filesDir = dir, secureVault = vault1)
        repo1.load()
        assertIs<PortalBindingState.Unbound>(repo1.state.value)

        val attestation = PortalWebAuthnCrypto.createRegistrationAttestation(
            rpId = "authserver.nuist.edu.cn",
            challengeRaw = PortalWebAuthnCrypto.base64UrlEncode(secureRandomBytes(32)),
        )
        val bundle = PortalPasskeyBundle(
            rpId = "authserver.nuist.edu.cn",
            credentialId = attestation.credentialIdB64Url,
            privateKeyPkcs8Pem = attestation.privateKeyPkcs8Pem,
            userId = "MjAyMzAwMDAwMDE=",
            anonBiometricsId = "anon-kmp-1",
            deviceName = "Desktop (南信拾光)",
            createdAt = 1_700_000_000_000L,
        )
        val profile = PortalUserProfile(
            name = "林拾光",
            studentId = "20230000001",
            departmentName = "大气科学学院",
            className = "大气2301",
            fetchedAt = 1_700_000_000_000L,
        )

        repo1.save(bundle)
        repo1.saveProfile(profile)

        // 重建 Vault 与 Repository 模拟进程重启
        val vault2 = FileSecureVault(filesDir = dir)
        val repo2 = FilePortalCredentialRepository(filesDir = dir, secureVault = vault2)
        repo2.load()
        val bound = assertIs<PortalBindingState.Bound>(repo2.state.value)
        assertEquals(bundle, bound.bundle)
        assertEquals(profile, repo2.profile.value)

        // 验证签名能力在反序列化后保持可用
        val sig = PortalWebAuthnCrypto.signAssertion(bound.bundle.privateKeyPkcs8Pem, "webauthn-test".encodeToByteArray())
        assertTrue(sig.isNotEmpty())

        // 验证跨设备口令导入导出互通
        val transfer = PortalCredentialTransfer()
        val exported = transfer.export(bundle, profile, "nuist-pass-2026")
        assertNotNull(exported)
        val imported = assertIs<PortalCredentialImportResult.Success>(transfer.import(exported, "nuist-pass-2026"))
        assertEquals(bundle, imported.bundle)
        assertEquals(profile, imported.profile)
        assertIs<PortalCredentialImportResult.WrongPassword>(transfer.import(exported, "wrong-pass-2026"))

        repo2.clear()
        assertIs<PortalBindingState.Unbound>(repo2.state.value)
        assertNull(repo2.profile.value)
    }

    @Test
    fun castgcStoreAndCasHtmlParserWorkAcrossPlatforms() = withTempDir { dir ->
        val vault = FileSecureVault(filesDir = dir)
        val store1 = PortalCastgcStore(filesDir = dir, secureVault = vault)
        store1.saveCastgc(userId = "u1", castgc = "TGT-KMP-001", nowMs = 1_000L)

        val store2 = PortalCastgcStore(filesDir = dir, secureVault = FileSecureVault(filesDir = dir))
        assertEquals("TGT-KMP-001", store2.loadValidCastgc("u1", nowMs = 5_000L))
        assertNull(store2.loadValidCastgc("u1", nowMs = 1_000L + PortalCastgcStore.DEFAULT_CASTGC_MAX_AGE_MS))

        val html = """
            <input type="hidden" id="pwdEncryptSalt" value="AbCdEfGh12345678" />
            <input type="hidden" id="execution" value="e2s1" />
            <input type="hidden" name="lt" value="LT-123" />
        """.trimIndent()
        val tokens = PortalCasHtmlParser.extractFormTokens(html)
        assertEquals("AbCdEfGh12345678", tokens.pwdEncryptSalt)
        assertEquals("e2s1", tokens.execution)
        assertEquals("LT-123", tokens.lt)

        val encrypted = IdsPasswordEncryptor.encrypt("Secret#123", "AbCdEfGh12345678")
        assertTrue(encrypted.isNotBlank() && encrypted != "Secret#123")

        val mfaHtml = """{"reAuthUserId":"20230000001","reAuthType":"3"}"""
        val ctx = PortalCasHtmlParser.parseMultiFactorContext(
            challengeUrl = "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do?service=https%3A%2F%2Fi.nuist.edu.cn%2Flogin",
            html = mfaHtml,
        )
        assertNotNull(ctx)
        assertEquals("20230000001", ctx.userId)
        assertEquals("3", ctx.reAuthType)
        assertEquals("https://i.nuist.edu.cn/login", ctx.service)

        // 新主题/脚本可能使用无引号 JS 变量、单引号或隐藏 input 输出挑战参数。
        val jsAssignment = """
            <script>
                var reAuthUserId = "20230000002";
                var reAuthType = '11';
                var service = "https://i.nuist.edu.cn/login";
            </script>
        """.trimIndent()
        val jsCtx = PortalCasHtmlParser.parseMultiFactorContext(
            challengeUrl = "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do",
            html = jsAssignment,
        )
        assertNotNull(jsCtx)
        assertEquals("20230000002", jsCtx.userId)
        assertEquals("11", jsCtx.reAuthType)
        assertEquals("https://i.nuist.edu.cn/login", jsCtx.service)

        val hiddenInput = """<input type="hidden" id="reAuthUserId" value="20230000003" />"""
        val inputCtx = PortalCasHtmlParser.parseMultiFactorContext(
            challengeUrl = "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do?reAuthType=3",
            html = hiddenInput,
        )
        assertNotNull(inputCtx)
        assertEquals("20230000003", inputCtx.userId)
        assertEquals("3", inputCtx.reAuthType)

        val urlOnly = PortalCasHtmlParser.parseMultiFactorContext(
            challengeUrl = "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do?reAuthUserId=20230000004&reAuthType=3",
            html = "<html></html>",
        )
        assertNotNull(urlOnly)
        assertEquals("20230000004", urlOnly.userId)
    }

    @Test
    fun cookieJarIsolatesAuthServerAndPersonalInfoPaths() = withTempDir { dir ->
        val vault = FileSecureVault(filesDir = dir)
        val jar = KtorPortalCookieJar(filesDir = dir, secureVault = vault)
        jar.captureSetCookieHeaders(
            listOf(
                "JSESSIONID=auth_sid; Path=/authserver",
                "JSESSIONID=personal_sid; Path=/personalInfo",
                "happyVoyage=trusted_token; Path=/; Max-Age=2592000",
            ),
            requestUrl = "https://authserver.nuist.edu.cn/authserver/login",
        )
        val authHeader = jar.headerForUrl("https://authserver.nuist.edu.cn/authserver/login").orEmpty()
        assertTrue(authHeader.contains("JSESSIONID=auth_sid"))
        assertTrue(authHeader.contains("happyVoyage=trusted_token"))

        val personalHeader = jar.headerForUrl("https://authserver.nuist.edu.cn/personalInfo/common/recheckUserInfo").orEmpty()
        assertTrue(personalHeader.contains("JSESSIONID=personal_sid"))
        assertTrue(personalHeader.contains("happyVoyage=trusted_token"))

        jar.savePersistedTrustedCookies()
        val jar2 = KtorPortalCookieJar(filesDir = dir, secureVault = FileSecureVault(filesDir = dir))
        jar2.loadPersistedTrustedCookies()
        assertEquals("trusted_token", jar2.findValue("happyVoyage"))
        assertEquals("", jar2.findValue("JSESSIONID"))
    }

    @Test
    fun cookieJarSplitsDarwinCombinedSetCookieHeader() {
        val jar = KtorPortalCookieJar()
        val merged = "CASTGC=TGT-1; Path=/authserver; Secure; HttpOnly, " +
            "JSESSIONID=SID-1; Path=/authserver; Secure; HttpOnly, " +
            "route=node-a; Path=/"
        jar.captureSetCookieHeaders(
            listOf(merged),
            requestUrl = "https://authserver.nuist.edu.cn/authserver/login",
        )
        val challengeHeader = jar.headerForUrl(
            "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do",
        ).orEmpty()
        assertTrue(challengeHeader.contains("CASTGC=TGT-1"))
        assertTrue(challengeHeader.contains("JSESSIONID=SID-1"))
        assertTrue(challengeHeader.contains("route=node-a"))
        assertEquals("TGT-1", jar.findValue("CASTGC"))
        assertEquals("SID-1", jar.findValue("JSESSIONID"))
    }

    @Test
    fun cookieJarDoesNotSplitExpiresDateComma() {
        val jar = KtorPortalCookieJar()
        val merged = "JSESSIONID=SID-2; Path=/authserver; Expires=Wed, 21 Oct 2026 07:28:00 GMT, " +
            "CASTGC=TGT-2; Path=/authserver"
        jar.captureSetCookieHeaders(
            listOf(merged),
            requestUrl = "https://authserver.nuist.edu.cn/authserver/login",
        )
        val header = jar.headerForUrl(
            "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do",
        ).orEmpty()
        assertTrue(header.contains("JSESSIONID=SID-2"))
        assertTrue(header.contains("CASTGC=TGT-2"))
    }

    @Test
    fun relativeLocationResolutionHandlesDotSegmentsAndQueryOnlyReferences() {
        val base = "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do?service=x"
        assertEquals(
            "https://authserver.nuist.edu.cn/authserver/login?service=y",
            resolveRelativeUrl(base, "../login?service=y"),
        )
        assertEquals(
            "https://authserver.nuist.edu.cn/authserver/reAuthCheck/other.do",
            resolveRelativeUrl(base, "other.do"),
        )
        assertEquals(
            "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do?reAuthType=3",
            resolveRelativeUrl(base, "?reAuthType=3"),
        )
        assertEquals(
            "https://authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do",
            resolveRelativeUrl(base, "//authserver.nuist.edu.cn/authserver/reAuthCheck/reAuthLoginView.do"),
        )
    }
}
