package com.wild0408.nanxinshiguang.feature.pocketuni.data

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * PocketUni 报名接口（/apis/activity/join）所需的 X-Sign 头部生成器。
 * 算法：AES-128-CBC / PKCS5Padding，16 字节随机 IV 拼在密文前再做 Base64 编码。
 */
object PocketUniSigner {
    private val PSK = byteArrayOf(
        121, 121, 0, 19,
        5, 49, 2, 43,
        13, 17, 11, 9,
        4, 29, 60, 11,
    )
    private const val ALNUM = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    private val random = SecureRandom()

    @OptIn(ExperimentalEncodingApi::class)
    fun generateXSign(
        timestampSeconds: Long = System.currentTimeMillis() / 1000L,
        echo: String = randomEcho(16),
    ): String {
        val payload = """{"echo":"$echo","timestamp":"$timestampSeconds","client":"web"}"""
        val iv = ByteArray(16).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(PSK, "AES"), IvParameterSpec(iv))
        val encrypted = cipher.doFinal(payload.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
        return Base64.encode(combined)
    }

    @OptIn(ExperimentalEncodingApi::class)
    internal fun decryptXSign(xSign: String): String {
        val combined = Base64.decode(xSign)
        require(combined.size > 16) { "Invalid X-Sign payload length" }
        val iv = combined.copyOfRange(0, 16)
        val ciphertext = combined.copyOfRange(16, combined.size)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(PSK, "AES"), IvParameterSpec(iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun randomEcho(length: Int): String = buildString(length) {
        repeat(length) {
            append(ALNUM[random.nextInt(ALNUM.length)])
        }
    }
}
