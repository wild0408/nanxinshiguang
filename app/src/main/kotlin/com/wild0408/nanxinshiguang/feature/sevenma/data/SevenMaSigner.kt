package com.wild0408.nanxinshiguang.feature.sevenma.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 7MA 协议签名、车号解析与坐标系转换工具（纯 Kotlin，无 Android 依赖，便于单元测试）。
 */
object SevenMaSigner {

    const val BASE_URL = "https://newmapi.7mate.cn"
    const val APP_VERSION = "1.3.253"
    const val AUTH_SECRET_KEY = "f9A3k7Pz2R8sT5wQe1bN4mU6yV9xZ0dG"

    private const val NONCE_ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz"
    private const val NONCE_RANDOM_LENGTH = 8
    private const val HEX_CHARS = "0123456789abcdef"

    private val PLAIN_CAR_NUMBER_REGEX = Regex("""^\d{6,12}$""")
    private val QR_RANDNUM_REGEX = Regex("""(?:[?&])randnum=(\d{6,12})(?:[&#]|$)""", RegexOption.IGNORE_CASE)
    private val secureRandom = SecureRandom()

    /**
     * 生成短信/验证码接口使用的随机 Nonce：`sms_` + 8 位小写字母数字 + 毫秒时间戳。
     */
    fun generateSmsNonce(
        randomBytes: ByteArray = defaultRandomBytes(),
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val sb = StringBuilder(4 + NONCE_RANDOM_LENGTH + 16)
        sb.append("sms_")
        for (i in 0 until NONCE_RANDOM_LENGTH) {
            val byteVal = if (randomBytes.isNotEmpty()) {
                randomBytes[i % randomBytes.size].toInt() and 0xFF
            } else {
                0
            }
            sb.append(NONCE_ALPHABET[byteVal % NONCE_ALPHABET.length])
        }
        sb.append(nowMs)
        return sb.toString()
    }

    /**
     * 计算 auth 接口请求签名：
     * `SHA256(secretKey + timestampSec + nonce + method.uppercase() + "/auth" + path + query + body)` 小写十六进制。
     */
    fun signAuthRequest(
        path: String,
        body: String,
        method: String = "POST",
        query: String = "",
        timestampSec: Long,
        nonce: String,
    ): String {
        val normalizedPath = if (path.startsWith("/")) path else "/$path"
        val payload = buildString {
            append(AUTH_SECRET_KEY)
            append(timestampSec)
            append(nonce)
            append(method.uppercase())
            append("/auth")
            append(normalizedPath)
            append(query)
            append(body)
        }
        return sha256Hex(payload)
    }

    /**
     * 计算 `/api/v1/order/car_notification` 接口三个 MD5 签名参数：
     * - `first`: `md5("$orderSn:action_type:$actionType")`
     * - `second`: `md5("$orderSn:lock_status:$lockStatus")`
     * - `third`: `md5("$orderSn:back_type:$backType")`
     */
    fun signCarNotificationParams(
        orderSn: String,
        actionType: Int,
        lockStatus: Int,
        backType: Int,
    ): Triple<String, String, String> = Triple(
        first = md5Hex("$orderSn:action_type:$actionType"),
        second = md5Hex("$orderSn:lock_status:$lockStatus"),
        third = md5Hex("$orderSn:back_type:$backType"),
    )

    /**
     * 从二维码链接或纯数字输入中提取 6–12 位车辆编号。
     * 支持 `http(s)://www.7mate.cn/app.php?randnum=23113248`、带额外查询参数的 URL 或纯数字编号。
     */
    fun extractCarNumber(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (PLAIN_CAR_NUMBER_REGEX.matches(trimmed)) {
            return trimmed
        }
        return QR_RANDNUM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
    }

    /**
     * WGS-84（Android GPS 标准坐标）转 GCJ-02（火星坐标系），用于调用 7MA 开关锁及展示距离。
     * 中国大陆范围外保持原坐标不变。
     */
    fun wgs84ToGcj02(lng: Double, lat: Double): Pair<Double, Double> {
        if (outOfChina(lng, lat)) {
            return lng to lat
        }
        val (dLng, dLat) = gcjDelta(lng, lat)
        return (lng + dLng) to (lat + dLat)
    }

    /**
     * GCJ-02（火星坐标系）转 WGS-84，用于调用 `/api/fence/nearbyCars` 等电子围栏接口。
     * 公式与 7MA 小程序 `gcj02ToWgs84` 一致；中国大陆范围外保持原坐标不变。
     */
    fun gcj02ToWgs84(lng: Double, lat: Double): Pair<Double, Double> {
        if (outOfChina(lng, lat)) {
            return lng to lat
        }
        val (dLng, dLat) = gcjDelta(lng, lat)
        return (lng - dLng) to (lat - dLat)
    }

    private fun gcjDelta(lng: Double, lat: Double): Pair<Double, Double> {
        val a = 6378245.0
        val ee = 0.00669342162296594323
        var dLat = transformLat(lng - 105.0, lat - 35.0)
        var dLng = transformLng(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1.0 - ee * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((a * (1.0 - ee)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (a / sqrtMagic * cos(radLat) * PI)
        return dLng to dLat
    }

    fun maskPhone(phone: String): String {
        val digits = phone.trim()
        return if (digits.length >= 7) {
            digits.take(3) + "****" + digits.takeLast(4)
        } else {
            digits
        }
    }

    fun generateTraceId(): String = UUID.randomUUID().toString().replace("-", "")

    internal fun sha256Hex(input: String): String = digestHex("SHA-256", input)

    internal fun md5Hex(input: String): String = digestHex("MD5", input)

    private fun digestHex(algorithm: String, input: String): String {
        val bytes = MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8))
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    private fun defaultRandomBytes(): ByteArray =
        ByteArray(NONCE_RANDOM_LENGTH).also { secureRandom.nextBytes(it) }

    private fun outOfChina(lng: Double, lat: Double): Boolean =
        lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
