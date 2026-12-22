package com.wild0408.nanxinshiguang.feature.pocketuni.data

import com.wild0408.nanxinshiguang.core.platform.aes128CbcDecrypt
import com.wild0408.nanxinshiguang.core.platform.aes128CbcEncrypt
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random

/**
 * PocketUni 报名接口（/apis/activity/join）所需的 X-Sign 头部生成器（跨平台 KMP）。
 * 算法：AES-128-CBC / PKCS7Padding，16 字节随机 IV 拼在密文前再做 Base64 编码。
 */
object PocketUniSigner {
    private val PSK = byteArrayOf(
        121, 121, 0, 19,
        5, 49, 2, 43,
        13, 17, 11, 9,
        4, 29, 60, 11,
    )
    private const val ALNUM = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

    @OptIn(ExperimentalEncodingApi::class)
    fun generateXSign(
        timestampSeconds: Long = currentTimeMillis() / 1000L,
        echo: String = randomEcho(16),
    ): String {
        val payload = """{"echo":"$echo","timestamp":"$timestampSeconds","client":"web"}"""
        val iv = Random.nextBytes(16)
        val encrypted = aes128CbcEncrypt(PSK, iv, payload.encodeToByteArray())
        return Base64.encode(iv + encrypted)
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun decryptXSign(xSign: String): String {
        val combined = Base64.decode(xSign)
        require(combined.size > 16) { "Invalid X-Sign payload length" }
        val iv = combined.copyOfRange(0, 16)
        val ciphertext = combined.copyOfRange(16, combined.size)
        return aes128CbcDecrypt(PSK, iv, ciphertext).decodeToString()
    }

    private fun randomEcho(length: Int): String = buildString(length) {
        repeat(length) {
            append(ALNUM[Random.nextInt(ALNUM.length)])
        }
    }
}
