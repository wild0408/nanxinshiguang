package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.platform.DeviceProfileProvider
import com.wild0408.nanxinshiguang.core.platform.aes128CbcEncrypt
import com.wild0408.nanxinshiguang.core.security.ecdsaSha256Sign
import com.wild0408.nanxinshiguang.core.security.generateEcP256KeyPair
import com.wild0408.nanxinshiguang.core.security.md5HexUpper
import com.wild0408.nanxinshiguang.core.security.secureRandomBytes
import com.wild0408.nanxinshiguang.core.security.sha256
import io.ktor.http.URLBuilder
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random

const val PORTAL_IDS_ORIGIN = "https://authserver.nuist.edu.cn"
const val PORTAL_IDS_LOGIN_URL = "$PORTAL_IDS_ORIGIN/authserver/login"
const val PORTAL_IDS_BFP_INFO_URL = "$PORTAL_IDS_ORIGIN/authserver/bfp/info"
const val PORTAL_BFP_COOKIE_NAME = "MULTIFACTOR_BROWSER_FINGERPRINT"

private val CAS_RATE_LIMIT_KEYWORDS = listOf(
    "登录频繁",
    "操作频繁",
    "访问频繁",
    "次数过多",
    "账号已被锁定",
)

fun isCasRateLimitedResponse(status: Int, body: String): Boolean {
    if (status == 429) return true
    if (body.isBlank()) return false
    return CAS_RATE_LIMIT_KEYWORDS.any { keyword -> body.contains(keyword) }
}

/**
 * 门户多因素设备指纹工具（对齐官方 `common-header.js` 32 位大写 MD5 规则，跨平台共享）。
 */
object PortalDeviceFingerprint {
    const val COOKIE_NAME = PORTAL_BFP_COOKIE_NAME
    const val BFP_INFO_URL = PORTAL_IDS_BFP_INFO_URL

    private val cached: String by lazy {
        val device = DeviceProfileProvider.current()
        val seed = listOf(
            "shiguang-nuist-bfp",
            device.manufacturer,
            device.brand,
            device.model,
            device.device,
            device.board,
            device.hardware,
            device.fingerprint,
        ).joinToString("|")
        md5HexUpper(seed.encodeToByteArray())
    }

    fun compute(): String = cached
}

/**
 * 金智 IDS 5.x 密码 AES-128-CBC 加密器（与 `encrypt.js` 保持一致，纯 KMP）。
 */
object IdsPasswordEncryptor {
    private const val CHARS = "ABCDEFGHJKMNPQRSTWXYZabcdefhijkmnprstwxyz2345678"

    fun randomString(length: Int): String {
        val bytes = secureRandomBytes(length)
        return buildString(length) {
            for (i in 0 until length) {
                val idx = (bytes[i].toInt() and 0xFF) % CHARS.length
                append(CHARS[idx])
            }
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun encrypt(password: String, salt: String): String {
        val cleanSalt = salt.trim()
        if (cleanSalt.isEmpty()) return password
        val ivStr = randomString(16)
        val plain = (randomString(64) + password).encodeToByteArray()
        val encrypted = aes128CbcEncrypt(
            key = cleanSalt.encodeToByteArray(),
            iv = ivStr.encodeToByteArray(),
            plaintext = plain,
        )
        return Base64.Default.encode(encrypted)
    }
}

/**
 * 极简 CBOR 编码器（用于生成 WebAuthn COSE ES256 公钥与 attestationObject，纯 KMP）。
 */
object MinimalCborEncoder {
    private fun head(majorType: Int, length: Int): ByteArray = when {
        length < 24 -> byteArrayOf(((majorType shl 5) or length).toByte())
        length < 256 -> byteArrayOf(((majorType shl 5) or 24).toByte(), (length and 0xFF).toByte())
        else -> byteArrayOf(
            ((majorType shl 5) or 25).toByte(),
            ((length ushr 8) and 0xFF).toByte(),
            (length and 0xFF).toByte(),
        )
    }

    fun encodeInt(value: Int): ByteArray =
        if (value >= 0) head(0, value) else head(1, -1 - value)

    fun encodeBytes(bytes: ByteArray): ByteArray = head(2, bytes.size) + bytes

    fun encodeText(text: String): ByteArray {
        val b = text.encodeToByteArray()
        return head(3, b.size) + b
    }

    fun encodeMap(entries: List<Pair<ByteArray, ByteArray>>): ByteArray {
        val parts = mutableListOf<ByteArray>()
        parts.add(head(5, entries.size))
        entries.forEach { (k, v) ->
            parts.add(k)
            parts.add(v)
        }
        return concatBytes(parts)
    }
}

/** 原生 WebAuthn Passkey 注册生成的密钥与 Attestation 载荷。 */
data class WebAuthnAttestationMaterial(
    val credentialIdB64Url: String,
    val privateKeyPkcs8Pem: String,
    val attestationObjectB64Url: String,
    val clientDataJsonB64Url: String,
)

/**
 * WebAuthn ES256 (P-256) 密钥生成、COSE/CBOR Attestation 构造与断言签名工具（纯 KMP）。
 */
object PortalWebAuthnCrypto {
    fun createRegistrationAttestation(
        rpId: String,
        challengeRaw: String,
    ): WebAuthnAttestationMaterial {
        val challengeBytes = base64UrlDecode(challengeRaw)
        val challengeB64Url = base64UrlEncode(challengeBytes)

        val kp = generateEcP256KeyPair()
        val privPem = buildPem("PRIVATE KEY", kp.privateKeyPkcs8Der)

        val credId = secureRandomBytes(16)
        val credIdB64Url = base64UrlEncode(credId)

        val coseKey = MinimalCborEncoder.encodeMap(
            listOf(
                MinimalCborEncoder.encodeInt(1) to MinimalCborEncoder.encodeInt(2),
                MinimalCborEncoder.encodeInt(3) to MinimalCborEncoder.encodeInt(-7),
                MinimalCborEncoder.encodeInt(-1) to MinimalCborEncoder.encodeInt(1),
                MinimalCborEncoder.encodeInt(-2) to MinimalCborEncoder.encodeBytes(kp.publicX),
                MinimalCborEncoder.encodeInt(-3) to MinimalCborEncoder.encodeBytes(kp.publicY),
            ),
        )
        val rpIdHash = sha256(rpId.encodeToByteArray())
        val authData = concatBytes(
            listOf(
                rpIdHash,
                byteArrayOf(0x41), // UP + AT
                ByteArray(4), // signCount
                ByteArray(16), // AAGUID
                byteArrayOf(((credId.size ushr 8) and 0xFF).toByte(), (credId.size and 0xFF).toByte()),
                credId,
                coseKey,
            ),
        )

        val attestationObject = MinimalCborEncoder.encodeMap(
            listOf(
                MinimalCborEncoder.encodeText("fmt") to MinimalCborEncoder.encodeText("none"),
                MinimalCborEncoder.encodeText("attStmt") to MinimalCborEncoder.encodeMap(emptyList()),
                MinimalCborEncoder.encodeText("authData") to MinimalCborEncoder.encodeBytes(authData),
            ),
        )
        val clientDataJson =
            """{"type":"webauthn.create","challenge":"$challengeB64Url","origin":"https://$rpId","crossOrigin":false}"""
                .encodeToByteArray()

        return WebAuthnAttestationMaterial(
            credentialIdB64Url = credIdB64Url,
            privateKeyPkcs8Pem = privPem,
            attestationObjectB64Url = base64UrlEncode(attestationObject),
            clientDataJsonB64Url = base64UrlEncode(clientDataJson),
        )
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun signAssertion(privateKeyPkcs8Pem: String, data: ByteArray): ByteArray {
        val encoded = privateKeyPkcs8Pem.replace(Regex("-----BEGIN [^-]+-----|-----END [^-]+-----|\\s"), "")
        val decoded = Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(encoded)
        return ecdsaSha256Sign(decoded, data)
    }

    fun randomNonce(): String = Random.nextDouble().toString()

    @OptIn(ExperimentalEncodingApi::class)
    fun base64UrlEncode(bytes: ByteArray): String =
        Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)

    @OptIn(ExperimentalEncodingApi::class)
    fun base64UrlDecode(str: String): ByteArray =
        Base64.UrlSafe.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(str.trim())

    @OptIn(ExperimentalEncodingApi::class)
    fun buildPem(label: String, der: ByteArray): String {
        val b64 = Base64.Default.encode(der)
        val lines = b64.chunked(64).joinToString("\n")
        return "-----BEGIN $label-----\n$lines\n-----END $label-----"
    }
}

data class CasFormTokens(
    val pwdEncryptSalt: String?,
    val execution: String?,
    val lt: String?,
)

data class CasMultiFactorContext(
    val userId: String,
    val reAuthType: String,
    val challengeUrl: String,
    val service: String,
)

/**
 * CAS 登录页与多因素挑战页的纯 Kotlin HTML/URL 解析工具（跨平台共享）。
 */
object PortalCasHtmlParser {
    fun extractFormTokens(html: String): CasFormTokens = CasFormTokens(
        pwdEncryptSalt = Regex("""id="pwdEncryptSalt"[^>]*value="([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() },
        execution = Regex("""(?:id|name)=["']execution["'][^>]*value=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() },
        lt = Regex("""name="lt"[^>]*value="([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1),
    )

    fun extractLoginError(html: String): String {
        val patterns = listOf(
            Regex("""id="showErrorTip"[^>]*>(.*?)</span>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
            Regex("""id="msg"[^>]*>(.*?)</span>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
        )
        for (p in patterns) {
            val raw = p.find(html)?.groupValues?.getOrNull(1)
            val clean = raw?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
            if (clean.isNotBlank()) return clean
        }
        return ""
    }

    /** 是否落在 CAS 多因素校验流程。 */
    fun isMultiFactorUrl(url: String): Boolean =
        url.contains("/authserver/reAuthCheck/", ignoreCase = true) ||
            url.contains("isMultifactor=true", ignoreCase = true)

    fun extractReAuthType(html: String): String = extractJsString(html, "reAuthType").orEmpty()

    /** 从多因素挑战页解析 `reAuthUserId` / `reAuthType` / `service`。 */
    fun parseMultiFactorContext(challengeUrl: String, html: String): CasMultiFactorContext? {
        val urlParams = runCatching { URLBuilder(challengeUrl).parameters }.getOrNull()
        val userId = extractJsString(html, "reAuthUserId")
            ?: urlParams?.get("reAuthUserId")?.takeIf { it.isNotBlank() }
            ?: urlParams?.get("userId")?.takeIf { it.isNotBlank() }
            ?: return null
        val reAuthType = extractJsString(html, "reAuthType")
            ?: urlParams?.get("reAuthType")?.takeIf { it.isNotBlank() }
            ?: "3"
        var service = runCatching {
            URLBuilder(challengeUrl).parameters["service"].orEmpty()
        }.getOrDefault("")
        if (service.isBlank()) {
            service = extractJsString(html, "service")
                ?: listOf(
                    Regex("""["']service["']\s*[:=]\s*["']([^"']*)"""),
                    Regex("""service\\"\s*:\s*\\"([^\\"]*)"""),
                ).firstNotNullOfOrNull { pattern ->
                    pattern.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                }.orEmpty()
        }
        return CasMultiFactorContext(
            userId = userId,
            reAuthType = reAuthType,
            challengeUrl = challengeUrl,
            service = service,
        )
    }

    /**
     * 提取 CAS 页面里的字符串常量，兼容旧版 JSON 双引号、单引号、转义 JSON、
     * 无引号 JS 赋值、隐藏 input 以及 URL 查询参数等多种写法。
     */
    private fun extractJsString(html: String, key: String): String? {
        val escapedKey = Regex.escape(key)
        val patterns = listOf(
            Regex(""""$escapedKey"\s*[:=]\s*"([^"]+)""""),
            Regex("""'$escapedKey'\s*[:=]\s*'([^']+)'"""),
            Regex("""\\"$escapedKey\\"\s*:\s*\\"([^"\\]+)\\""""),
            Regex("""&quot;$escapedKey&quot;\s*:\s*&quot;([^&]+)&quot;"""),
            Regex("""\b$escapedKey\b\s*[:=]\s*["']([^"']+)["']"""),
            Regex("""\b$escapedKey\b\s*[:=]\s*([A-Za-z0-9_.:-]{3,})"""),
            Regex("""(?:id|name)\s*=\s*["']$escapedKey["'][^>]*\bvalue\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""[?&]$escapedKey=([^&#"'\s<]+)"""),
        )
        for (pattern in patterns) {
            val value = pattern.find(html)?.groupValues?.getOrNull(1)?.trim()
            if (!value.isNullOrBlank() && value != "null") return value
        }
        return null
    }

    /** `reAuthType` → 短信接口的 `authCodeTypeName`（取自 reAuth.js）。 */
    fun authCodeTypeNameOf(reAuthType: String): String = when (reAuthType) {
        "4" -> "reAuthWChatDynamicCodeType"
        "5" -> "reAuthCpdailyDynamicCodeType"
        "11" -> "reAuthEmailDynamicCodeType"
        "12" -> "reAuthDingTalkDynamicCodeType"
        "13" -> "reAuthWeLinkDynamicCodeType"
        "15" -> "reAuthWeChatServiceDynamicCodeType"
        else -> "reAuthDynamicCodeType"
    }
}

private fun concatBytes(chunks: List<ByteArray>): ByteArray {
    val total = chunks.sumOf { it.size }
    val out = ByteArray(total)
    var offset = 0
    for (chunk in chunks) {
        chunk.copyInto(out, offset)
        offset += chunk.size
    }
    return out
}
