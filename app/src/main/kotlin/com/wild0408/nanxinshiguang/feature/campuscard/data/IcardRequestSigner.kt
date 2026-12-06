package com.wild0408.nanxinshiguang.feature.campuscard.data

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

/**
 * 新中新慧新E校前端签名器（与 `/campus-card-pc/` & `/payment-pc/` 中 `L()` 函数严格一致）。
 *
 * 规则：
 * 1. 自动注入 `APP_ID`、`TIMESTAMP`（`yyyyMMddHHmmss`）、`SIGN_TYPE`（`SHA256`）、`NONCE`；
 * 2. 过滤掉 `SIGN`、`SECRET_KEY` 及空字符串，按 key 字典序升序拼接 `k=v&`；
 * 3. 尾部拼接 `SECRET_KEY=<secret>`，计算 SHA-256 大写十六进制作为 `SIGN`。
 */
object IcardRequestSigner {
    const val DEFAULT_APP_ID = "56321"
    const val DEFAULT_SECRET_KEY = "0osTIhce7uPvDKHz6aa67bhCukaKoYl4"
    const val SIGN_TYPE_SHA256 = "SHA256"

    fun signParams(
        rawParams: Map<String, String>,
        appId: String = DEFAULT_APP_ID,
        secretKey: String = DEFAULT_SECRET_KEY,
        timestamp: String = formatTimestamp(),
        nonce: String = generateNonce(),
    ): Map<String, String> {
        val merged = LinkedHashMap<String, String>(rawParams.size + 5)
        merged.putAll(rawParams)
        merged["APP_ID"] = appId
        merged["TIMESTAMP"] = timestamp
        merged["SIGN_TYPE"] = SIGN_TYPE_SHA256
        merged["NONCE"] = nonce

        val canonical = buildString {
            merged.keys
                .asSequence()
                .filter { it != "SIGN" && it != "SECRET_KEY" }
                .sorted()
                .forEach { key ->
                    val value = merged[key]
                    if (!value.isNullOrEmpty()) {
                        append(key).append('=').append(value).append('&')
                    }
                }
            append("SECRET_KEY=").append(secretKey)
        }

        merged["SIGN"] = sha256UpperHex(canonical)
        return merged
    }

    internal fun sha256UpperHex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    private val SHANGHAI_TZ: TimeZone = TimeZone.getTimeZone("Asia/Shanghai")

    internal fun formatTimestamp(date: Date = Date()): String =
        SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
            timeZone = SHANGHAI_TZ
        }.format(date)

    private fun generateNonce(): String {
        val chars = "0123456789abcdefghijklmnopqrstuvwxyz"
        return buildString(11) {
            repeat(11) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    private val HEX_CHARS = "0123456789ABCDEF".toCharArray()
}
