package com.wild0408.nanxinshiguang.tool

data class CryptoResult(
    val encryptedData: String,
    val iv: String
)

/**
 * 使用调用方口令派生的对称加密结果。
 * 与 [CryptoResult] 不同，这里的密钥不依赖设备密钥库，因此结果可以随文件迁移到其他设备。
 */
data class PasswordCryptoResult(
    val encryptedData: String,
    val iv: String,
    val salt: String,
    val iterations: Int
)

/** 口令派生默认迭代次数，导入时以文件内记录的值为准。 */
const val DEFAULT_PBKDF2_ITERATIONS: Int = 120_000

