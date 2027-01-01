package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.platform.DeviceProfileProvider
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import io.ktor.client.HttpClient
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okio.Path

private const val KTOR_BINDER_TAG = "KtorPortalBinder"
private const val KTOR_IDS_CHECK_CAPTCHA_URL = "$PORTAL_IDS_ORIGIN/authserver/checkNeedCaptcha.htl"
private const val KTOR_IDS_GET_CAPTCHA_URL = "$PORTAL_IDS_ORIGIN/authserver/getCaptcha.htl"
private const val KTOR_IDS_DYNAMIC_CODE_URL = "$PORTAL_IDS_ORIGIN/authserver/dynamicCode/getDynamicCode.htl"
private const val KTOR_IDS_QR_TOKEN_URL = "$PORTAL_IDS_ORIGIN/authserver/qrCode/getToken"
private const val KTOR_IDS_QR_CODE_URL = "$PORTAL_IDS_ORIGIN/authserver/qrCode/getCode"
private const val KTOR_IDS_QR_STATUS_URL = "$PORTAL_IDS_ORIGIN/authserver/qrCode/getStatus.htl"
private const val KTOR_PERSON_CENTER_SECURITY_URL = "$PORTAL_IDS_ORIGIN/personalInfo/personCenter/index.html#/accountsecurity"
private const val KTOR_PERSONAL_API_BASE = "$PORTAL_IDS_ORIGIN/personalInfo"
private const val KTOR_PERSONAL_CAPTCHA_URL = "$KTOR_PERSONAL_API_BASE/captcha/checkCode"
private const val KTOR_WIS_PER_ENC_COOKIE = "WIS_PER_ENC"
private const val KTOR_REFERER_TOKEN_COOKIE = "REFERERCE_TOKEN"
private const val KTOR_BINDER_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"

/**
 * 纯 Ktor 跨平台统一门户原生登录与 Passkey 绑定器（Desktop / iOS / 鸿蒙通用，零 WebView、不持久化密码）。
 */
class KtorPortalNativeBinder(
    filesDir: Path? = null,
    secureVault: SecureVault? = null,
    private val dispatchers: AppDispatchers = DefaultAppDispatchers,
    private val client: HttpClient = HttpClientFactory.createDirectClient(
        connectTimeoutMs = 15_000L,
        requestTimeoutMs = 20_000L,
        socketTimeoutMs = 20_000L,
        followRedirects = false,
    ),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cookieJar = KtorPortalCookieJar(filesDir = filesDir, secureVault = secureVault, dispatchers = dispatchers)

    private var mfaUserId: String? = null
    private var mfaReAuthType: String = "3"
    private var mfaChallengeUrl: String = ""
    private var mfaService: String = ""
    private var pwdEncryptSalt: String = ""
    private var execution: String = ""
    private var lt: String = ""

    fun close() {
        runCatching { client.close() }
    }

    suspend fun prepare(usernameHint: String = ""): Result<NativeLoginInitState> = withContext(dispatchers.io) {
        runCatching {
            cookieJar.clear()
            execution = ""
            lt = ""
            pwdEncryptSalt = ""
            mfaUserId = null
            mfaReAuthType = "3"
            mfaChallengeUrl = ""
            mfaService = ""

            val page = followGet(PORTAL_IDS_LOGIN_URL)
            if (page.status >= 400) error("统一门户登录页返回 HTTP ${page.status}")
            extractFormTokens(page.body)
            if (execution.isBlank()) error("未解析到登录表单参数，请稍后重试")

            cookieJar.loadPersistedTrustedCookies()
            ensureBrowserFingerprint()

            val needCaptcha = checkNeedCaptcha(usernameHint.ifBlank { "check" })
            val captchaBytes = if (needCaptcha) fetchCaptchaBytes() else null
            NativeLoginInitState(needCaptcha = needCaptcha, captchaImageBytes = captchaBytes)
        }
    }

    suspend fun refreshCaptcha(): ByteArray? = withContext(dispatchers.io) {
        runCatching { fetchCaptchaBytes() }.getOrNull()
    }

    suspend fun refreshRecheckCaptcha(): ByteArray? = withContext(dispatchers.io) {
        runCatching { fetchRecheckCaptchaBytes() }.getOrNull()
    }

    suspend fun loginAndRegisterPasskey(
        username: String,
        password: String,
        captcha: String,
    ): NativeLoginOutcome = withContext(dispatchers.io) {
        try {
            if (execution.isBlank()) {
                val init = prepare(username)
                if (init.isFailure) {
                    return@withContext NativeLoginOutcome.Failed(
                        message = init.exceptionOrNull()?.message ?: "初始化登录页失败，请重试",
                        captchaImageBytes = null,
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

            val resp = followPostForm(PORTAL_IDS_LOGIN_URL, form, referer = PORTAL_IDS_LOGIN_URL)
            handlePostLoginResponse(resp, defaultError = "登录未通过，请检查学号、密码或验证码")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(KTOR_BINDER_TAG, "loginAndRegisterPasskey failed: ${e.message}")
            NativeLoginOutcome.Failed(
                message = e.message ?: "网络连接异常，请检查网络后重试",
                captchaImageBytes = runCatching { fetchCaptchaBytes() }.getOrNull(),
            )
        }
    }

    /** 发送短信验证码登录所需的动态码（支持手机号或学号）。 */
    suspend fun sendDynamicLoginCode(
        mobileOrUsername: String,
        captcha: String = "",
    ): NativeDynamicCodeSendResult = withContext(dispatchers.io) {
        val target = mobileOrUsername.trim()
        if (target.isBlank()) {
            return@withContext NativeDynamicCodeSendResult.Failed("请输入手机号或学号")
        }
        try {
            if (execution.isBlank()) {
                val init = prepare(target)
                if (init.isFailure) {
                    return@withContext NativeDynamicCodeSendResult.Failed(
                        init.exceptionOrNull()?.message ?: "初始化登录页失败，请重试",
                    )
                }
            }
            val resp = rawRequest(
                method = HttpMethod.Post,
                url = KTOR_IDS_DYNAMIC_CODE_URL,
                body = encodeUrlForm(
                    linkedMapOf(
                        "mobile" to target,
                        "captcha" to captcha.trim(),
                    ),
                ),
                contentType = ContentType.Application.FormUrlEncoded,
                referer = "$PORTAL_IDS_LOGIN_URL?type=dynamicLogin",
                accept = "application/json, text/javascript, */*; q=0.01",
                xhr = true,
            )
            val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
                ?: return@withContext NativeDynamicCodeSendResult.Failed(
                    message = "验证码发送返回异常，请重试",
                    freshCaptchaBytes = runCatching { fetchCaptchaBytes() }.getOrNull(),
                )
            val res = obj["res"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val code = obj["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val msg = obj["returnMessage"]?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: ""
            if (res.equals("success", ignoreCase = true) || code.equals("success", ignoreCase = true)) {
                val cooldown = obj["time"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: obj["codeTime"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    ?: 60
                NativeDynamicCodeSendResult.Sent(
                    cooldownSeconds = cooldown.coerceIn(30, 180),
                    message = msg.ifBlank { "短信验证码已发送，请注意查收" },
                )
            } else {
                val captchaRequired = code.contains("captcha", ignoreCase = true) ||
                    msg.contains("验证码")
                val freshBytes = if (captchaRequired) runCatching { fetchCaptchaBytes() }.getOrNull() else null
                NativeDynamicCodeSendResult.Failed(
                    message = msg.ifBlank { "短信验证码发送失败，请检查手机号或学号" },
                    needCaptcha = captchaRequired,
                    freshCaptchaBytes = freshBytes,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(KTOR_BINDER_TAG, "sendDynamicLoginCode failed: ${e.message}")
            NativeDynamicCodeSendResult.Failed(e.message ?: "网络连接异常，请稍后重试")
        }
    }

    /** 短信验证码登录（cllt=dynamicLogin）并自动签发 Passkey。 */
    suspend fun loginWithDynamicCodeAndRegisterPasskey(
        mobileOrUsername: String,
        dynamicCode: String,
        captcha: String = "",
    ): NativeLoginOutcome = withContext(dispatchers.io) {
        try {
            if (execution.isBlank()) {
                val init = prepare(mobileOrUsername)
                if (init.isFailure) {
                    return@withContext NativeLoginOutcome.Failed(
                        message = init.exceptionOrNull()?.message ?: "初始化登录页失败，请重试",
                        captchaImageBytes = null,
                    )
                }
            }
            val form = linkedMapOf(
                "username" to mobileOrUsername.trim(),
                "dynamicCode" to dynamicCode.trim(),
                "captcha" to captcha.trim(),
                "_eventId" to "submit",
                "cllt" to "dynamicLogin",
                "dllt" to "generalLogin",
                "lt" to lt,
                "execution" to execution,
                "rmShown" to "1",
            )
            val resp = followPostForm(
                url = PORTAL_IDS_LOGIN_URL,
                form = form,
                referer = "$PORTAL_IDS_LOGIN_URL?type=dynamicLogin",
            )
            handlePostLoginResponse(resp, defaultError = "短信登录未通过，请检查手机号/学号或验证码")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(KTOR_BINDER_TAG, "loginWithDynamicCode failed: ${e.message}")
            NativeLoginOutcome.Failed(
                message = e.message ?: "网络连接异常，请检查网络后重试",
                captchaImageBytes = runCatching { fetchCaptchaBytes() }.getOrNull(),
            )
        }
    }

    /** 拉取扫码登录二维码（uuid + 图片字节流）。 */
    suspend fun fetchQrCode(previousUuid: String? = null): Result<NativeQrCodeSession> = withContext(dispatchers.io) {
        runCatching {
            if (execution.isBlank()) {
                val init = prepare()
                if (init.isFailure) throw init.exceptionOrNull() ?: IllegalStateException("初始化登录页失败")
            }
            val ts = currentTimeMillis()
            val tokenUrl = buildString {
                append(KTOR_IDS_QR_TOKEN_URL)
                append("?ts=").append(ts)
                if (!previousUuid.isNullOrBlank()) {
                    append("&uuid=").append(previousUuid.encodeURLParameter())
                }
            }
            val tokenResp = rawRequest(
                method = HttpMethod.Get,
                url = tokenUrl,
                referer = "$PORTAL_IDS_LOGIN_URL?type=qrLogin",
                accept = "text/plain, */*",
                xhr = true,
            )
            val uuid = tokenResp.body.trim()
            if (tokenResp.status >= 400 || uuid.isBlank() || uuid.length > 128 || uuid.contains('<')) {
                error("获取登录二维码令牌失败，请重试")
            }
            val imageBytes = client.executePortalBytes(
                cookieJar = cookieJar,
                url = "$KTOR_IDS_QR_CODE_URL?uuid=${uuid.encodeURLParameter()}",
                userAgent = KTOR_BINDER_UA,
                referer = "$PORTAL_IDS_LOGIN_URL?type=qrLogin",
            )
            if (imageBytes.isEmpty()) error("二维码图片为空，请刷新重试")
            NativeQrCodeSession(uuid = uuid, imageBytes = imageBytes)
        }
    }

    /** 轮询扫码登录状态（0=等待，2=已扫待确认，1=已确认，3=已过期）。 */
    suspend fun checkQrCodeStatus(uuid: String): Result<NativeQrCodeStatus> = withContext(dispatchers.io) {
        runCatching {
            val url = "$KTOR_IDS_QR_STATUS_URL?ts=${currentTimeMillis()}&uuid=${uuid.encodeURLParameter()}"
            val resp = rawRequest(
                method = HttpMethod.Get,
                url = url,
                referer = "$PORTAL_IDS_LOGIN_URL?type=qrLogin",
                accept = "text/plain, */*",
                xhr = true,
            )
            when (resp.body.trim()) {
                "1" -> NativeQrCodeStatus.CONFIRMED
                "2" -> NativeQrCodeStatus.SCANNED
                "3" -> NativeQrCodeStatus.EXPIRED
                else -> NativeQrCodeStatus.WAITING
            }
        }
    }

    /** 扫码确认后提交 qrLoginForm（cllt=qrLogin）并自动签发 Passkey。 */
    suspend fun loginWithQrCodeAndRegisterPasskey(uuid: String): NativeLoginOutcome = withContext(dispatchers.io) {
        try {
            if (execution.isBlank()) {
                return@withContext NativeLoginOutcome.Failed("登录会话已失效，请刷新二维码重试", null)
            }
            val form = linkedMapOf(
                "lt" to lt,
                "uuid" to uuid.trim(),
                "cllt" to "qrLogin",
                "dllt" to "generalLogin",
                "execution" to execution,
                "_eventId" to "submit",
                "rmShown" to "1",
            )
            val resp = followPostForm(
                url = "$PORTAL_IDS_LOGIN_URL?display=qrLogin",
                form = form,
                referer = "$PORTAL_IDS_LOGIN_URL?type=qrLogin",
            )
            handlePostLoginResponse(resp, defaultError = "扫码登录未通过，请刷新二维码重试")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(KTOR_BINDER_TAG, "loginWithQrCode failed: ${e.message}")
            NativeLoginOutcome.Failed(
                message = e.message ?: "网络连接异常，请检查网络后重试",
                captchaImageBytes = null,
            )
        }
    }

    private suspend fun handlePostLoginResponse(
        resp: KtorSimpleResponse,
        defaultError: String,
    ): NativeLoginOutcome {
        AppLog.i(
            KTOR_BINDER_TAG,
            "login response status=${resp.status} url=${resp.url.substringBefore('?')} " +
                "location=${resp.location?.substringBefore('?')} cookies=[${cookieJar.cookieNamesSummary()}]",
        )
        if (PortalCasHtmlParser.isMultiFactorUrl(resp.url)) {
            val challengeUrl = resp.url
            val page = runCatching { followGet(challengeUrl) }.getOrNull()
            page?.let { captureMultiFactorContext(challengeUrl, it.body) }
            AppLog.i(
                KTOR_BINDER_TAG,
                "mfa challenge status=${page?.status} url=${page?.url?.substringBefore('?')} " +
                    "bodyLength=${page?.body?.length} cookies=[${cookieJar.cookieNamesSummary()}]",
            )
            if (mfaUserId == null) {
                val retry = runCatching {
                    rawRequest(
                        method = HttpMethod.Get,
                        url = challengeUrl,
                        referer = PORTAL_IDS_LOGIN_URL,
                    )
                }.getOrNull()
                retry?.let { captureMultiFactorContext(challengeUrl, it.body) }
            }
            if (mfaUserId == null) {
                AppLog.w(
                    KTOR_BINDER_TAG,
                    "mfa context missing looksLikeLoginPage=${page?.body?.contains("pwdEncryptSalt") == true}",
                )
                return NativeLoginOutcome.FallbackToWebView(
                    challengeUrl,
                    "新设备安全校验未完成，请重试",
                )
            }
            return NativeLoginOutcome.NeedsMultiFactor("新设备登录，需要短信验证")
        }

        if (resp.url.contains("/authserver/login", ignoreCase = true)) {
            extractFormTokens(resp.body)
            val errMsg = PortalCasHtmlParser.extractLoginError(resp.body)
            if (resp.body.contains("sliderCaptcha", ignoreCase = true) && errMsg.contains("滑块")) {
                return NativeLoginOutcome.FallbackToWebView(
                    PORTAL_IDS_LOGIN_URL,
                    "触发滑块校验，建议切换「扫码登录」或通过「导入加密密钥文件」同步通行密钥",
                )
            }
            val nextCaptcha = runCatching { fetchCaptchaBytes() }.getOrNull()
            return NativeLoginOutcome.Failed(
                message = errMsg.ifBlank { defaultError },
                captchaImageBytes = nextCaptcha,
            )
        }

        val alreadyAtCenter = resp.status == 200 &&
            resp.url.contains("/personalInfo/personCenter/", ignoreCase = true)
        return finishAfterAuthentication(alreadyAtPersonCenter = alreadyAtCenter)
    }

    suspend fun sendMultiFactorCode(): NativeMultiFactorCodeSent = withContext(dispatchers.io) {
        val userId = mfaUserId ?: throw IllegalStateException("缺少多因素用户标识，请重新登录")
        val typeName = PortalCasHtmlParser.authCodeTypeNameOf(mfaReAuthType)
        val resp = rawRequest(
            method = HttpMethod.Post,
            url = "$PORTAL_IDS_ORIGIN/authserver/dynamicCode/getDynamicCodeByReauth.do",
            body = encodeUrlForm(mapOf("userName" to userId, "authCodeTypeName" to typeName)),
            contentType = ContentType.Application.FormUrlEncoded,
            referer = PORTAL_IDS_LOGIN_URL,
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

    suspend fun submitMultiFactorCode(
        code: String,
        trustDevice: Boolean,
        retryUsername: String = "",
        retryPassword: String = "",
    ): NativeMultiFactorSubmitResult = withContext(dispatchers.io) {
        val userId = mfaUserId
            ?: return@withContext NativeMultiFactorSubmitResult.Rejected("当前不在多因素校验流程中，请重新登录")
        try {
            val resp = rawRequest(
                method = HttpMethod.Post,
                url = "$PORTAL_IDS_ORIGIN/authserver/reAuthCheck/reAuthSubmit.do",
                body = encodeUrlForm(
                    linkedMapOf(
                        "isMultifactor" to "true",
                        "service" to mfaService,
                        "reAuthType" to mfaReAuthType,
                        "userName" to userId,
                        "dynamicCode" to code.trim(),
                        "password" to "",
                        "uuid" to "",
                        "answer1" to "",
                        "answer2" to "",
                        "otpCode" to "",
                        "skipTmpReAuth" to if (trustDevice) "true" else "false",
                    ),
                ),
                contentType = ContentType.Application.FormUrlEncoded,
                referer = mfaChallengeUrl.ifBlank { PORTAL_IDS_LOGIN_URL },
                accept = "application/json",
                xhr = true,
            )
            val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
                ?: return@withContext NativeMultiFactorSubmitResult.Rejected("校验返回异常，请重试")
            val resultCode = obj["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
            AppLog.i(
                KTOR_BINDER_TAG,
                "sms submit status=${resp.status} code=$resultCode servicePresent=${mfaService.isNotBlank()}",
            )
            if (resultCode != "reAuth_success") {
                return@withContext NativeMultiFactorSubmitResult.Rejected(
                    obj["msg"]?.jsonPrimitive?.contentOrNull ?: "验证码错误，请重新输入",
                )
            }

            val savedService = mfaService
            mfaUserId = null
            mfaReAuthType = "3"
            mfaChallengeUrl = ""
            mfaService = ""

            val finalizeLoginUrl = if (savedService.isNotBlank()) {
                "$PORTAL_IDS_LOGIN_URL?service=${savedService.encodeURLParameter()}"
            } else {
                PORTAL_IDS_LOGIN_URL
            }
            var finalized = followGet(finalizeLoginUrl)
            AppLog.i(
                KTOR_BINDER_TAG,
                "mfa finalize landed=${finalized.url.substringBefore('?')} status=${finalized.status} cookies=[${cookieJar.cookieNamesSummary()}]",
            )
            val nextReAuthType = PortalCasHtmlParser.extractReAuthType(finalized.body)
            if (PortalCasHtmlParser.isMultiFactorUrl(finalized.url) && nextReAuthType == "19") {
                if (submitTrustedDeviceNotice(trustDevice, savedService, finalized.url)) {
                    finalized = followGet(finalizeLoginUrl)
                }
            }

            cookieJar.savePersistedTrustedCookies()

            val alreadyAtCenter = finalized.status == 200 &&
                finalized.url.contains("/personalInfo/personCenter/", ignoreCase = true)
            var outcome = runCatching {
                finishAfterAuthentication(
                    allowDropAuthSessionRetry = true,
                    alreadyAtPersonCenter = alreadyAtCenter,
                )
            }.getOrElse { e ->
                NativeLoginOutcome.FallbackToWebView(
                    KTOR_PERSON_CENTER_SECURITY_URL,
                    e.message ?: "验证已通过，但绑定未完成",
                )
            }

            if (outcome is NativeLoginOutcome.FallbackToWebView &&
                retryUsername.isNotBlank() &&
                retryPassword.isNotBlank()
            ) {
                outcome = reloginWithTrustedCookies(retryUsername, retryPassword, outcome)
            }
            NativeMultiFactorSubmitResult.Completed(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NativeMultiFactorSubmitResult.NetworkError(e.message ?: "网络连接异常，请检查网络后重试")
        }
    }

    suspend fun submitNativeRecheck(
        password: String,
        captcha: String,
    ): NativeRecheckSubmitResult = withContext(dispatchers.io) {
        try {
            val pwdKey = cookieJar.findValue(KTOR_WIS_PER_ENC_COOKIE)
            if (pwdKey.isBlank()) {
                return@withContext NativeRecheckSubmitResult.Rejected(
                    message = "缺少加密参数，请返回重新登录",
                    freshCaptchaBytes = null,
                )
            }
            val encryptedPwd = IdsPasswordEncryptor.encrypt(password, pwdKey)
            val reqBody = buildJsonObject {
                put("reauthType", "password")
                put("password", encryptedPwd)
                put("captcha", captcha.trim())
                put("n", PortalWebAuthnCrypto.randomNonce())
            }.toString()

            val resp = requestApiJson("$KTOR_PERSONAL_API_BASE/common/recheckUserInfo", HttpMethod.Post, reqBody)
                ?: return@withContext NativeRecheckSubmitResult.Rejected(
                    message = "验证响应异常，请重试",
                    freshCaptchaBytes = runCatching { fetchRecheckCaptchaBytes() }.getOrNull(),
                )
            val code = resp["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val message = resp["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (code != "0") {
                return@withContext NativeRecheckSubmitResult.Rejected(
                    message = message.ifBlank { "图形动态码错误，请重试" },
                    freshCaptchaBytes = runCatching { fetchRecheckCaptchaBytes() }.getOrNull(),
                )
            }
            val bundle = registerPasskeyNatively()
            NativeRecheckSubmitResult.Bound(bundle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(KTOR_BINDER_TAG, "submitNativeRecheck failed: ${e.message}")
            NativeRecheckSubmitResult.Rejected(
                message = e.message ?: "二次验证失败，请重试",
                freshCaptchaBytes = runCatching { fetchRecheckCaptchaBytes() }.getOrNull(),
            )
        }
    }

    private suspend fun finishAfterAuthentication(
        allowDropAuthSessionRetry: Boolean = false,
        alreadyAtPersonCenter: Boolean = false,
    ): NativeLoginOutcome {
        if (!alreadyAtPersonCenter) {
            var centerPage = followGet("$PORTAL_IDS_ORIGIN/personalInfo/personCenter/index.html")
            val blockedByCas = PortalCasHtmlParser.isMultiFactorUrl(centerPage.url) ||
                centerPage.url.contains("/authserver/login", ignoreCase = true)
            if (blockedByCas && allowDropAuthSessionRetry && cookieJar.hasCookie("CASTGC")) {
                cookieJar.dropAuthServerJSessionIds()
                centerPage = followGet("$PORTAL_IDS_ORIGIN/personalInfo/personCenter/index.html")
            }
            if (PortalCasHtmlParser.isMultiFactorUrl(centerPage.url) ||
                centerPage.url.contains("/authserver/login", ignoreCase = true)
            ) {
                return NativeLoginOutcome.FallbackToWebView(
                    targetUrl = centerPage.url,
                    message = "暂无法进入个人中心，可尝试重新登录或导入手机端导出的密钥文件",
                )
            }
        }

        val recheckResp = requestApiJson("$KTOR_PERSONAL_API_BASE/common/isUserRecheckNecessary", HttpMethod.Get, null)
        val recheckCode = recheckResp?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
        if (recheckCode != "0") {
            val approachBody = buildJsonObject { put("n", PortalWebAuthnCrypto.randomNonce()) }.toString()
            val approachResp = requestApiJson("$KTOR_PERSONAL_API_BASE/common/recheckApproach", HttpMethod.Post, approachBody)
            val approachCode = approachResp?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
            val approachName = (approachResp?.get("datas") as? JsonObject)
                ?.get("approachName")?.jsonPrimitive?.contentOrNull.orEmpty()
            val hasEncKey = cookieJar.findValue(KTOR_WIS_PER_ENC_COOKIE).isNotBlank()
            if (approachCode == "0" &&
                (approachName.equals("password", ignoreCase = true) || approachName.isBlank()) &&
                hasEncKey
            ) {
                val captchaBytes = runCatching { fetchRecheckCaptchaBytes() }.getOrNull()
                if (captchaBytes != null && captchaBytes.isNotEmpty()) {
                    return NativeLoginOutcome.NeedsNativeRecheck(
                        captchaImageBytes = captchaBytes,
                        message = "需要完成二次图形验证",
                    )
                }
            }
            return NativeLoginOutcome.NeedsWebRecheck(
                targetUrl = KTOR_PERSON_CENTER_SECURITY_URL,
                message = "该账号当前验证方式暂不支持直连，请从手机端导出密钥文件后导入",
            )
        }
        return NativeLoginOutcome.BoundNative(registerPasskeyNatively())
    }

    private suspend fun registerPasskeyNatively(): PortalPasskeyBundle {
        val startBody = buildJsonObject { put("n", PortalWebAuthnCrypto.randomNonce()) }.toString()
        val startJson = requestApiJson("$KTOR_PERSONAL_API_BASE/accountSecurity/startRegister", HttpMethod.Post, startBody)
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

        val attestation = PortalWebAuthnCrypto.createRegistrationAttestation(
            rpId = rpId,
            challengeRaw = challengeRaw,
        )

        val responseInner = buildJsonObject {
            put("requestId", requestId)
            putJsonObject("credential") {
                put("type", "public-key")
                put("id", attestation.credentialIdB64Url)
                putJsonObject("response") {
                    put("attestationObject", attestation.attestationObjectB64Url)
                    put("clientDataJSON", attestation.clientDataJsonB64Url)
                }
                putJsonObject("clientExtensionResults") {}
            }
            put("sessionToken", null as String?)
        }.toString()

        val deviceName = "${DeviceProfileProvider.current().model.ifBlank { "KMP" }} (南信拾光)"
        val finishBody = buildJsonObject {
            put("deviceName", deviceName)
            put("anonbiometricsd", null as String?)
            put("response", responseInner)
            put("n", "0.9239225681951135")
        }.toString()

        val finishJson = requestApiJson("$KTOR_PERSONAL_API_BASE/accountSecurity/finishRegister", HttpMethod.Post, finishBody)
            ?: error("finishRegister 未返回有效 JSON")
        if (finishJson["code"]?.jsonPrimitive?.contentOrNull != "0") {
            error(finishJson["message"]?.jsonPrimitive?.contentOrNull ?: "服务器拒绝了通行密钥注册")
        }
        val datas = finishJson["datas"] as? JsonObject ?: error("finishRegister 缺少 datas")
        val userId = datas["result"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val anonId = datas["anonbiometricsd"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (userId.isBlank() || anonId.isBlank()) {
            error("finishRegister 响应缺少用户标识")
        }

        cookieJar.savePersistedTrustedCookies()
        return PortalPasskeyBundle(
            rpId = rpId,
            credentialId = attestation.credentialIdB64Url,
            privateKeyPkcs8Pem = attestation.privateKeyPkcs8Pem,
            userId = userId,
            anonBiometricsId = anonId,
            deviceName = deviceName,
            createdAt = currentTimeMillis(),
        )
    }

    private suspend fun submitTrustedDeviceNotice(
        trustDevice: Boolean,
        service: String,
        referer: String,
    ): Boolean {
        val resp = rawRequest(
            method = HttpMethod.Post,
            url = "$PORTAL_IDS_ORIGIN/authserver/reAuthCheck/reAuthSubmit.do",
            body = encodeUrlForm(
                linkedMapOf(
                    "isMultifactor" to "true",
                    "service" to service,
                    "reAuthType" to "19",
                    "password" to "",
                    "dynamicCode" to "",
                    "uuid" to "",
                    "answer1" to "",
                    "answer2" to "",
                    "otpCode" to "",
                    "skipTmpReAuth" to if (trustDevice) "true" else "false",
                ),
            ),
            contentType = ContentType.Application.FormUrlEncoded,
            referer = referer.ifBlank { PORTAL_IDS_LOGIN_URL },
            accept = "application/json",
            xhr = true,
        )
        val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
        val code = obj?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
        return resp.status in 200..299 && code != "reAuth_failed" && code != "reAuth_unauthorized"
    }

    private suspend fun reloginWithTrustedCookies(
        username: String,
        password: String,
        fallback: NativeLoginOutcome,
    ): NativeLoginOutcome = runCatching {
        val persistent = cookieJar.persistentCookies()
        cookieJar.clear()
        execution = ""
        lt = ""
        pwdEncryptSalt = ""

        val page = followGet(PORTAL_IDS_LOGIN_URL)
        if (page.status >= 400) return fallback
        extractFormTokens(page.body)
        if (execution.isBlank()) return fallback
        cookieJar.restorePersistentIfAbsent(persistent)
        ensureBrowserFingerprint()

        val needCap = checkNeedCaptcha(username.trim().ifBlank { "check" })
        if (needCap) {
            return NativeLoginOutcome.RetryNativeLogin(
                message = "短信验证已通过，请输入验证码继续登录",
                needCaptcha = true,
                captchaImageBytes = runCatching { fetchCaptchaBytes() }.getOrNull(),
            )
        }

        val encryptedPwd = IdsPasswordEncryptor.encrypt(password, pwdEncryptSalt)
        val resp = followPostForm(
            PORTAL_IDS_LOGIN_URL,
            linkedMapOf(
                "username" to username.trim(),
                "password" to encryptedPwd,
                "captcha" to "",
                "_eventId" to "submit",
                "cllt" to "userNameLogin",
                "dllt" to "generalLogin",
                "lt" to lt,
                "execution" to execution,
                "rmShown" to "1",
            ),
            referer = PORTAL_IDS_LOGIN_URL,
        )
        if (PortalCasHtmlParser.isMultiFactorUrl(resp.url) || resp.url.contains("/authserver/login", ignoreCase = true)) {
            extractFormTokens(resp.body)
            val capBytes = runCatching { fetchCaptchaBytes() }.getOrNull()
            return NativeLoginOutcome.RetryNativeLogin(
                message = "短信验证已通过，请点击登录继续",
                needCaptcha = capBytes != null && capBytes.isNotEmpty(),
                captchaImageBytes = capBytes,
            )
        }
        finishAfterAuthentication(allowDropAuthSessionRetry = false)
    }.getOrElse { fallback }

    private suspend fun ensureBrowserFingerprint() {
        if (cookieJar.hasCookie(PORTAL_BFP_COOKIE_NAME)) return
        runCatching {
            val bfp = PortalDeviceFingerprint.compute()
            val url = "$PORTAL_IDS_BFP_INFO_URL?bfp=$bfp&_=${currentTimeMillis()}"
            rawRequest(
                method = HttpMethod.Get,
                url = url,
                referer = PORTAL_IDS_LOGIN_URL,
                accept = "application/json, */*",
                xhr = true,
            )
            if (!cookieJar.hasCookie(PORTAL_BFP_COOKIE_NAME)) {
                cookieJar.setCookie(PORTAL_BFP_COOKIE_NAME, bfp, "/")
            }
            cookieJar.savePersistedTrustedCookies()
        }
    }

    private suspend fun checkNeedCaptcha(username: String): Boolean {
        val url = "$KTOR_IDS_CHECK_CAPTCHA_URL?username=${username.encodeURLParameter()}&_=${currentTimeMillis()}"
        val resp = rawRequest(HttpMethod.Get, url, accept = "application/json, */*")
        val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
        return obj?.get("isNeed")?.jsonPrimitive?.contentOrNull == "true"
    }

    private suspend fun fetchCaptchaBytes(): ByteArray =
        client.executePortalBytes(
            cookieJar = cookieJar,
            url = "$KTOR_IDS_GET_CAPTCHA_URL?${currentTimeMillis()}",
            userAgent = KTOR_BINDER_UA,
            referer = PORTAL_IDS_LOGIN_URL,
        )

    private suspend fun fetchRecheckCaptchaBytes(): ByteArray =
        client.executePortalBytes(
            cookieJar = cookieJar,
            url = "$KTOR_PERSONAL_CAPTCHA_URL?data=${currentTimeMillis()}",
            userAgent = KTOR_BINDER_UA,
            referer = KTOR_PERSON_CENTER_SECURITY_URL,
        )

    private suspend fun requestApiJson(url: String, method: HttpMethod, jsonBody: String?): JsonObject? {
        val finalUrl = if (method == HttpMethod.Get && !url.contains("t=")) {
            val sep = if (url.contains('?')) '&' else '?'
            "$url${sep}t=${currentTimeMillis() / 1000L}"
        } else {
            url
        }
        val refererToken = cookieJar.findValue(KTOR_REFERER_TOKEN_COOKIE)
        val extraHeaders = if (refererToken.isNotBlank()) mapOf("refererToken" to refererToken) else emptyMap()
        val resp = rawRequest(
            method = method,
            url = finalUrl,
            body = jsonBody,
            contentType = ContentType.Application.Json,
            referer = KTOR_PERSON_CENTER_SECURITY_URL,
            accept = "application/json",
            xhr = true,
            extraHeaders = extraHeaders,
        )
        return runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
    }

    private suspend fun followGet(url: String): KtorSimpleResponse {
        var resp = rawRequest(HttpMethod.Get, url)
        repeat(8) {
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            val nextUrl = resolveRelativeUrl(resp.url, loc)
            resp = rawRequest(HttpMethod.Get, nextUrl, referer = resp.url)
        }
        return resp
    }

    private suspend fun followPostForm(url: String, form: Map<String, String>, referer: String): KtorSimpleResponse {
        var resp = rawRequest(
            method = HttpMethod.Post,
            url = url,
            body = encodeUrlForm(form),
            contentType = ContentType.Application.FormUrlEncoded,
            referer = referer,
        )
        repeat(8) {
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            val nextUrl = resolveRelativeUrl(resp.url, loc)
            if (PortalCasHtmlParser.isMultiFactorUrl(nextUrl)) {
                return resp.copy(url = nextUrl)
            }
            resp = rawRequest(HttpMethod.Get, nextUrl, referer = resp.url)
        }
        return resp
    }

    private suspend fun rawRequest(
        method: HttpMethod,
        url: String,
        body: String? = null,
        contentType: ContentType? = null,
        referer: String? = null,
        accept: String = "text/html,application/xhtml+xml,*/*",
        xhr: Boolean = false,
        extraHeaders: Map<String, String> = emptyMap(),
    ): KtorSimpleResponse = client.executePortalRequest(
        cookieJar = cookieJar,
        method = method,
        url = url,
        userAgent = KTOR_BINDER_UA,
        body = body,
        contentTypeHeader = contentType,
        referer = referer,
        accept = accept,
        xhr = xhr,
        extraHeaders = extraHeaders,
    )

    private fun extractFormTokens(html: String) {
        val tokens = PortalCasHtmlParser.extractFormTokens(html)
        tokens.pwdEncryptSalt?.let { pwdEncryptSalt = it }
        tokens.execution?.let { execution = it }
        tokens.lt?.let { lt = it }
    }

    private fun captureMultiFactorContext(challengeUrl: String, html: String) {
        val ctx = PortalCasHtmlParser.parseMultiFactorContext(challengeUrl, html) ?: return
        mfaUserId = ctx.userId
        mfaReAuthType = ctx.reAuthType
        mfaChallengeUrl = ctx.challengeUrl
        mfaService = ctx.service
    }
}
