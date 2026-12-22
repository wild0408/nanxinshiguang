package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.storage.CryptoResult
import com.wild0408.nanxinshiguang.core.sync.RealtimeRefreshSource
import com.wild0408.nanxinshiguang.core.sync.RealtimeServiceRefreshCoordinator
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PortalCastgcAndRateLimitTest {

    @Test
    fun isCasRateLimitedResponseDetectsHttp429() {
        assertTrue(isCasRateLimitedResponse(429, ""))
        assertTrue(isCasRateLimitedResponse(429, "Too Many Requests"))
    }

    @Test
    fun isCasRateLimitedResponseDetectsChineseRateLimitTips() {
        val htmlTip = """
            <html><body>
            <span id="msg" class="auth_error">当前账号登录频繁，请稍后再试</span>
            </body></html>
        """.trimIndent()
        assertTrue(isCasRateLimitedResponse(200, htmlTip))
        assertTrue(isCasRateLimitedResponse(200, "操作频繁，请稍后重试"))
        assertTrue(isCasRateLimitedResponse(200, "访问频繁"))
        assertTrue(isCasRateLimitedResponse(200, "登录次数过多"))
        assertTrue(isCasRateLimitedResponse(200, "账号已被锁定"))
    }

    @Test
    fun isCasRateLimitedResponseReturnsFalseForNormalLoginPage() {
        val normalLoginHtml = """
            <!doctype html>
            <html><body>
            <form action="/authserver/login" method="post">
              <input type="hidden" name="execution" value="e1s1" />
              <input type="text" name="username" />
            </form>
            </body></html>
        """.trimIndent()
        assertFalse(isCasRateLimitedResponse(200, normalLoginHtml))
        assertFalse(isCasRateLimitedResponse(200, ""))
        assertFalse(isCasRateLimitedResponse(302, ""))
    }

    @Test
    fun castgcStorePersistsExpiresAndHandlesRateLimit() = runBlocking {
        val tempDir = Files.createTempDirectory("castgc-store-test").toFile()
        try {
            val file = File(tempDir, "portal_castgc.json")
            val store1 = createTestCastgcStore(file)

            store1.saveCastgc(userId = "20230001", castgc = "TGT-123456", nowMs = 10_000L)

            val store2 = createTestCastgcStore(file)
            assertEquals("TGT-123456", store2.loadValidCastgc("20230001", nowMs = 20_000L))
            assertNull(store2.loadValidCastgc("20230002", nowMs = 20_000L))
            assertNull(
                store2.loadValidCastgc(
                    userId = "20230001",
                    nowMs = 10_000L + PortalCastgcStore.DEFAULT_CASTGC_MAX_AGE_MS,
                ),
            )

            store2.saveRateLimitUntilMs(999_000L)
            store2.clearCastgc()

            val store3 = createTestCastgcStore(file)
            assertNull(store3.loadValidCastgc("20230001", nowMs = 20_000L))
            assertEquals(999_000L, store3.readRateLimitUntilMs())

            store3.saveCastgc(userId = "20230001", castgc = "TGT-NEW", nowMs = 30_000L)
            assertEquals(0L, store3.readRateLimitUntilMs())

            store3.clearAll()
            val store4 = createTestCastgcStore(file)
            assertNull(store4.loadValidCastgc("20230001", nowMs = 35_000L))
            assertEquals(0L, store4.readRateLimitUntilMs())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun realtimeRefreshCooldownPersistsAcrossColdStartAndClearsOnReset() = runBlocking {
        val tempDir = Files.createTempDirectory("refresh-meta-test").toFile()
        try {
            val metaFile = File(tempDir, "realtime_refresh_meta.json")
            var nowMs = 100_000L
            var calls = 0

            val firstSession = RealtimeServiceRefreshCoordinator(
                sources = listOf(RealtimeRefreshSource("card") { calls++ }),
                minRefreshIntervalMs = 5 * 60 * 1000L,
                clockMs = { nowMs },
                accountEpochProvider = { 0L },
                metaFile = metaFile,
            )
            firstSession.refreshOnAppStart()
            assertEquals(1, calls)

            // Cold restart within 5-minute cooldown should skip refresh
            nowMs += 2 * 60 * 1000L
            val secondSession = RealtimeServiceRefreshCoordinator(
                sources = listOf(RealtimeRefreshSource("card") { calls++ }),
                minRefreshIntervalMs = 5 * 60 * 1000L,
                clockMs = { nowMs },
                accountEpochProvider = { 0L },
                metaFile = metaFile,
            )
            secondSession.refreshOnAppStart()
            assertEquals(1, calls)

            // resetCooldown() clears both memory and persisted metadata
            secondSession.resetCooldown()
            nowMs += 1_000L
            val thirdSession = RealtimeServiceRefreshCoordinator(
                sources = listOf(RealtimeRefreshSource("card") { calls++ }),
                minRefreshIntervalMs = 5 * 60 * 1000L,
                clockMs = { nowMs },
                accountEpochProvider = { 0L },
                metaFile = metaFile,
            )
            thirdSession.refreshOnAppStart()
            assertEquals(2, calls)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun createTestCastgcStore(file: File): PortalCastgcStore =
        PortalCastgcStore(
            storePath = okio.Path.Companion.run { file.toOkioPath() },
            encrypt = { plain ->
                CryptoResult(
                    encryptedData = Base64.getEncoder().encodeToString(plain.toByteArray(Charsets.UTF_8)),
                    iv = "test-iv",
                )
            },
            decrypt = { cipher, iv ->
                if (iv != "test-iv") {
                    null
                } else {
                    String(Base64.getDecoder().decode(cipher), Charsets.UTF_8)
                }
            },
        )
}
