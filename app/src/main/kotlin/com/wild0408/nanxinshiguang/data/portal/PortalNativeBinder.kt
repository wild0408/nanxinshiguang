package com.wild0408.nanxinshiguang.data.portal

import android.os.Build
import android.util.Base64
import android.webkit.CookieManager
import com.wild0408.nanxinshiguang.data.model.PortalPasskeyBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val IDS_ORIGIN = "https://authserver.nuist.edu.cn"
private const val IDS_LOGIN_URL = "$IDS_ORIGIN/authserver/login"
private const val IDS_CHECK_CAPTCHA_URL = "$IDS_ORIGIN/authserver/checkNeedCaptcha.htl"
private const val IDS_GET_CAPTCHA_URL = "$IDS_ORIGIN/authserver/getCaptcha.htl"
private const val PERSON_CENTER_SECURITY_URL = "$IDS_ORIGIN/personalInfo/personCenter/index.html#/accountsecurity"
private const val PERSONAL_API_BASE = "$IDS_ORIGIN/personalInfo"
private const val NATIVE_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"

/**
 * 金智 IDS 5.x 密码 AES-128-CBC 加密器（与 `encrypt.js` 保持一致）。
 * 明文仅在内存中即时加密，绝不记录日志或落盘。
 */
internal object IdsPasswordEncryptor {
    private const val CHARS = "ABCDEFGHJKMNPQRSTWXYZabcdefhijkmnprstwxyz2345678"
    private val random = SecureRandom()

    fun randomString(length: Int): String = buildString(length) {
        repeat(length) {
            append(CHARS[random.nextInt(CHARS.length)])
        }
    }

    fun encrypt(password: String, salt: String): String {
        val cleanSalt = salt.trim()
        if (cleanSalt.isEmpty()) return password
        val ivStr = randomString(16)
        val plain = (randomString(64) + password).toByteArray(StandardCharsets.UTF_8)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(cleanSalt.toByteArray(StandardCharsets.UTF_8), "AES"),
            IvParameterSpec(ivStr.toByteArray(StandardCharsets.UTF_8)),
        )
        return Base64.encodeToString(cipher.doFinal(plain), Base64.NO_WRAP)
    }
}

/**
 * 极简 CBOR 编码器（用于生成 WebAuthn COSE ES256 公钥与 attestationObject）。
 */
internal object MinimalCborEncoder {
    private fun head(majorType: Int, length: Int): ByteArray =
        if (length < 24) byteArrayOf(((majorType shl 5) or length).toByte())
        else byteArrayOf(((majorType shl 5) or 24).toByte(), (length and 0xFF).toByte())

    fun encodeInt(value: Int): ByteArray =
        if (value >= 0) head(0, value) else head(1, -1 - value)

    fun encodeBytes(bytes: ByteArray): ByteArray = head(2, bytes.size) + bytes

    fun encodeText(text: String): ByteArray {
        val b = text.toByteArray(StandardCharsets.UTF_8)
        return head(3, b.size) + b
    }

    fun encodeMap(entries: List<Pair<ByteArray, ByteArray>>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(head(5, entries.size))
        entries.forEach { (k, v) ->
            out.write(k)
            out.write(v)
        }
        return out.toByteArray()
    }
}

data class NativeLoginInitState(
    val needCaptcha: Boolean,
    val captchaImageBytes: ByteArray?,
)

sealed interface NativeLoginOutcome {
    /** 全程原生完成登录与 Passkey 注册 */
    data class BoundNative(val bundle: PortalPasskeyBundle) : NativeLoginOutcome
    /** 已登录成功，但学校要求二次身份校验：已将 Cookie 同步至 WebView，直达安全页完成校验 */
    data class NeedsWebRecheck(val targetUrl: String, val message: String) : NativeLoginOutcome
    /** 登录被拒（密码/验证码错误等），保留原生表单并刷新验证码 */
    data class Failed(val message: String, val captchaImageBytes: ByteArray?) : NativeLoginOutcome
    /** 遇到滑块/短信等网页风控挑战，建议切换 WebView 完成 */
    data class FallbackToWebView(val targetUrl: String, val message: String) : NativeLoginOutcome
}

/**
 * 原生统一门户登录与 Passkey 注册会话（仅单次绑定生命周期存活，不持久化密码）。
 */
class PortalNativeBinder {
    private val json = Json { ignoreUnknownKeys = true }
    private val cookies = linkedMapOf<String, String>()
    private var pwdEncryptSalt: String = ""
    private var execution: String = ""
    private var lt: String = ""

    suspend fun prepare(usernameHint: String = ""): Result<NativeLoginInitState> = withContext(Dispatchers.IO) {
        runCatching {
            cookies.clear()
            val page = followGet(IDS_LOGIN_URL)
            if (page.status >= 400) error("统一门户登录页返回 HTTP ${page.status}")
            extractFormTokens(page.body)
            if (execution.isBlank()) error("未解析到登录表单参数，请改用网页登录")

            val needCaptcha = checkNeedCaptcha(usernameHint.ifBlank { "check" })
            val captchaBytes = if (needCaptcha) fetchCaptchaBytes() else null
            NativeLoginInitState(needCaptcha = needCaptcha, captchaImageBytes = captchaBytes)
        }
    }

    suspend fun refreshCaptcha(): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { fetchCaptchaBytes() }.getOrNull()
    }

    suspend fun loginAndRegisterPasskey(
        username: String,
        password: String,
        captcha: String,
    ): NativeLoginOutcome = withContext(Dispatchers.IO) {
        try {
            if (execution.isBlank()) {
                val init = prepare(username)
                if (init.isFailure) {
                    return@withContext NativeLoginOutcome.FallbackToWebView(
                        IDS_LOGIN_URL,
                        init.exceptionOrNull()?.message ?: "初始化登录页失败，已切换网页登录",
                    )
                }
            }

            val encryptedPwd = IdsPasswordEncryptor.encrypt(password, pwdEncryptSalt)
            val form = linkedMapOf(
                "username" to username.trim(),
                "password" to encryptedPwd,
                "captcha" to captcha.trim(),
                "_eventId" to "submit",
                "cllt" to "userNameLogin",
                "dllt" to "generalLogin",
                "lt" to lt,
                "execution" to execution,
                "rmShown" to "1",
            )

            val resp = followPostForm(IDS_LOGIN_URL, form, referer = IDS_LOGIN_URL)
            if (resp.url.contains("/authserver/login", ignoreCase = true)) {
                extractFormTokens(resp.body)
                val errMsg = extractLoginError(resp.body)
                if (resp.body.contains("sliderCaptcha", ignoreCase = true) && errMsg.contains("滑块")) {
                    syncCookiesToWebView()
                    return@withContext NativeLoginOutcome.FallbackToWebView(
                        IDS_LOGIN_URL,
                        "触发滑块校验，请通过网页完成登录",
                    )
                }
                val nextCaptcha = runCatching { fetchCaptchaBytes() }.getOrNull()
                return@withContext NativeLoginOutcome.Failed(
                    message = errMsg.ifBlank { "登录未通过，请检查学号、密码或验证码" },
                    captchaImageBytes = nextCaptcha,
                )
            }

            // 登录成功！先访问个人中心首页确保 /personalInfo 子路径会话就绪
            followGet("$IDS_ORIGIN/personalInfo/personCenter/index.html")

            // 检查是否需要二次验证
            val recheckResp = requestApiJson("$PERSONAL_API_BASE/common/isUserRecheckNecessary", "GET", null)
            val recheckCode = recheckResp?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (recheckCode != "0") {
                syncCookiesToWebView()
                return@withContext NativeLoginOutcome.NeedsWebRecheck(
                    targetUrl = PERSON_CENTER_SECURITY_URL,
                    message = "登录成功，学校要求在安全页完成一次二次身份校验后绑定本机密钥",
                )
            }

            // 无需二次验证：直接原生完成 Passkey 注册
            val bundle = registerPasskeyNatively()
            NativeLoginOutcome.BoundNative(bundle)
        } catch (e: IOException) {
            NativeLoginOutcome.Failed("网络连接异常，请检查网络后重试", runCatching { fetchCaptchaBytes() }.getOrNull())
        } catch (e: Exception) {
            syncCookiesToWebView()
            NativeLoginOutcome.FallbackToWebView(
                PERSON_CENTER_SECURITY_URL,
                e.message ?: "原生绑定未完成，已为你切换到网页继续",
            )
        }
    }

    private fun registerPasskeyNatively(): PortalPasskeyBundle {
        val startJson = requestApiJson("$PERSONAL_API_BASE/accountSecurity/startRegister", "POST", "{}")
            ?: error("startRegister 未返回有效 JSON")
        val reqObj = (startJson["datas"] as? JsonObject)?.get("request") as? JsonObject
            ?: error("startRegister 缺少注册请求参数")
        val requestId = reqObj["requestId"]?.jsonPrimitive?.contentOrNull
            ?: error("startRegister 缺少 requestId")
        val pkOptions = reqObj["publicKeyCredentialCreationOptions"] as? JsonObject
            ?: error("startRegister 缺少 publicKeyCredentialCreationOptions")

        val rpId = (pkOptions["rp"] as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() } ?: "authserver.nuist.edu.cn"
        val challengeRaw = pkOptions["challenge"]?.jsonPrimitive?.contentOrNull
            ?: error("缺少 challenge")
        val challengeBytes = base64UrlDecode(challengeRaw)
        val challengeB64Url = base64UrlEncode(challengeBytes)

        // 生成 P-256 密钥对
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        val kp = kpg.generateKeyPair()
        val pub = kp.public as ECPublicKey
        val x = toFixed32(pub.w.affineX.toByteArray())
        val y = toFixed32(pub.w.affineY.toByteArray())
        val privPem = buildPem("PRIVATE KEY", kp.private.encoded)

        val credId = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val credIdB64Url = base64UrlEncode(credId)

        val coseKey = MinimalCborEncoder.encodeMap(
            listOf(
                MinimalCborEncoder.encodeInt(1) to MinimalCborEncoder.encodeInt(2),
                MinimalCborEncoder.encodeInt(3) to MinimalCborEncoder.encodeInt(-7),
                MinimalCborEncoder.encodeInt(-1) to MinimalCborEncoder.encodeInt(1),
                MinimalCborEncoder.encodeInt(-2) to MinimalCborEncoder.encodeBytes(x),
                MinimalCborEncoder.encodeInt(-3) to MinimalCborEncoder.encodeBytes(y),
            ),
        )
        val rpIdHash = MessageDigest.getInstance("SHA-256").digest(rpId.toByteArray(StandardCharsets.UTF_8))
        val authData = ByteArrayOutputStream().apply {
            write(rpIdHash)
            write(byteArrayOf(0x41)) // UP + AT
            write(ByteArray(4)) // signCount
            write(ByteArray(16)) // AAGUID
            write(byteArrayOf(((credId.size ushr 8) and 0xFF).toByte(), (credId.size and 0xFF).toByte()))
            write(credId)
            write(coseKey)
        }.toByteArray()

        val attestationObject = MinimalCborEncoder.encodeMap(
            listOf(
                MinimalCborEncoder.encodeText("fmt") to MinimalCborEncoder.encodeText("none"),
                MinimalCborEncoder.encodeText("attStmt") to MinimalCborEncoder.encodeMap(emptyList()),
                MinimalCborEncoder.encodeText("authData") to MinimalCborEncoder.encodeBytes(authData),
            ),
        )
        val clientDataJson = """{"type":"webauthn.create","challenge":"$challengeB64Url","origin":"https://$rpId","crossOrigin":false}"""
            .toByteArray(StandardCharsets.UTF_8)

        val responseInner = buildJsonObject {
            put("requestId", requestId)
            putJsonObject("credential") {
                put("type", "public-key")
                put("id", credIdB64Url)
                putJsonObject("response") {
                    put("attestationObject", base64UrlEncode(attestationObject))
                    put("clientDataJSON", base64UrlEncode(clientDataJson))
                }
                putJsonObject("clientExtensionResults") {}
            }
            put("sessionToken", null as String?)
        }.toString()

        val deviceName = "${Build.MODEL.ifBlank { "Android" }} (南信拾光)"
        val finishBody = buildJsonObject {
            put("deviceName", deviceName)
            put("anonbiometricsd", null as String?)
            put("response", responseInner)
            put("n", "0.9239225681951135")
        }.toString()

        val finishJson = requestApiJson("$PERSONAL_API_BASE/accountSecurity/finishRegister", "POST", finishBody)
            ?: error("finishRegister 未返回有效 JSON")
        if (finishJson["code"]?.jsonPrimitive?.contentOrNull != "0") {
            val msg = finishJson["message"]?.jsonPrimitive?.contentOrNull ?: "服务器拒绝了通行密钥注册"
            error(msg)
        }
        val datas = finishJson["datas"] as? JsonObject ?: error("finishRegister 缺少 datas")
        val userId = datas["result"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val anonId = datas["anonbiometricsd"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (userId.isBlank() || anonId.isBlank()) {
            error("finishRegister 响应缺少用户标识")
        }

        return PortalPasskeyBundle(
            rpId = rpId,
            credentialId = credIdB64Url,
            privateKeyPkcs8Pem = privPem,
            userId = userId,
            anonBiometricsId = anonId,
            deviceName = deviceName,
            createdAt = System.currentTimeMillis(),
        )
    }

    private fun syncCookiesToWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cookies.forEach { (k, v) ->
                cm.setCookie(IDS_ORIGIN, "$k=$v; Path=/")
            }
            cm.flush()
        }
    }

    private fun checkNeedCaptcha(username: String): Boolean {
        val url = "$IDS_CHECK_CAPTCHA_URL?username=${URLEncoder.encode(username, "UTF-8")}&_=${System.currentTimeMillis()}"
        val resp = rawRequest("GET", url, accept = "application/json, */*")
        val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
        return obj?.get("isNeed")?.jsonPrimitive?.contentOrNull == "true"
    }

    private fun fetchCaptchaBytes(): ByteArray {
        val url = "$IDS_GET_CAPTCHA_URL?${System.currentTimeMillis()}"
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.requestMethod = "GET"
        conn.setRequestProperty("User-Agent", NATIVE_UA)
        conn.setRequestProperty("Referer", IDS_LOGIN_URL)
        attachCookies(conn)
        captureCookies(conn)
        return conn.inputStream.use { it.readBytes() }
    }

    private fun extractFormTokens(html: String) {
        Regex("""id="pwdEncryptSalt"[^>]*value="([^"]*)"""").find(html)?.groupValues?.getOrNull(1)?.let {
            if (it.isNotBlank()) pwdEncryptSalt = it
        }
        Regex("""id="execution"[^>]*value="([^"]*)"""").find(html)?.groupValues?.getOrNull(1)?.let {
            if (it.isNotBlank()) execution = it
        }
        Regex("""name="lt"[^>]*value="([^"]*)"""").find(html)?.groupValues?.getOrNull(1)?.let {
            lt = it
        }
    }

    private fun extractLoginError(html: String): String {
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

    private fun requestApiJson(url: String, method: String, jsonBody: String?): JsonObject? {
        val resp = rawRequest(
            method = method,
            url = url,
            body = jsonBody,
            contentType = "application/json; charset=UTF-8",
            referer = PERSON_CENTER_SECURITY_URL,
            accept = "application/json",
            xhr = true,
        )
        return runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
    }

    private fun followGet(url: String): SimpleResp {
        var resp = rawRequest("GET", url)
        repeat(8) {
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            resp = rawRequest("GET", URI(resp.url).resolve(loc).toString(), referer = resp.url)
        }
        return resp
    }

    private fun followPostForm(url: String, form: Map<String, String>, referer: String): SimpleResp {
        val encoded = form.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        var resp = rawRequest(
            method = "POST",
            url = url,
            body = encoded,
            contentType = "application/x-www-form-urlencoded; charset=UTF-8",
            referer = referer,
        )
        repeat(8) {
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            resp = rawRequest("GET", URI(resp.url).resolve(loc).toString(), referer = resp.url)
        }
        return resp
    }

    private fun rawRequest(
        method: String,
        url: String,
        body: String? = null,
        contentType: String = "",
        referer: String? = null,
        accept: String = "text/html,application/xhtml+xml,*/*",
        xhr: Boolean = false,
    ): SimpleResp {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 20_000
        conn.readTimeout = 20_000
        conn.requestMethod = method
        conn.setRequestProperty("User-Agent", NATIVE_UA)
        conn.setRequestProperty("Accept", accept)
        if (xhr) conn.setRequestProperty("X-Requested-With", "XMLHttpRequest")
        if (!referer.isNullOrBlank()) conn.setRequestProperty("Referer", referer)
        attachCookies(conn)
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", contentType)
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
        }
        val status = conn.responseCode
        captureCookies(conn)
        val stream = if (status >= 400) conn.errorStream else conn.inputStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val loc = conn.getHeaderField("Location")
        return SimpleResp(status, text, loc, conn.url.toString())
    }

    private fun attachCookies(conn: HttpURLConnection) {
        if (cookies.isNotEmpty()) {
            conn.setRequestProperty("Cookie", cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
        }
    }

    private fun captureCookies(conn: HttpURLConnection) {
        conn.headerFields.entries
            .firstOrNull { it.key?.equals("Set-Cookie", ignoreCase = true) == true }
            ?.value
            .orEmpty()
            .forEach { raw ->
                raw.substringBefore(';')
                    .split('=', limit = 2)
                    .takeIf { it.size == 2 }
                    ?.let { cookies[it[0].trim()] = it[1].trim() }
            }
    }

    private fun toFixed32(raw: ByteArray): ByteArray = when {
        raw.size == 32 -> raw
        raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size)
        else -> ByteArray(32 - raw.size) + raw
    }

    private fun base64UrlEncode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun base64UrlDecode(str: String): ByteArray =
        Base64.decode(str, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun buildPem(label: String, der: ByteArray): String {
        val b64 = Base64.encodeToString(der, Base64.NO_WRAP)
        val lines = b64.chunked(64).joinToString("\n")
        return "-----BEGIN $label-----\n$lines\n-----END $label-----"
    }

    private data class SimpleResp(
        val status: Int,
        val body: String,
        val location: String?,
        val url: String,
    )
}
