package com.wild0408.nanxinshiguang.core.security

/**
 * 鸿蒙原生（ohosArm64）加密能力桥接点：
 * 由 ArkTS `@ohos.security.cryptoFramework` / `@ohos.security.huks` 注入实际实现。
 */
object OhosSecurityBridge {
    var randomBytesDelegate: ((Int) -> ByteArray)? = null
    var sha256Delegate: ((ByteArray) -> ByteArray)? = null
    var md5HexUpperDelegate: ((ByteArray) -> String)? = null
    var aesGcmEncryptDelegate: ((key: ByteArray, iv: ByteArray, plaintext: ByteArray) -> ByteArray)? = null
    var aesGcmDecryptDelegate: ((key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray) -> ByteArray)? = null
    var pbkdf2Delegate: ((password: String, salt: ByteArray, iterations: Int, keyBits: Int) -> ByteArray)? = null
    var generateEcP256Delegate: (() -> EcP256KeyPair)? = null
    var ecdsaSignDelegate: ((privateKeyPkcs8Der: ByteArray, data: ByteArray) -> ByteArray)? = null
}

actual fun secureRandomBytes(size: Int): ByteArray =
    OhosSecurityBridge.randomBytesDelegate?.invoke(size)
        ?: error("OhosSecurityBridge.randomBytesDelegate is not installed")

actual fun sha256(data: ByteArray): ByteArray =
    OhosSecurityBridge.sha256Delegate?.invoke(data)
        ?: error("OhosSecurityBridge.sha256Delegate is not installed")

actual fun md5HexUpper(data: ByteArray): String =
    OhosSecurityBridge.md5HexUpperDelegate?.invoke(data)
        ?: error("OhosSecurityBridge.md5HexUpperDelegate is not installed")

actual fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray =
    OhosSecurityBridge.aesGcmEncryptDelegate?.invoke(key, iv, plaintext)
        ?: error("OhosSecurityBridge.aesGcmEncryptDelegate is not installed")

actual fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray): ByteArray =
    OhosSecurityBridge.aesGcmDecryptDelegate?.invoke(key, iv, ciphertextWithTag)
        ?: error("OhosSecurityBridge.aesGcmDecryptDelegate is not installed")

actual fun pbkdf2HmacSha256(
    password: String,
    salt: ByteArray,
    iterations: Int,
    keyBits: Int,
): ByteArray =
    OhosSecurityBridge.pbkdf2Delegate?.invoke(password, salt, iterations, keyBits)
        ?: error("OhosSecurityBridge.pbkdf2Delegate is not installed")

actual fun generateEcP256KeyPair(): EcP256KeyPair =
    OhosSecurityBridge.generateEcP256Delegate?.invoke()
        ?: error("OhosSecurityBridge.generateEcP256Delegate is not installed")

actual fun ecdsaSha256Sign(privateKeyPkcs8Der: ByteArray, data: ByteArray): ByteArray =
    OhosSecurityBridge.ecdsaSignDelegate?.invoke(privateKeyPkcs8Der, data)
        ?: error("OhosSecurityBridge.ecdsaSignDelegate is not installed")
