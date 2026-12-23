package com.wild0408.nanxinshiguang.core.storage

import com.wild0408.nanxinshiguang.core.security.aesGcmDecrypt
import com.wild0408.nanxinshiguang.core.security.aesGcmEncrypt
import com.wild0408.nanxinshiguang.core.security.pbkdf2HmacSha256
import com.wild0408.nanxinshiguang.core.security.secureRandomBytes
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

data class CryptoResult(
    val encryptedData: String,
    val iv: String,
)

/**
 * 使用调用方口令派生的对称加密结果。
 * 与 [CryptoResult] 不同，这里的密钥不依赖设备密钥库，因此结果可以随文件迁移到其他设备。
 */
data class PasswordCryptoResult(
    val encryptedData: String,
    val iv: String,
    val salt: String,
    val iterations: Int,
)

/** 口令派生默认迭代次数，导入时以文件内记录的值为准。 */
const val DEFAULT_PBKDF2_ITERATIONS: Int = 120_000

/** 本机凭据对称加密接口（Android 由 KeyStore 实现，Desktop/iOS/HarmonyOS 由跨平台主密钥库实现）。 */
interface SecureVault {
    fun encrypt(data: String): CryptoResult?
    fun decrypt(encryptedData: String, ivString: String): String?
}

/** 跨设备口令加密接口（PBKDF2-HMAC-SHA256 + AES-256-GCM，四端字节级互通）。 */
interface PasswordCrypto {
    fun encryptWithPassword(data: String, password: String, iterations: Int = DEFAULT_PBKDF2_ITERATIONS): PasswordCryptoResult?
    fun decryptWithPassword(
        encryptedData: String,
        ivString: String,
        salt: String,
        iterations: Int,
        password: String,
    ): String?
}

/**
 * 纯跨平台口令加解密实现（与 Android `SecureCrypto` 格式 100% 互通）。
 */
object PlatformPasswordCrypto : PasswordCrypto {
    private const val SALT_BYTES = 16
    private const val GCM_IV_BYTES = 12
    private const val KEY_BITS = 256

    @OptIn(ExperimentalEncodingApi::class)
    override fun encryptWithPassword(
        data: String,
        password: String,
        iterations: Int,
    ): PasswordCryptoResult? {
        if (data.isEmpty() || password.isEmpty() || iterations <= 0) return null
        return runCatching {
            val salt = secureRandomBytes(SALT_BYTES)
            val iv = secureRandomBytes(GCM_IV_BYTES)
            val key = pbkdf2HmacSha256(password = password, salt = salt, iterations = iterations, keyBits = KEY_BITS)
            val cipher = aesGcmEncrypt(key = key, iv = iv, plaintext = data.encodeToByteArray())
            PasswordCryptoResult(
                encryptedData = Base64.Default.encode(cipher),
                iv = Base64.Default.encode(iv),
                salt = Base64.Default.encode(salt),
                iterations = iterations,
            )
        }.getOrNull()
    }

    @OptIn(ExperimentalEncodingApi::class)
    override fun decryptWithPassword(
        encryptedData: String,
        ivString: String,
        salt: String,
        iterations: Int,
        password: String,
    ): String? {
        if (encryptedData.isEmpty() || ivString.isEmpty() || salt.isEmpty() || password.isEmpty()) return null
        if (iterations <= 0) return null
        return runCatching {
            val saltBytes = Base64.Default.decode(salt.trim())
            val ivBytes = Base64.Default.decode(ivString.trim())
            val cipherBytes = Base64.Default.decode(encryptedData.trim())
            val key = pbkdf2HmacSha256(password = password, salt = saltBytes, iterations = iterations, keyBits = KEY_BITS)
            aesGcmDecrypt(key = key, iv = ivBytes, ciphertextWithTag = cipherBytes).decodeToString()
        }.getOrNull()
    }
}

/**
 * 跨平台本地加密凭证库（基于 AES-256-GCM + 本地主密钥文件，供 Desktop / iOS / HarmonyOS 使用）。
 * 后续在 macOS / iOS / 鸿蒙可平滑替换主密钥来源为系统 Keychain / HUKS，无需变更密文文件格式。
 */
class FileSecureVault(
    filesDir: Path,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
    keyFileName: String = ".nanxin_vault_master.key",
) : SecureVault, PasswordCrypto by PlatformPasswordCrypto {

    private val keyPath: Path = filesDir / keyFileName
    private var cachedMasterKey: ByteArray? = null

    @OptIn(ExperimentalEncodingApi::class)
    private fun loadOrCreateMasterKey(): ByteArray {
        cachedMasterKey?.let { return it }
        val existing = runCatching {
            if (fileSystem.exists(keyPath)) {
                val raw = fileSystem.read(keyPath) { readUtf8() }.trim()
                Base64.Default.decode(raw).takeIf { it.size == 32 }
            } else {
                null
            }
        }.getOrNull()
        if (existing != null) {
            cachedMasterKey = existing
            return existing
        }
        val fresh = secureRandomBytes(32)
        runCatching {
            keyPath.parent?.let { fileSystem.createDirectories(it) }
            fileSystem.write(keyPath) { writeUtf8(Base64.Default.encode(fresh)) }
        }
        cachedMasterKey = fresh
        return fresh
    }

    @OptIn(ExperimentalEncodingApi::class)
    override fun encrypt(data: String): CryptoResult? {
        if (data.isEmpty()) return null
        return runCatching {
            val key = loadOrCreateMasterKey()
            val iv = secureRandomBytes(12)
            val cipher = aesGcmEncrypt(key = key, iv = iv, plaintext = data.encodeToByteArray())
            CryptoResult(
                encryptedData = Base64.Default.encode(cipher),
                iv = Base64.Default.encode(iv),
            )
        }.getOrNull()
    }

    @OptIn(ExperimentalEncodingApi::class)
    override fun decrypt(encryptedData: String, ivString: String): String? {
        if (encryptedData.isEmpty() || ivString.isEmpty()) return null
        return runCatching {
            val key = loadOrCreateMasterKey()
            val iv = Base64.Default.decode(ivString.trim())
            val cipher = Base64.Default.decode(encryptedData.trim())
            aesGcmDecrypt(key = key, iv = iv, ciphertextWithTag = cipher)
                .decodeToString()
                .replace("\u0000", "")
                .trim()
        }.getOrNull()
    }
}
