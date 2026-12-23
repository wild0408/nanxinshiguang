package com.wild0408.nanxinshiguang.feature.sevenma.data

import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.storage.FileSecureVault
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.SYSTEM
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SevenMaCredentialStoreTest {
    @Test
    fun missingBalanceIsNotDisplayedAsZero() {
        val missing = SevenMaResponseParser.parseUserProfile(Json.parseToJsonElement("{}"), 11)
        val empty = SevenMaResponseParser.parseUserProfile(Json.parseToJsonElement("""{"money":"0.00"}"""), 11)
        assertEquals("", missing.balance)
        assertEquals("0.00", empty.balance)
    }

    @Test
    fun encryptedSessionSurvivesRestartAndCanBeRemoved() = runBlocking {
        val fs = FileSystem.SYSTEM
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "sevenma-${randomUuidV4()}"
        fs.createDirectories(dir)
        try {
            val credentials = SevenMaCredentials(
                SevenMaLoginPayload(token = "dummy-token", userId = 11, phone = "138****1234"),
                deviceId = "test-device",
            )
            val first = SevenMaCredentialStore(dir, FileSecureVault(dir))
            assertNull(first.read())
            first.save(credentials)
            val file = dir / "sevenma_session_kmp_v1.json"
            val raw = fs.read(file) { readUtf8() }
            assertFalse(raw.contains(credentials.login.token))
            assertFalse(raw.contains(credentials.login.phone))
            val restored = SevenMaCredentialStore(dir, FileSecureVault(dir))
            assertEquals(credentials, restored.read())
            restored.delete()
            assertNull(first.read())
            first.save(credentials.copy(login = credentials.login.copy(token = "")))
            assertNull(first.read())
            fs.write(file) { writeUtf8("""{"encrypted":"invalid","iv":"invalid"}""") }
            assertNull(first.read())
        } finally {
            fs.deleteRecursively(dir)
        }
    }
}
