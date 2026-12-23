package com.wild0408.nanxinshiguang.feature.pocketuni.data

import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.storage.FileSecureVault
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

class PocketUniSessionTest {
    private fun withDirectory(block: suspend (Path) -> Unit) = runBlocking {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / ("pu-test-" + randomUuidV4())
        FileSystem.SYSTEM.createDirectories(dir)
        try {
            block(dir)
        } finally {
            FileSystem.SYSTEM.deleteRecursively(dir)
        }
    }

    private fun session(dir: Path) = PocketUniSession(PocketUniClient(), dir, FileSecureVault(dir))

    @Test
    fun credentialsAndProfileSurviveRestartOnlyWithOriginalKey() = withDirectory { dir ->
        val first = session(dir)
        first.load()
        assertIs<PocketUniAuthState.LoggedOut>(first.auth.value)
        val creds = PocketUniCredentials("test-student", "test-passphrase", token = "test-token")
        val profile = PocketUniUserProfile(username = creds.username, realname = "test-name")
        first.saveSession(creds, profile)
        val raw = FileSystem.SYSTEM.read(dir / "pocketuni_v1.json") { readUtf8() }
        listOf(creds.username, creds.password, creds.token, profile.realname).forEach { assertFalse(raw.contains(it)) }

        val restored = session(dir)
        restored.load()
        assertEquals(PocketUniAuthState.LoggedIn(creds.username, creds.sid, true), restored.auth.value)
        assertEquals(profile, restored.profile.value)

        val wrongKey = PocketUniSession(PocketUniClient(), dir, FileSecureVault(dir / "other"))
        wrongKey.load()
        assertIs<PocketUniAuthState.Invalid>(wrongKey.auth.value)
        assertNull(wrongKey.profile.value)
    }

    @Test
    fun accountChangeDropsPreviousProfileAndPassword() = withDirectory { dir ->
        val first = session(dir)
        first.saveSession(PocketUniCredentials("old", "pw", token = "old-token"), PocketUniUserProfile(username = "old"))
        val qr = PocketUniCredentials("new", token = "new-token", loginMethod = "qrcode")
        first.saveSession(qr, null)
        val next = session(dir)
        next.load()
        assertNull(next.profile.value)
        assertEquals(PocketUniAuthState.LoggedIn(qr.username, qr.sid, false), next.auth.value)
    }

    @Test
    fun emptySessionCannotFetchPrivateData() = withDirectory { dir ->
        val anonymous = session(dir)
        assertFailsWith<PocketUniUnauthorizedException> { anonymous.fetchActivityList() }
        assertFailsWith<IllegalArgumentException> { anonymous.saveSession(PocketUniCredentials("user", token = ""), null) }
        assertIs<PocketUniAuthState.LoggedOut>(anonymous.auth.value)
    }
}
