package com.wild0408.nanxinshiguang.core.security

private const val AES_GCM_TAG_BYTES = 16
private const val EC_P256_COORDINATE_BYTES = 32

/**
 * 鸿蒙原生（ohosArm64）加密能力桥接点：
 * 由 ArkTS `@ohos.security.cryptoFramework` / `@ohos.security.huks` 注入实际实现。
 *
 * 与 iOS 侧保持一致的失败约定：ArkTS/N-API 在异常或参数非法时必须抛出可捕获异常，
 * 若因桥接错误返回空数组/错误长度结果，本层会再次校验并抛出异常，避免把空结果当作合法密文/明文。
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

actual fun secureRandomBytes(size: Int): ByteArray {
    if (size <= 0) return ByteArray(0)
    val delegate = OhosSecurityBridge.randomBytesDelegate
        ?: error("OhosSecurityBridge.randomBytesDelegate is not installed")
    val out = delegate(size)
    if (out.size != size) {
        error("OhosSecurityBridge.randomBytesDelegate returned invalid length=${out.size} (expected $size)")
    }
    return out
}

actual fun sha256(data: ByteArray): ByteArray {
    val delegate = OhosSecurityBridge.sha256Delegate
        ?: error("OhosSecurityBridge.sha256Delegate is not installed")
    val digest = delegate(data)
    if (digest.size != 32) {
        error("OhosSecurityBridge.sha256Delegate returned invalid length=${digest.size} (expected 32)")
    }
    return digest
}

actual fun md5HexUpper(data: ByteArray): String {
    val delegate = OhosSecurityBridge.md5HexUpperDelegate
        ?: error("OhosSecurityBridge.md5HexUpperDelegate is not installed")
    val hex = delegate(data)
    if (hex.length != 32) {
        error("OhosSecurityBridge.md5HexUpperDelegate returned invalid length=${hex.length} (expected 32)")
    }
    return hex
}

actual fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray {
    val delegate = OhosSecurityBridge.aesGcmEncryptDelegate
        ?: error("OhosSecurityBridge.aesGcmEncryptDelegate is not installed")
    val encrypted = delegate(key, iv, plaintext)
    if (encrypted.size < AES_GCM_TAG_BYTES) {
        error("OhosSecurityBridge.aesGcmEncryptDelegate failed: truncated ciphertext")
    }
    return encrypted
}

actual fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray): ByteArray {
    val delegate = OhosSecurityBridge.aesGcmDecryptDelegate
        ?: error("OhosSecurityBridge.aesGcmDecryptDelegate is not installed")
    val plaintext = delegate(key, iv, ciphertextWithTag)
    // 与 iOS 对齐 fail-closed：业务层拒绝空明文，空返回一律按认证/桥接失败处理。
    if (plaintext.isEmpty()) {
        error("OhosSecurityBridge.aesGcmDecryptDelegate failed: authentication failed or invalid parameters")
    }
    return plaintext
}

actual fun pbkdf2HmacSha256(
    password: String,
    salt: ByteArray,
    iterations: Int,
    keyBits: Int,
): ByteArray {
    val delegate = OhosSecurityBridge.pbkdf2Delegate
        ?: error("OhosSecurityBridge.pbkdf2Delegate is not installed")
    val derived = delegate(password, salt, iterations, keyBits)
    val expected = keyBits / 8
    if (derived.size != expected) {
        error("OhosSecurityBridge.pbkdf2Delegate returned invalid length=${derived.size} (expected $expected)")
    }
    return derived
}

actual fun generateEcP256KeyPair(): EcP256KeyPair {
    val delegate = OhosSecurityBridge.generateEcP256Delegate
        ?: error("OhosSecurityBridge.generateEcP256Delegate is not installed")
    val pair = delegate()
    if (pair.publicX.size != EC_P256_COORDINATE_BYTES ||
        pair.publicY.size != EC_P256_COORDINATE_BYTES ||
        pair.privateKeyPkcs8Der.isEmpty()
    ) {
        error("OhosSecurityBridge.generateEcP256Delegate returned invalid P-256 key material")
    }
    return pair
}

actual fun ecdsaSha256Sign(privateKeyPkcs8Der: ByteArray, data: ByteArray): ByteArray {
    val delegate = OhosSecurityBridge.ecdsaSignDelegate
        ?: error("OhosSecurityBridge.ecdsaSignDelegate is not installed")
    val signature = delegate(privateKeyPkcs8Der, data)
    if (signature.isEmpty()) {
        error("OhosSecurityBridge.ecdsaSignDelegate failed: empty or invalid signature")
    }
    return signature
}
