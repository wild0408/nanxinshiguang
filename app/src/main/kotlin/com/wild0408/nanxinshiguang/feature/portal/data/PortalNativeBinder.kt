package com.wild0408.nanxinshiguang.feature.portal.data

import android.net.Uri
import android.os.Build
import android.util.Base64
import com.wild0408.nanxinshiguang.core.common.AppLog
import android.webkit.CookieManager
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
private const val IDS_BFP_INFO_URL = "$IDS_ORIGIN/authserver/bfp/info"
private const val IDS_CHECK_CAPTCHA_URL = "$IDS_ORIGIN/authserver/checkNeedCaptcha.htl"
private const val IDS_GET_CAPTCHA_URL = "$IDS_ORIGIN/authserver/getCaptcha.htl"
private const val PERSON_CENTER_SECURITY_URL = "$IDS_ORIGIN/personalInfo/personCenter/index.html#/accountsecurity"
private const val PERSONAL_API_BASE = "$IDS_ORIGIN/personalInfo"
private const val PERSONAL_CAPTCHA_URL = "$PERSONAL_API_BASE/captcha/checkCode"
private const val BFP_COOKIE_NAME = "MULTIFACTOR_BROWSER_FINGERPRINT"
private const val WIS_PER_ENC_COOKIE = "WIS_PER_ENC"
private const val REFERER_TOKEN_COOKIE = "REFERERCE_TOKEN"
private const val NATIVE_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"
private const val LOG_TAG = "PortalNativeBinder"

/**
 * 门户多因素设备指纹工具（对齐官方 `common-header.js` 32 位大写 MD5 规则）。
 * 由 [PortalNativeBinder] 与 [AndroidPortalSession] 共用，确保绑定与日常刷会话共享同一信任设备标识。
 */
internal object PortalDeviceFingerprint {
    const val COOKIE_NAME = BFP_COOKIE_NAME
    const val BFP_INFO_URL = IDS_BFP_INFO_URL

    private val cached: String by lazy {
        val seed = listOf(
            "shiguang-nuist-bfp",
            Build.MANUFACTURER,
            Build.BRAND,
            Build.MODEL,
            Build.DEVICE,
            Build.BOARD,
            Build.HARDWARE,
            Build.FINGERPRINT,
        ).joinToString("|")
        val digest = MessageDigest.getInstance("MD5").digest(seed.toByteArray(StandardCharsets.UTF_8))
        digest.joinToString("") { "%02X".format(it) }
    }

    fun compute(): String = cached
}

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

/** 多因素短信发送成功后的展示信息。 */
data class NativeMultiFactorCodeSent(
    val maskedMobile: String,
    val cooldownSeconds: Int,
    val message: String,
)

/** 多因素短信提交结果：通过后带回后续绑定流程的真实结局。 */
sealed interface NativeMultiFactorSubmitResult {
    /** 校验通过，并已继续执行 [NativeLoginOutcome] 描述的后续步骤 */
    data class Completed(val outcome: NativeLoginOutcome) : NativeMultiFactorSubmitResult

    /** 验证码错误/风控拒绝 */
    data class Rejected(val message: String) : NativeMultiFactorSubmitResult

    /** 网络异常，可原地重试 */
    data class NetworkError(val message: String) : NativeMultiFactorSubmitResult
}

/** 原生二次安全验证提交结果：通过后立即完成 Passkey 注册。 */
sealed interface NativeRecheckSubmitResult {
    /** 二次验证通过并已原生注册 Passkey */
    data class Bound(val bundle: PortalPasskeyBundle) : NativeRecheckSubmitResult

    /** 图形动态码或密码校验未通过，附带刷新后的最新验证码图片 */
    data class Rejected(val message: String, val freshCaptchaBytes: ByteArray?) : NativeRecheckSubmitResult

    /** 网络异常，可原地重试 */
    data class NetworkError(val message: String) : NativeRecheckSubmitResult
}

sealed interface NativeLoginOutcome {
    /** 全程原生完成登录与 Passkey 注册 */
    data class BoundNative(val bundle: PortalPasskeyBundle) : NativeLoginOutcome
    /** 已登录成功，需要原生二次图形验证（零 WebView，直接持图展示并原生提交） */
    data class NeedsNativeRecheck(val captchaImageBytes: ByteArray, val message: String) : NativeLoginOutcome
    /** 已登录成功，但非密码类二次校验或原生拉图失败：同步 Cookie 至 WebView 兜底 */
    data class NeedsWebRecheck(val targetUrl: String, val message: String) : NativeLoginOutcome
    /** 登录被拒（密码/验证码错误等），保留原生表单并刷新验证码 */
    data class Failed(val message: String, val captchaImageBytes: ByteArray?) : NativeLoginOutcome
    /** 遇到滑块/短信等网页风控挑战，建议切换 WebView 完成 */
    data class FallbackToWebView(val targetUrl: String, val message: String) : NativeLoginOutcome

    /**
     * 密码校验通过，但学校要求多因素校验（新设备/异常地点登录）。
     *
     * 命中 `/authserver/reAuthCheck/` 时返回；调用方应走原生短信校验后再重试绑定。
     * 与 [NeedsWebRecheck] 的区别：后者是安全页内的图形码校验，本项是 CAS 短信校验。
     */
    data class NeedsMultiFactor(val message: String) : NativeLoginOutcome

    /**
     * 短信多因素已通过且信任 Cookie 已落盘，但重登时服务端仍需图形登录验证码：
     * 回到原生登录页继续（保留已填账密与最新验证码），不落入网页兜底。
     */
    data class RetryNativeLogin(
        val message: String,
        val needCaptcha: Boolean,
        val captchaImageBytes: ByteArray?,
    ) : NativeLoginOutcome
}

/**
 * 原生统一门户登录与 Passkey 注册会话（仅单次绑定生命周期存活，不持久化密码）。
 */
class PortalNativeBinder {
    private data class StoredCookie(
        val name: String,
        val value: String,
        val path: String,
    )

    private val json = Json { ignoreUnknownKeys = true }
    /** 按 (name, path) 维度存储 Cookie，避免 /authserver 与 /personalInfo 的同名 JSESSIONID 互相覆盖。 */
    private val cookies = linkedMapOf<Pair<String, String>, StoredCookie>()
    private val volatileCookieNames = setOf("JSESSIONID", "CASTGC", "MOD_AUTH_CAS", "route")

    /** 多因素校验上下文：命中 reAuthCheck 后填充。 */
    private var mfaUserId: String? = null
    private var mfaReAuthType: String = "3"
    private var mfaChallengeUrl: String = ""
    private var mfaService: String = ""
    private var pwdEncryptSalt: String = ""
    private var execution: String = ""
    private var lt: String = ""

    suspend fun prepare(usernameHint: String = ""): Result<NativeLoginInitState> = withContext(Dispatchers.IO) {
        runCatching {
            cookies.clear()
            execution = ""
            lt = ""
            pwdEncryptSalt = ""
            mfaUserId = null
            mfaReAuthType = "3"
            mfaChallengeUrl = ""
            mfaService = ""

            val page = followGet(IDS_LOGIN_URL)
            if (page.status >= 400) error("统一门户登录页返回 HTTP ${page.status}")
            extractFormTokens(page.body)
            if (execution.isBlank()) error("未解析到登录表单参数，请改用网页登录")
            // 仅补充 WebView 中的持久化信任设备 Cookie，不覆盖当前登录会话刚建立的 JSESSIONID / route
            importPersistentCookiesFromWebView()
            // 对齐官方 common-header.js：确保持有服务端签发的 MULTIFACTOR_BROWSER_FINGERPRINT 指纹 Cookie，
            // 否则短信 reAuthSubmit 成功后回跳 /authserver/login 会因缺少设备指纹被再次拦回 reAuthLoginView.do。
            ensureBrowserFingerprint()

            val needCaptcha = checkNeedCaptcha(usernameHint.ifBlank { "check" })
            val captchaBytes = if (needCaptcha) fetchCaptchaBytes() else null
            NativeLoginInitState(needCaptcha = needCaptcha, captchaImageBytes = captchaBytes)
        }
    }

    suspend fun refreshCaptcha(): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { fetchCaptchaBytes() }.getOrNull()
    }

    /** 原生刷新第三步二次验证图形动态码。 */
    suspend fun refreshRecheckCaptcha(): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { fetchRecheckCaptchaBytes() }.getOrNull()
    }

    /**
     * 原生提交个人中心二次安全验证（`/personalInfo/common/recheckUserInfo`），
     * 校验通过后立即原地完成 Passkey 注册（全程零 WebView）。
     */
    suspend fun submitNativeRecheck(
        password: String,
        captcha: String,
    ): NativeRecheckSubmitResult = withContext(Dispatchers.IO) {
        try {
            val pwdKey = findCookieValue(WIS_PER_ENC_COOKIE)
            if (pwdKey.isBlank()) {
                return@withContext NativeRecheckSubmitResult.Rejected(
                    message = "缺少加密参数，请返回重新登录或切到网页完成",
                    freshCaptchaBytes = null,
                )
            }
            val encryptedPwd = IdsPasswordEncryptor.encrypt(password, pwdKey)
            val reqBody = buildJsonObject {
                put("reauthType", "password")
                put("password", encryptedPwd)
                put("captcha", captcha.trim())
                put("n", randomNonce())
            }.toString()

            val resp = requestApiJson("$PERSONAL_API_BASE/common/recheckUserInfo", "POST", reqBody)
                ?: return@withContext NativeRecheckSubmitResult.Rejected(
                    message = "验证响应异常，请重试",
                    freshCaptchaBytes = runCatching { fetchRecheckCaptchaBytes() }.getOrNull(),
                )
            val code = resp["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val message = resp["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
            AppLog.i(LOG_TAG, "native recheckUserInfo code=$code")
            if (code != "0") {
                val freshBytes = runCatching { fetchRecheckCaptchaBytes() }.getOrNull()
                return@withContext NativeRecheckSubmitResult.Rejected(
                    message = message.ifBlank { "图形动态码错误，请重试" },
                    freshCaptchaBytes = freshBytes,
                )
            }
            val bundle = registerPasskeyNatively()
            NativeRecheckSubmitResult.Bound(bundle)
        } catch (e: IOException) {
            NativeRecheckSubmitResult.NetworkError("网络连接异常，请检查网络后重试")
        } catch (e: Exception) {
            AppLog.w(LOG_TAG, "submitNativeRecheck failed: ${e.message}")
            NativeRecheckSubmitResult.Rejected(
                message = e.message ?: "二次验证失败，请重试",
                freshCaptchaBytes = runCatching { fetchRecheckCaptchaBytes() }.getOrNull(),
            )
        }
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
            AppLog.i(LOG_TAG, "login response url=${resp.url} status=${resp.status} location=${resp.location?.substringBefore('?')}")
            if (isMultiFactorUrl(resp.url)) {
                // 新设备/异常地点登录：必须先完成 CAS 短信校验，不能继续走注册
                val challengeUrl = resp.url
                val page = runCatching { followGet(challengeUrl) }.getOrNull()
                AppLog.i(LOG_TAG, "mfa challenge url=${challengeUrl.substringBefore('?')} pageStatus=${page?.status} pageLength=${page?.body?.length}")
                syncCookiesToWebView()
                page?.let { captureMultiFactorContext(challengeUrl, it.body) }
                if (mfaUserId == null) {
                    // 解析不到挑战参数时退回网页兜底，避免卡死
                    return@withContext NativeLoginOutcome.FallbackToWebView(
                        challengeUrl,
                        "需要在新设备上完成一次校验，请通过网页完成",
                    )
                }
                return@withContext NativeLoginOutcome.NeedsMultiFactor(
                    "新设备登录，需要短信验证",
                )
            }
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

            val alreadyAtCenter = resp.status == 200 &&
                resp.url.contains("/personalInfo/personCenter/", ignoreCase = true)
            finishAfterAuthentication(alreadyAtPersonCenter = alreadyAtCenter)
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

    /**
     * 密码（或多因素校验）已通过后的公共收尾：
     * 建立个人中心会话 → 校验是否真实落入个人中心 → 判断是否还需安全页二次校验 → 直接原生注册 Passkey。
     */
    private fun finishAfterAuthentication(
        allowDropAuthSessionRetry: Boolean = false,
        alreadyAtPersonCenter: Boolean = false,
    ): NativeLoginOutcome {
        if (!alreadyAtPersonCenter) {
            // 先访问个人中心首页确保 /personalInfo 子路径会话就绪
            var centerPage = followGet("$IDS_ORIGIN/personalInfo/personCenter/index.html", traceTag = "center_1")
            AppLog.d(
                LOG_TAG,
                "finishAfterAuthentication landed=${centerPage.url.substringBefore('?')} status=${centerPage.status}",
            )
            // 如果携带了旧 /authserver JSESSIONID 仍被拦在多因素页，但已持有 CASTGC，则丢弃旧 JSESSIONID 用 CASTGC 重新进个人中心
            val blockedByCas = isMultiFactorUrl(centerPage.url) ||
                centerPage.url.contains("/authserver/login", ignoreCase = true)
            if (blockedByCas &&
                allowDropAuthSessionRetry &&
                cookies.keys.any { it.first.equals("CASTGC", ignoreCase = true) }
            ) {
                cookies.keys
                    .filter { (name, path) ->
                        name.equals("JSESSIONID", ignoreCase = true) &&
                            (path == "/authserver" || path.startsWith("/authserver/"))
                    }
                    .toList()
                    .forEach { cookies.remove(it) }
                AppLog.i(LOG_TAG, "retrying personCenter with CASTGC after dropping /authserver JSESSIONID")
                centerPage = followGet("$IDS_ORIGIN/personalInfo/personCenter/index.html", traceTag = "center_2_castgc")
                AppLog.d(
                    LOG_TAG,
                    "finishAfterAuthentication retry landed=${centerPage.url.substringBefore('?')} status=${centerPage.status}",
                )
            }

            // 如果仍未能进入个人中心（仍被 CAS 拦在多因素或登录页），不能误判为安全页二次图形码校验
            if (isMultiFactorUrl(centerPage.url) || centerPage.url.contains("/authserver/login", ignoreCase = true)) {
                syncCookiesToWebView()
                return NativeLoginOutcome.FallbackToWebView(
                    targetUrl = centerPage.url,
                    message = "需要通过网页继续完成验证",
                )
            }
        }

        val recheckResp = requestApiJson("$PERSONAL_API_BASE/common/isUserRecheckNecessary", "GET", null)
        val recheckCode = recheckResp?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
        AppLog.d(LOG_TAG, "finishAfterAuthentication recheckCode=$recheckCode")
        if (recheckCode != "0") {
            val approachBody = buildJsonObject {
                put("n", randomNonce())
            }.toString()
            val approachResp = requestApiJson("$PERSONAL_API_BASE/common/recheckApproach", "POST", approachBody)
            val approachCode = approachResp?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
            val approachName = (approachResp?.get("datas") as? JsonObject)
                ?.get("approachName")?.jsonPrimitive?.contentOrNull.orEmpty()
            val hasEncKey = findCookieValue(WIS_PER_ENC_COOKIE).isNotBlank()
            AppLog.d(
                LOG_TAG,
                "recheckApproach code=$approachCode approachName=$approachName hasEncKey=$hasEncKey",
            )
            if (approachCode == "0" &&
                (approachName.equals("password", ignoreCase = true) || approachName.isBlank()) &&
                hasEncKey
            ) {
                val captchaBytes = runCatching { fetchRecheckCaptchaBytes() }.getOrNull()
                if (captchaBytes != null && captchaBytes.isNotEmpty()) {
                    AppLog.d(LOG_TAG, "native recheck captcha ready bytes=${captchaBytes.size}")
                    return NativeLoginOutcome.NeedsNativeRecheck(
                        captchaImageBytes = captchaBytes,
                        message = "需要完成二次图形验证",
                    )
                }
            }
            syncCookiesToWebView()
            return NativeLoginOutcome.NeedsWebRecheck(
                targetUrl = PERSON_CENTER_SECURITY_URL,
                message = "需要完成二次图形验证",
            )
        }
        return NativeLoginOutcome.BoundNative(registerPasskeyNatively())
    }

    private fun registerPasskeyNatively(): PortalPasskeyBundle {
        val startBody = buildJsonObject { put("n", randomNonce()) }.toString()
        val startJson = requestApiJson("$PERSONAL_API_BASE/accountSecurity/startRegister", "POST", startBody)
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

    private fun importPersistentCookiesFromWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            var imported = 0
            val sources = listOf(
                IDS_ORIGIN to "/",
                IDS_LOGIN_URL to "/authserver",
            )
            sources.forEach { (url, defaultPath) ->
                val raw = cm.getCookie(url).orEmpty()
                raw.split(';')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { pair ->
                        val parts = pair.split('=', limit = 2)
                        if (parts.size == 2) {
                            val name = parts[0].trim()
                            val value = parts[1].trim()
                            if (name.isNotBlank() &&
                                volatileCookieNames.none { it.equals(name, ignoreCase = true) } &&
                                cookies.keys.none { it.first.equals(name, ignoreCase = true) }
                            ) {
                                cookies[name to defaultPath] = StoredCookie(name = name, value = value, path = defaultPath)
                                imported++
                            }
                        }
                    }
            }
            AppLog.d(LOG_TAG, "imported persistent web cookies count=$imported")
        }.onFailure { error ->
            AppLog.w(LOG_TAG, "import web cookies failed: ${error.message}")
        }
    }

    /** 在用户手动切换到网页兜底前，按需将当前原生会话 Cookie 同步到 WebView。 */
    fun syncSessionToWebView() {
        syncCookiesToWebView()
    }

    private fun syncPersistentCookiesToWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cookies.values
                .filter { cookie -> volatileCookieNames.none { it.equals(cookie.name, ignoreCase = true) } }
                .forEach { cookie ->
                    val targetUrl = if (cookie.path.startsWith("/")) "$IDS_ORIGIN${cookie.path}" else "$IDS_ORIGIN/"
                    cm.setCookie(targetUrl, "${cookie.name}=${cookie.value}; Path=${cookie.path}; Max-Age=2592000")
                }
            cm.flush()
        }
    }

    private fun syncCookiesToWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            // 按真实路径同步，避免把 /personalInfo 与 /authserver 的 JSESSIONID 混写到 Path=/；
            // 非临时会话 Cookie（如 MULTIFACTOR_BROWSER_FINGERPRINT / happyVoyage）附加 Max-Age 防止重启失效。
            cookies.values.forEach { cookie ->
                val targetUrl = if (cookie.path.startsWith("/")) "$IDS_ORIGIN${cookie.path}" else "$IDS_ORIGIN/"
                val isVolatile = volatileCookieNames.any { it.equals(cookie.name, ignoreCase = true) }
                val cookieHeader = if (isVolatile) {
                    "${cookie.name}=${cookie.value}; Path=${cookie.path}"
                } else {
                    "${cookie.name}=${cookie.value}; Path=${cookie.path}; Max-Age=2592000"
                }
                cm.setCookie(targetUrl, cookieHeader)
            }
            cm.flush()
        }
    }

    /**
     * 对齐门户 `common-header.js` 的 `generateFingerPrint()` + `setBFP()`：
     * 若当前会话未携带 `MULTIFACTOR_BROWSER_FINGERPRINT`，使用稳定的 32 位大写 MD5 设备指纹调用
     * `/authserver/bfp/info?bfp=...`，由服务端下发 HttpOnly 指纹 Cookie 并持久化同步。
     */
    private fun ensureBrowserFingerprint() {
        val hasBfp = cookies.keys.any { it.first.equals(BFP_COOKIE_NAME, ignoreCase = true) }
        if (hasBfp) return
        runCatching {
            val bfp = PortalDeviceFingerprint.compute()
            val url = "$IDS_BFP_INFO_URL?bfp=$bfp&_=${System.currentTimeMillis()}"
            val resp = rawRequest(
                method = "GET",
                url = url,
                referer = IDS_LOGIN_URL,
                accept = "application/json, */*",
                xhr = true,
            )
            val acquired = cookies.keys.any { it.first.equals(BFP_COOKIE_NAME, ignoreCase = true) }
            if (!acquired) {
                cookies[BFP_COOKIE_NAME to "/"] = StoredCookie(
                    name = BFP_COOKIE_NAME,
                    value = bfp,
                    path = "/",
                )
            }
            syncPersistentCookiesToWebView()
            AppLog.d(LOG_TAG, "browser fingerprint ready status=${resp.status} serverSet=$acquired")
        }.onFailure { error ->
            AppLog.w(LOG_TAG, "ensureBrowserFingerprint failed: ${error.message}")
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
        attachCookies(conn, url)
        captureCookies(conn, url)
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

    private fun fetchRecheckCaptchaBytes(): ByteArray {
        val url = "$PERSONAL_CAPTCHA_URL?data=${System.currentTimeMillis()}"
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.requestMethod = "GET"
        conn.setRequestProperty("User-Agent", NATIVE_UA)
        conn.setRequestProperty("Referer", PERSON_CENTER_SECURITY_URL)
        conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
        attachCookies(conn, url)
        captureCookies(conn, url)
        return conn.inputStream.use { it.readBytes() }
    }

    private fun findCookieValue(name: String): String =
        cookies.values
            .filter { it.name.equals(name, ignoreCase = true) }
            .maxByOrNull { it.path.length }
            ?.value
            .orEmpty()

    private fun randomNonce(): String = SecureRandom().nextDouble().toString()

    private fun requestApiJson(url: String, method: String, jsonBody: String?): JsonObject? {
        val finalUrl = if (method.equals("GET", ignoreCase = true) && !url.contains("t=")) {
            val sep = if (url.contains('?')) '&' else '?'
            "$url${sep}t=${System.currentTimeMillis() / 1000L}"
        } else {
            url
        }
        val refererToken = findCookieValue(REFERER_TOKEN_COOKIE)
        val extraHeaders = if (refererToken.isNotBlank()) {
            mapOf("refererToken" to refererToken)
        } else {
            emptyMap()
        }
        val resp = rawRequest(
            method = method,
            url = finalUrl,
            body = jsonBody,
            contentType = "application/json; charset=UTF-8",
            referer = PERSON_CENTER_SECURITY_URL,
            accept = "application/json",
            xhr = true,
            extraHeaders = extraHeaders,
        )
        return runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
    }

    /** 是否落在 CAS 多因素校验流程。 */
    private fun isMultiFactorUrl(url: String): Boolean =
        url.contains("/authserver/reAuthCheck/", ignoreCase = true)

    /**
     * 从多因素挑战页解析 `reAuthUserId` / `reAuthType`，缓存供后续发码与提交使用。
     */
    private fun captureMultiFactorContext(challengeUrl: String, html: String) {
        val userId = Regex(""""reAuthUserId"\s*:\s*"([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() } ?: return
        val reAuthType = Regex(""""reAuthType"\s*:\s*"([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() } ?: "3"
        mfaUserId = userId
        mfaReAuthType = reAuthType
        mfaChallengeUrl = challengeUrl
        mfaService = runCatching {
            Uri.parse(challengeUrl).getQueryParameter("service").orEmpty()
        }.getOrDefault("")
        if (mfaService.isBlank()) {
            mfaService = listOf(
                Regex("""[\"']service[\"']\s*[:=]\s*[\"']([^\"']*)"""),
                Regex("""service\\\"\s*:\s*\\\"([^\\\"]*)"""),
            ).firstNotNullOfOrNull { pattern ->
                pattern.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            }.orEmpty()
        }
        AppLog.i(LOG_TAG, "mfa context type=$mfaReAuthType userPresent=${mfaUserId != null} servicePresent=${mfaService.isNotBlank()} challenge=${challengeUrl.substringBefore('?')}")
    }

    /** 发送多因素短信，返回给 UI 的展示信息。 */
    suspend fun sendMultiFactorCode(): NativeMultiFactorCodeSent = withContext(Dispatchers.IO) {
        val userId = mfaUserId ?: throw IllegalStateException("缺少多因素用户标识，请重新登录")
        val typeName = authCodeTypeNameOf(mfaReAuthType)
        val resp = rawRequest(
            method = "POST",
            url = "$IDS_ORIGIN/authserver/dynamicCode/getDynamicCodeByReauth.do",
            body = "userName=${URLEncoder.encode(userId, "UTF-8")}" +
                "&authCodeTypeName=${URLEncoder.encode(typeName, "UTF-8")}",
            contentType = "application/x-www-form-urlencoded; charset=UTF-8",
            referer = IDS_LOGIN_URL,
            accept = "application/json",
            xhr = true,
        )
        val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
            ?: throw IllegalStateException("验证码发送返回异常")
        if (obj["res"]?.jsonPrimitive?.contentOrNull != "success") {
            throw IllegalStateException(
                obj["returnMessage"]?.jsonPrimitive?.contentOrNull ?: "验证码发送失败",
            )
        }
        NativeMultiFactorCodeSent(
            maskedMobile = obj["mobile"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            cooldownSeconds = obj["codeTime"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 120,
            message = obj["returnMessage"]?.jsonPrimitive?.contentOrNull ?: "验证码已发送",
        )
    }

    /**
     * 提交多因素短信验证码；通过后自动完成 CAS 会话收尾、个人中心进入与 Passkey 绑定。
     * 若 CAS 在短信后仍停留在 reAuthCheck（如信任设备提醒或旧会话状态残留），依次自动处理：
     * 1) `reAuthType=19` 提醒页原生确认；
     * 2) 保留已签发的 `CASTGC` 并丢弃旧 `/authserver` `JSESSIONID` 直连个人中心；
     * 3) 保留持久化信任 Cookie（如 `happyVoyage`）静默重登，必要时回到原生登录页而非跳空白网页。
     */
    suspend fun submitMultiFactorCode(
        code: String,
        trustDevice: Boolean,
        retryUsername: String = "",
        retryPassword: String = "",
    ): NativeMultiFactorSubmitResult = withContext(Dispatchers.IO) {
        val userId = mfaUserId
            ?: return@withContext NativeMultiFactorSubmitResult.Rejected("当前不在多因素校验流程中，请重新登录")
        try {
            val resp = rawRequest(
                method = "POST",
                url = "$IDS_ORIGIN/authserver/reAuthCheck/reAuthSubmit.do",
                body = buildString {
                    append("isMultifactor=true")
                    append("&service=").append(URLEncoder.encode(mfaService, "UTF-8"))
                    append("&reAuthType=").append(URLEncoder.encode(mfaReAuthType, "UTF-8"))
                    append("&userName=").append(URLEncoder.encode(userId, "UTF-8"))
                    append("&dynamicCode=").append(URLEncoder.encode(code.trim(), "UTF-8"))
                    append("&password=&uuid=&answer1=&answer2=&otpCode=")
                    append("&skipTmpReAuth=").append(if (trustDevice) "true" else "false")
                },
                contentType = "application/x-www-form-urlencoded; charset=UTF-8",
                referer = mfaChallengeUrl.ifBlank { IDS_LOGIN_URL },
                accept = "application/json",
                xhr = true,
            )
            val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
                ?: return@withContext NativeMultiFactorSubmitResult.Rejected("校验返回异常，请重试")
            val resultCode = obj["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
            AppLog.i(LOG_TAG, "sms submit status=${resp.status} code=$resultCode servicePresent=${mfaService.isNotBlank()}")
            if (resultCode != "reAuth_success") {
                return@withContext NativeMultiFactorSubmitResult.Rejected(
                    obj["msg"]?.jsonPrimitive?.contentOrNull ?: "验证码错误，请重新输入",
                )
            }

            // 校验通过后按官方 reAuth.js (handleDoLoginInterface) 协议立即回跳 /authserver/login
            val savedService = mfaService
            mfaUserId = null
            mfaReAuthType = "3"
            mfaChallengeUrl = ""
            mfaService = ""

            val finalizeLoginUrl = if (savedService.isNotBlank()) {
                "$IDS_LOGIN_URL?service=${URLEncoder.encode(savedService, "UTF-8")}"
            } else {
                IDS_LOGIN_URL
            }
            var finalized = followGet(finalizeLoginUrl, traceTag = "mfa_finalize")
            val cookieSummary = cookies.values.joinToString(",") { "${it.name}@${it.path}" }
            val nextReAuthType = extractReAuthType(finalized.body)
            AppLog.i(
                LOG_TAG,
                "mfa finalize landed=${finalized.url.substringBefore('?')} status=${finalized.status} nextReAuthType=$nextReAuthType cookies=[$cookieSummary]",
            )

            // 若回跳后落在 reAuthType=19 信任设备提醒页（reAuth.js doNotice），直接原生确认后再回跳 /login
            if (isMultiFactorUrl(finalized.url) && nextReAuthType == "19") {
                val noticeOk = submitTrustedDeviceNotice(
                    trustDevice = trustDevice,
                    service = savedService,
                    referer = finalized.url,
                )
                if (noticeOk) {
                    finalized = followGet(finalizeLoginUrl, traceTag = "mfa_notice_finalize")
                    AppLog.i(
                        LOG_TAG,
                        "mfa notice finalize landed=${finalized.url.substringBefore('?')} status=${finalized.status}",
                    )
                }
            }

            // 仅将持久化信任 Cookie（如 MULTIFACTOR_BROWSER_FINGERPRINT / happyVoyage）落盘
            syncPersistentCookiesToWebView()

            val alreadyAtCenter = finalized.status == 200 &&
                finalized.url.contains("/personalInfo/personCenter/", ignoreCase = true)
            var outcome = runCatching {
                finishAfterAuthentication(
                    allowDropAuthSessionRetry = true,
                    alreadyAtPersonCenter = alreadyAtCenter,
                )
            }.getOrElse { e ->
                syncCookiesToWebView()
                NativeLoginOutcome.FallbackToWebView(
                    PERSON_CENTER_SECURITY_URL,
                    e.message ?: "验证已通过，但绑定未完成，请切换到网页继续",
                )
            }

            // 若仍未能进入个人中心，使用刚签发的持久化信任 Cookie 走一次原生静默重登（不落空白网页）
            if (outcome is NativeLoginOutcome.FallbackToWebView &&
                retryUsername.isNotBlank() &&
                retryPassword.isNotBlank()
            ) {
                outcome = reloginWithTrustedCookies(
                    username = retryUsername,
                    password = retryPassword,
                    fallback = outcome,
                )
            }

            NativeMultiFactorSubmitResult.Completed(outcome)
        } catch (e: IOException) {
            NativeMultiFactorSubmitResult.NetworkError("网络连接异常，请检查网络后重试")
        } catch (e: Exception) {
            NativeMultiFactorSubmitResult.Rejected(e.message ?: "校验失败，请重试")
        }
    }

    private fun extractReAuthType(html: String): String =
        Regex(""""reAuthType"\s*:\s*"([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1).orEmpty()

    /** 已信任设备确认提醒（对应 reAuth.js doNotice）。 */
    private fun submitTrustedDeviceNotice(
        trustDevice: Boolean,
        service: String,
        referer: String,
    ): Boolean {
        val resp = rawRequest(
            method = "POST",
            url = "$IDS_ORIGIN/authserver/reAuthCheck/reAuthSubmit.do",
            body = "isMultifactor=true" +
                "&service=${URLEncoder.encode(service, "UTF-8")}" +
                "&reAuthType=19" +
                "&password=&dynamicCode=&uuid=&answer1=&answer2=&otpCode=" +
                "&skipTmpReAuth=${if (trustDevice) "true" else "false"}",
            contentType = "application/x-www-form-urlencoded; charset=UTF-8",
            referer = referer.ifBlank { IDS_LOGIN_URL },
            accept = "application/json",
            xhr = true,
        )
        val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
        val code = obj?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
        AppLog.i(LOG_TAG, "trusted device notice submit status=${resp.status} code=$code")
        return resp.status in 200..299 && code != "reAuth_failed" && code != "reAuth_unauthorized"
    }

    /**
     * 短信通过后若 CAS 仍在当前会话里拦住个人中心，则保留持久化信任 Cookie（如 `happyVoyage`），
     * 清除临时会话 Cookie 并重新走一遍原生登录，直接衔接第三阶段。
     */
    private fun reloginWithTrustedCookies(
        username: String,
        password: String,
        fallback: NativeLoginOutcome,
    ): NativeLoginOutcome {
        return runCatching {
            val persistent = cookies.values
                .filter { c -> volatileCookieNames.none { it.equals(c.name, ignoreCase = true) } }
                .toList()
            cookies.clear()
            execution = ""
            lt = ""
            pwdEncryptSalt = ""

            val page = followGet(IDS_LOGIN_URL, traceTag = "relogin_prepare")
            if (page.status >= 400) return fallback
            extractFormTokens(page.body)
            if (execution.isBlank()) return fallback
            persistent.forEach { c ->
                if (cookies.keys.none { it.first.equals(c.name, ignoreCase = true) }) {
                    cookies[c.name to c.path] = c
                }
            }
            importPersistentCookiesFromWebView()
            ensureBrowserFingerprint()

            val needCap = checkNeedCaptcha(username.trim().ifBlank { "check" })
            val persistentNames = cookies.values
                .filter { c -> volatileCookieNames.none { it.equals(c.name, ignoreCase = true) } }
                .joinToString(",") { "${it.name}@${it.path}" }
            AppLog.i(LOG_TAG, "mfa silent relogin prepared needCaptcha=$needCap persistent=[$persistentNames]")

            if (needCap) {
                val capBytes = runCatching { fetchCaptchaBytes() }.getOrNull()
                return NativeLoginOutcome.RetryNativeLogin(
                    message = "短信验证已通过，请输入验证码继续登录",
                    needCaptcha = true,
                    captchaImageBytes = capBytes,
                )
            }

            val encryptedPwd = IdsPasswordEncryptor.encrypt(password, pwdEncryptSalt)
            val form = linkedMapOf(
                "username" to username.trim(),
                "password" to encryptedPwd,
                "captcha" to "",
                "_eventId" to "submit",
                "cllt" to "userNameLogin",
                "dllt" to "generalLogin",
                "lt" to lt,
                "execution" to execution,
                "rmShown" to "1",
            )
            val resp = followPostForm(IDS_LOGIN_URL, form, referer = IDS_LOGIN_URL)
            AppLog.i(LOG_TAG, "mfa silent relogin response url=${resp.url.substringBefore('?')} status=${resp.status}")
            if (isMultiFactorUrl(resp.url) || resp.url.contains("/authserver/login", ignoreCase = true)) {
                extractFormTokens(resp.body)
                val capBytes = runCatching { fetchCaptchaBytes() }.getOrNull()
                return NativeLoginOutcome.RetryNativeLogin(
                    message = "短信验证已通过，请点击登录继续",
                    needCaptcha = capBytes != null && capBytes.isNotEmpty(),
                    captchaImageBytes = capBytes,
                )
            }
            finishAfterAuthentication(allowDropAuthSessionRetry = false)
        }.getOrElse { e ->
            AppLog.w(LOG_TAG, "mfa silent relogin failed: ${e.message}")
            fallback
        }
    }

    /** `reAuthType` → 短信接口的 `authCodeTypeName`（取自 reAuth.js）。 */
    private fun authCodeTypeNameOf(reAuthType: String): String = when (reAuthType) {
        "4" -> "reAuthWChatDynamicCodeType"
        "5" -> "reAuthCpdailyDynamicCodeType"
        "11" -> "reAuthEmailDynamicCodeType"
        "12" -> "reAuthDingTalkDynamicCodeType"
        "13" -> "reAuthWeLinkDynamicCodeType"
        "15" -> "reAuthWeChatServiceDynamicCodeType"
        else -> "reAuthDynamicCodeType"
    }

    private fun followGet(url: String, traceTag: String? = null): SimpleResp {
        var resp = rawRequest("GET", url)
        repeat(8) { hop ->
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            val nextUrl = URI(resp.url).resolve(loc).toString()
            if (traceTag != null) {
                AppLog.d(
                    LOG_TAG,
                    "$traceTag hop#$hop ${resp.status} ${resp.url.substringBefore('?')} -> ${nextUrl.substringBefore('?')}",
                )
            }
            resp = rawRequest("GET", nextUrl, referer = resp.url)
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
            val nextUrl = URI(resp.url).resolve(loc).toString()
            // 多因素校验页必须停下：继续跟随会落到 200 的挑战页，被误判为登录成功。
            if (nextUrl.contains("/authserver/reAuthCheck/", ignoreCase = true)) {
                return resp.copy(url = nextUrl)
            }
            resp = rawRequest("GET", nextUrl, referer = resp.url)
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
        extraHeaders: Map<String, String> = emptyMap(),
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
        extraHeaders.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        attachCookies(conn, url)
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", contentType)
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
        }
        val status = conn.responseCode
        captureCookies(conn, url)
        val stream = if (status >= 400) conn.errorStream else conn.inputStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val loc = conn.getHeaderField("Location")
        return SimpleResp(status, text, loc, conn.url.toString())
    }

    private fun attachCookies(conn: HttpURLConnection, requestUrl: String) {
        val reqPath = runCatching { URI(requestUrl).rawPath }.getOrNull().orEmpty().ifBlank { "/" }
        val matched = cookies.values
            .filter { cookie -> pathMatches(reqPath, cookie.path) }
            .sortedByDescending { it.path.length }
            // 同名 Cookie 按更精确路径优先去重，避免把 /personalInfo 与 /authserver 的 JSESSIONID 同时发给同一接口
            .distinctBy { it.name }
        if (matched.isNotEmpty()) {
            conn.setRequestProperty("Cookie", matched.joinToString("; ") { "${it.name}=${it.value}" })
        }
    }

    private fun captureCookies(conn: HttpURLConnection, requestUrl: String) {
        val defaultPath = defaultCookiePath(requestUrl)
        conn.headerFields.entries
            .filter { it.key?.equals("Set-Cookie", ignoreCase = true) == true }
            .flatMap { it.value.orEmpty() }
            .forEach { raw ->
                val segments = raw.split(';')
                val pair = segments.firstOrNull()?.split('=', limit = 2) ?: return@forEach
                if (pair.size != 2) return@forEach
                val name = pair[0].trim()
                val value = pair[1].trim()
                if (name.isBlank()) return@forEach

                val pathAttr = segments.drop(1)
                    .map { it.trim() }
                    .firstOrNull { it.startsWith("path=", ignoreCase = true) }
                    ?.substringAfter('=')
                    ?.trim()
                    ?.takeIf { it.startsWith("/") }
                    ?: defaultPath
                val normalizedPath = if (pathAttr.length > 1) pathAttr.trimEnd('/') else "/"

                val isExpired = segments.drop(1).any { attr ->
                    val trimmed = attr.trim()
                    trimmed.equals("Max-Age=0", ignoreCase = true) ||
                        (trimmed.startsWith("Max-Age=", ignoreCase = true) &&
                            (trimmed.substringAfter('=').trim().toLongOrNull() ?: 1L) <= 0L)
                }
                if (isExpired || value.isEmpty()) {
                    cookies.remove(name to normalizedPath)
                } else {
                    cookies[name to normalizedPath] = StoredCookie(name = name, value = value, path = normalizedPath)
                }
            }
    }

    private fun defaultCookiePath(requestUrl: String): String {
        val rawPath = runCatching { URI(requestUrl).rawPath }.getOrNull().orEmpty()
        if (!rawPath.startsWith("/")) return "/"
        val idx = rawPath.lastIndexOf('/')
        return if (idx <= 0) "/" else rawPath.substring(0, idx)
    }

    private fun pathMatches(requestPath: String, cookiePath: String): Boolean {
        if (cookiePath == "/") return true
        if (requestPath == cookiePath) return true
        return requestPath.startsWith("$cookiePath/")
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
