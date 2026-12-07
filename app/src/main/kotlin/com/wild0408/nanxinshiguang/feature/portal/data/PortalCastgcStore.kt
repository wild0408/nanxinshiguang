package com.wild0408.nanxinshiguang.feature.portal.data

import android.content.Context
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.storage.CryptoResult
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import java.io.File
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val CASTGC_STORE_TAG = "PortalCastgcStore"
private const val CASTGC_FILE_NAME = "portal_castgc.json"

@Serializable
internal data class PersistedCastgc(
    val userId: String = "",
    val castgc: String = "",
    val savedAtMs: Long = 0L,
    val rateLimitUntilMs: Long = 0L,
)

@Serializable
private data class EncryptedCastgcEnvelope(
    val ciphertext: String = "",
    val iv: String = "",
)

/**
 * 加密持久化 CAS `CASTGC` 与频控冷却时间戳，支持冷启动复用登录态并避免频繁触发 CAS 限流。
 */
internal class PortalCastgcStore internal constructor(
    fileProvider: () -> File,
    private val encrypt: (String) -> CryptoResult?,
    private val decrypt: (String, String) -> String?,
) {
    constructor(
        context: Context,
        secureCrypto: SecureCrypto,
    ) : this(
        fileProvider = { File(context.filesDir, CASTGC_FILE_NAME) },
        encrypt = { plain -> secureCrypto.encrypt(plain) },
        decrypt = { cipher, iv -> secureCrypto.decrypt(cipher, iv) },
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val store = JsonFileStore.create<EncryptedCastgcEnvelope>(
        fileProvider = fileProvider,
        json = json,
        logTag = CASTGC_STORE_TAG,
    )

    private val mutex = Mutex()
    private var loaded = false
    private var cached: PersistedCastgc? = null

    suspend fun loadValidCastgc(
        userId: String,
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = DEFAULT_CASTGC_MAX_AGE_MS,
    ): String? = mutex.withLock {
        val record = readLocked() ?: return@withLock null
        if (record.userId != userId || record.castgc.isBlank()) return@withLock null
        val ageMs = nowMs - record.savedAtMs
        if (ageMs !in 0 until maxAgeMs) return@withLock null
        record.castgc
    }

    suspend fun saveCastgc(
        userId: String,
        castgc: String,
        nowMs: Long = System.currentTimeMillis(),
    ) = mutex.withLock {
        if (userId.isBlank() || castgc.isBlank()) return@withLock
        val updated = PersistedCastgc(
            userId = userId,
            castgc = castgc,
            savedAtMs = nowMs,
            rateLimitUntilMs = 0L,
        )
        writeLocked(updated)
    }

    suspend fun clearCastgc() = mutex.withLock {
        val existing = readLocked()
        val rateLimitUntil = existing?.rateLimitUntilMs ?: 0L
        if (rateLimitUntil > 0L) {
            writeLocked(PersistedCastgc(rateLimitUntilMs = rateLimitUntil))
        } else {
            cached = null
            loaded = true
            runCatching { store.delete() }
        }
    }

    suspend fun clearAll() = mutex.withLock {
        cached = null
        loaded = true
        runCatching { store.delete() }
    }

    suspend fun readRateLimitUntilMs(): Long = mutex.withLock {
        readLocked()?.rateLimitUntilMs ?: 0L
    }

    suspend fun saveRateLimitUntilMs(untilMs: Long) = mutex.withLock {
        val existing = readLocked() ?: PersistedCastgc()
        writeLocked(existing.copy(rateLimitUntilMs = untilMs))
    }

    private suspend fun readLocked(): PersistedCastgc? {
        if (loaded) return cached
        loaded = true
        val envelope = store.readOrNull() ?: return null
        if (envelope.ciphertext.isBlank() || envelope.iv.isBlank()) return null
        val decrypted = decrypt(envelope.ciphertext, envelope.iv)
        if (decrypted.isNullOrBlank()) {
            AppLog.w(CASTGC_STORE_TAG, "Failed to decrypt persisted CASTGC; ignoring stale file")
            return null
        }
        cached = runCatching { json.decodeFromString<PersistedCastgc>(decrypted) }
            .onFailure { AppLog.w(CASTGC_STORE_TAG, "Failed to parse persisted CASTGC: ${it.message}") }
            .getOrNull()
        return cached
    }

    private suspend fun writeLocked(value: PersistedCastgc) {
        val encoded = json.encodeToString(value)
        val cryptoResult = encrypt(encoded)
        if (cryptoResult == null) {
            AppLog.w(CASTGC_STORE_TAG, "Failed to encrypt CASTGC payload; keeping in-memory only")
            cached = value
            loaded = true
            return
        }
        runCatching {
            store.write(
                EncryptedCastgcEnvelope(
                    ciphertext = cryptoResult.encryptedData,
                    iv = cryptoResult.iv,
                ),
            )
            cached = value
            loaded = true
        }.onFailure { err ->
            AppLog.w(CASTGC_STORE_TAG, "Failed to persist CASTGC: ${err.message}")
        }
    }

    companion object {
        const val DEFAULT_CASTGC_MAX_AGE_MS: Long = 8 * 60 * 60 * 1000L
    }
}
