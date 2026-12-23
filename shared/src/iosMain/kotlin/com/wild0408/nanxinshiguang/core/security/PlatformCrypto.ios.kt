package com.wild0408.nanxinshiguang.core.security

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CCKeyDerivationPBKDF
import platform.CoreCrypto.CC_MD5
import platform.CoreCrypto.CC_MD5_DIGEST_LENGTH
import platform.CoreCrypto.CC_SHA256
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreCrypto.kCCPBKDF2
import platform.CoreCrypto.kCCPRFHmacAlgSHA256
import platform.CoreCrypto.kCCSuccess
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

private const val AES_GCM_TAG_BYTES = 16
private const val EC_P256_COORDINATE_BYTES = 32

/**
 * iOS Swift CryptoKit / Security.framework 桥接点：
 * - SHA-256、MD5、PBKDF2、安全随机数直接通过 CommonCrypto / Security C 互操作实现；
 * - AES-GCM 与 P-256 PKCS#8 密钥生成/签名由 iOS 宿主 Swift 侧（CryptoKit）注入，保持与 Android/JVM 字节级兼容。
 *
 * 失败约定：Swift 闭包不向 Kotlin 抛出未捕获异常，而是在 AEAD 认证失败/参数非法时返回空 ByteArray，
 * 由下方 actual 函数校验并转为可捕获的 Kotlin 异常，避免整个 App 崩溃。
 */
object IosSecurityBridge {
    var aesGcmEncryptDelegate: ((key: ByteArray, iv: ByteArray, plaintext: ByteArray) -> ByteArray)? = null
    var aesGcmDecryptDelegate: ((key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray) -> ByteArray)? = null
    var generateEcP256Delegate: (() -> EcP256KeyPair)? = null
    var ecdsaSignDelegate: ((privateKeyPkcs8Der: ByteArray, data: ByteArray) -> ByteArray)? = null
}

@OptIn(ExperimentalForeignApi::class)
actual fun secureRandomBytes(size: Int): ByteArray {
    if (size <= 0) return ByteArray(0)
    val out = ByteArray(size)
    val status = out.usePinned { pin ->
        SecRandomCopyBytes(kSecRandomDefault, size.toULong(), pin.addressOf(0))
    }
    check(status == errSecSuccess) { "SecRandomCopyBytes failed with status=$status" }
    return out
}

@OptIn(ExperimentalForeignApi::class)
actual fun sha256(data: ByteArray): ByteArray {
    val digest = UByteArray(CC_SHA256_DIGEST_LENGTH)
    data.usePinned { inPin ->
        digest.usePinned { outPin ->
            CC_SHA256(
                if (data.isEmpty()) null else inPin.addressOf(0),
                data.size.toUInt(),
                outPin.addressOf(0),
            )
        }
    }
    return ByteArray(digest.size) { digest[it].toByte() }
}

@OptIn(ExperimentalForeignApi::class)
actual fun md5HexUpper(data: ByteArray): String {
    val digest = UByteArray(CC_MD5_DIGEST_LENGTH)
    data.usePinned { inPin ->
        digest.usePinned { outPin ->
            CC_MD5(
                if (data.isEmpty()) null else inPin.addressOf(0),
                data.size.toUInt(),
                outPin.addressOf(0),
            )
        }
    }
    val hex = "0123456789ABCDEF"
    return buildString(digest.size * 2) {
        digest.forEach { b ->
            val v = b.toInt() and 0xFF
            append(hex[v ushr 4])
            append(hex[v and 0x0F])
        }
    }
}

actual fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray {
    val delegate = IosSecurityBridge.aesGcmEncryptDelegate
        ?: error("IosSecurityBridge.aesGcmEncryptDelegate is not installed by iOS CryptoKit host")
    val encrypted = delegate(key, iv, plaintext)
    // 合法 AES-GCM 输出（ciphertext || 16 字节 Tag）至少包含 16 字节 Tag。
    if (encrypted.size < AES_GCM_TAG_BYTES) {
        error("IosSecurityBridge.aesGcmEncryptDelegate failed: truncated ciphertext")
    }
    return encrypted
}

actual fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray): ByteArray {
    val delegate = IosSecurityBridge.aesGcmDecryptDelegate
        ?: error("IosSecurityBridge.aesGcmDecryptDelegate is not installed by iOS CryptoKit host")
    val plaintext = delegate(key, iv, ciphertextWithTag)
    // Swift 桥接在 GCM 认证失败/参数无效时返回空数组，Kotlin 侧统一抛错，保持与 JVM/Android
    // `AES/GCM/NoPadding` 一致的可捕获异常语义。业务层加解密均拒绝空明文，故空结果一律按失败处理，
    // 避免把伪造的 16 字节 Tag 误判为合法空明文。
    if (plaintext.isEmpty()) {
        error("IosSecurityBridge.aesGcmDecryptDelegate failed: authentication failed or invalid parameters")
    }
    return plaintext
}

@OptIn(ExperimentalForeignApi::class)
actual fun pbkdf2HmacSha256(
    password: String,
    salt: ByteArray,
    iterations: Int,
    keyBits: Int,
): ByteArray {
    val pwdBytes = password.encodeToByteArray()
    val derived = UByteArray(keyBits / 8)
    val status = pwdBytes.usePinned { pwdPin ->
        salt.usePinned { saltPin ->
            derived.usePinned { outPin ->
                CCKeyDerivationPBKDF(
                    algorithm = kCCPBKDF2,
                    // platform.CoreCrypto 将 const char* password 桥接为 String?（自动转 UTF-8 C 字符串）。
                    password = if (pwdBytes.isEmpty()) null else password,
                    passwordLen = pwdBytes.size.toULong(),
                    salt = if (salt.isEmpty()) null else saltPin.addressOf(0).reinterpret(),
                    saltLen = salt.size.toULong(),
                    prf = kCCPRFHmacAlgSHA256,
                    rounds = iterations.toUInt(),
                    derivedKey = outPin.addressOf(0),
                    derivedKeyLen = derived.size.toULong(),
                )
            }
        }
    }
    check(status == kCCSuccess) { "CCKeyDerivationPBKDF failed with status=$status" }
    return ByteArray(derived.size) { derived[it].toByte() }
}

actual fun generateEcP256KeyPair(): EcP256KeyPair {
    val delegate = IosSecurityBridge.generateEcP256Delegate
        ?: error("IosSecurityBridge.generateEcP256Delegate is not installed by iOS CryptoKit host")
    val pair = delegate()
    if (pair.publicX.size != EC_P256_COORDINATE_BYTES ||
        pair.publicY.size != EC_P256_COORDINATE_BYTES ||
        pair.privateKeyPkcs8Der.isEmpty()
    ) {
        error("IosSecurityBridge.generateEcP256Delegate returned invalid P-256 key material")
    }
    return pair
}

actual fun ecdsaSha256Sign(privateKeyPkcs8Der: ByteArray, data: ByteArray): ByteArray {
    val delegate = IosSecurityBridge.ecdsaSignDelegate
        ?: error("IosSecurityBridge.ecdsaSignDelegate is not installed by iOS CryptoKit host")
    val signature = delegate(privateKeyPkcs8Der, data)
    if (signature.isEmpty()) {
        error("IosSecurityBridge.ecdsaSignDelegate failed: empty or invalid signature")
    }
    return signature
}
