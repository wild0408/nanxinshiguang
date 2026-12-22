package com.wild0408.nanxinshiguang.feature.campuscard.data

import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import okio.ByteString.Companion.encodeUtf8
import kotlin.random.Random

/**
 * 新中新慧新E校前端签名器（与 `/campus-card-pc/` & `/payment-pc/` 中 `L()` 函数严格一致）。
 *
 * 规则：
 * 1. 自动注入 `APP_ID`、`TIMESTAMP`（东八区 `yyyyMMddHHmmss`）、`SIGN_TYPE`（`SHA256`）、`NONCE`；
 * 2. 过滤掉 `SIGN`、`SECRET_KEY` 及空字符串，按 key 字典序升序拼接 `k=v&`；
 * 3. 尾部拼接 `SECRET_KEY=<secret>`，计算 SHA-256 大写十六进制作为 `SIGN`。
 */
object IcardRequestSigner {
    const val DEFAULT_APP_ID = "56321"
    const val DEFAULT_SECRET_KEY = "0osTIhce7uPvDKHz6aa67bhCukaKoYl4"
    const val SIGN_TYPE_SHA256 = "SHA256"

    private const val SHANGHAI_OFFSET_SECONDS = 8L * 3600L
    private const val SECONDS_PER_DAY = 86_400L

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

    internal fun sha256UpperHex(input: String): String =
        input.encodeUtf8().sha256().hex().uppercase()

    /**
     * 将 UTC 毫秒时间戳格式化为东八区（Asia/Shanghai, UTC+8）`yyyyMMddHHmmss`。
     * 纯整数公历换算，不依赖平台时区库，确保 Android / iOS / 鸿蒙输出完全一致。
     */
    internal fun formatTimestamp(epochMillis: Long = currentTimeMillis()): String {
        val shanghaiSec = floorDiv(epochMillis, 1000L) + SHANGHAI_OFFSET_SECONDS
        val days = floorDiv(shanghaiSec, SECONDS_PER_DAY)
        val secOfDay = (shanghaiSec - days * SECONDS_PER_DAY).toInt()
        val hour = secOfDay / 3600
        val minute = (secOfDay % 3600) / 60
        val second = secOfDay % 60

        val z = days + 719_468L
        val era = if (z >= 0L) z / 146_097L else (z - 146_096L) / 146_097L
        val doe = (z - era * 146_097L).toInt()
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val y = yoe + era * 400L
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val day = doy - (153 * mp + 2) / 5 + 1
        val month = if (mp < 10) mp + 3 else mp - 9
        val year = (if (month <= 2) y + 1L else y).toInt()

        return buildString(14) {
            append(year.toString().padStart(4, '0'))
            append(month.toString().padStart(2, '0'))
            append(day.toString().padStart(2, '0'))
            append(hour.toString().padStart(2, '0'))
            append(minute.toString().padStart(2, '0'))
            append(second.toString().padStart(2, '0'))
        }
    }

    private fun floorDiv(a: Long, b: Long): Long {
        val q = a / b
        return if (a % b != 0L && (a xor b) < 0L) q - 1L else q
    }

    private fun generateNonce(): String {
        val chars = "0123456789abcdefghijklmnopqrstuvwxyz"
        return buildString(11) {
            repeat(11) { append(chars[Random.nextInt(chars.length)]) }
        }
    }
}
