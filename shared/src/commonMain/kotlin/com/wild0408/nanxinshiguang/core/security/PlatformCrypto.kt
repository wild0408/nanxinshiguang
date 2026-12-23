package com.wild0408.nanxinshiguang.core.security

/**
 * 跨平台 EC P-256（secp256r1）密钥对材料，用于 WebAuthn / Passkey 注册与签名。
 */
data class EcP256KeyPair(
    val publicX: ByteArray,
    val publicY: ByteArray,
    val privateKeyPkcs8Der: ByteArray,
)

/** 生成加密安全随机字节。 */
expect fun secureRandomBytes(size: Int): ByteArray

/** 计算 SHA-256 摘要（32 字节）。 */
expect fun sha256(data: ByteArray): ByteArray

/** 计算 MD5 摘要并输出 32 位大写十六进制字符串。 */
expect fun md5HexUpper(data: ByteArray): String

/**
 * AES-GCM（128-bit Tag）加密。
 * @return ciphertext + 16 字节认证标签拼接结果。
 */
expect fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray

/**
 * AES-GCM（128-bit Tag）解密；认证失败或参数无效时抛出异常。
 */
expect fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray): ByteArray

/** PBKDF2-HMAC-SHA256 口令密钥派生。 */
expect fun pbkdf2HmacSha256(
    password: String,
    salt: ByteArray,
    iterations: Int,
    keyBits: Int = 256,
): ByteArray

/** 生成 P-256（secp256r1）密钥对，返回定长 32 字节 X/Y 坐标及 PKCS#8 DER 私钥。 */
expect fun generateEcP256KeyPair(): EcP256KeyPair

/** 使用 PKCS#8 DER 格式的 P-256 私钥执行 SHA256withECDSA 签名（DER 编码签名）。 */
expect fun ecdsaSha256Sign(privateKeyPkcs8Der: ByteArray, data: ByteArray): ByteArray
