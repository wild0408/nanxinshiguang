package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.DeviceProfileProvider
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
import java.io.IOException
import java.net.URLEncoder

/**
 * 原生统一门户登录与 Passkey 注册会话（仅单次绑定生命周期存活，不持久化密码）。
 */
class PortalNativeBinder {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = PortalNativeBinderHttpClient(json)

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
            http.clearCookies()
            execution = ""
            lt = ""
            pwdEncryptSalt = ""
            mfaUserId = null
            mfaReAuthType = "3"
            mfaChallengeUrl = ""
            mfaService = ""

            val page = http.followGet(IDS_LOGIN_URL)
            if (page.status >= 400) error("统一门户登录页返回 HTTP ${page.status}")
            extractFormTokens(page.body)
            if (execution.isBlank()) error("未解析到登录表单参数，请改用网页登录")
            // 仅补充 WebView 中的持久化信任设备 Cookie，不覆盖当前登录会话刚建立的 JSESSIONID / route
            http.importPersistentCookiesFromWebView()
            // 对齐官方 common-header.js：确保持有服务端签发的 MULTIFACTOR_BROWSER_FINGERPRINT 指纹 Cookie，
            // 否则短信 reAuthSubmit 成功后回跳 /authserver/login 会因缺少设备指纹被再次拦回 reAuthLoginView.do。
            http.ensureBrowserFingerprint()

            val needCaptcha = http.checkNeedCaptcha(usernameHint.ifBlank { "check" })
            val captchaBytes = if (needCaptcha) http.fetchCaptchaBytes() else null
            NativeLoginInitState(needCaptcha = needCaptcha, captchaImageBytes = captchaBytes)
        }
    }

    suspend fun refreshCaptcha(): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { http.fetchCaptchaBytes() }.getOrNull()
    }

    /** 原生刷新第三步二次验证图形动态码。 */
    suspend fun refreshRecheckCaptcha(): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { http.fetchRecheckCaptchaBytes() }.getOrNull()
    }

    /** 在用户手动切换到网页兜底前，按需将当前原生会话 Cookie 同步到 WebView。 */
    fun syncSessionToWebView() {
        http.syncCookiesToWebView()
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
            val pwdKey = http.findCookieValue(WIS_PER_ENC_COOKIE)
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
                put("n", PortalWebAuthnCrypto.randomNonce())
            }.toString()

            val resp = http.requestApiJson("$PERSONAL_API_BASE/common/recheckUserInfo", "POST", reqBody)
                ?: return@withContext NativeRecheckSubmitResult.Rejected(
                    message = "验证响应异常，请重试",
                    freshCaptchaBytes = runCatching { http.fetchRecheckCaptchaBytes() }.getOrNull(),
                )
            val code = resp["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val message = resp["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
            AppLog.i(BINDER_LOG_TAG, "native recheckUserInfo code=$code")
            if (code != "0") {
                val freshBytes = runCatching { http.fetchRecheckCaptchaBytes() }.getOrNull()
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
            AppLog.w(BINDER_LOG_TAG, "submitNativeRecheck failed: ${e.message}")
            NativeRecheckSubmitResult.Rejected(
                message = e.message ?: "二次验证失败，请重试",
                freshCaptchaBytes = runCatching { http.fetchRecheckCaptchaBytes() }.getOrNull(),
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

            val resp = http.followPostForm(IDS_LOGIN_URL, form, referer = IDS_LOGIN_URL)
            handlePostLoginResponse(resp, defaultError = "登录未通过，请检查学号、密码或验证码")
        } catch (e: IOException) {
            NativeLoginOutcome.Failed("网络连接异常，请检查网络后重试", runCatching { http.fetchCaptchaBytes() }.getOrNull())
        } catch (e: Exception) {
            http.syncCookiesToWebView()
            NativeLoginOutcome.FallbackToWebView(
                PERSON_CENTER_SECURITY_URL,
                e.message ?: "原生绑定未完成，已为你切换到网页继续",
            )
        }
    }

    /** 发送短信验证码登录所需的动态码（支持手机号或学号）。 */
    suspend fun sendDynamicLoginCode(
        mobileOrUsername: String,
        captcha: String = "",
    ): NativeDynamicCodeSendResult = withContext(Dispatchers.IO) {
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
            val body = "mobile=${URLEncoder.encode(target, "UTF-8")}&captcha=${URLEncoder.encode(captcha.trim(), "UTF-8")}"
            val resp = http.rawRequest(
                method = "POST",
                url = IDS_DYNAMIC_CODE_URL,
                body = body,
                contentType = "application/x-www-form-urlencoded; charset=UTF-8",
                referer = "$IDS_LOGIN_URL?type=dynamicLogin",
                accept = "application/json, text/javascript, */*; q=0.01",
                xhr = true,
            )
            val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
                ?: return@withContext NativeDynamicCodeSendResult.Failed(
                    message = "验证码发送返回异常，请重试",
                    freshCaptchaBytes = runCatching { http.fetchCaptchaBytes() }.getOrNull(),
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
                val freshBytes = if (captchaRequired) runCatching { http.fetchCaptchaBytes() }.getOrNull() else null
                NativeDynamicCodeSendResult.Failed(
                    message = msg.ifBlank { "短信验证码发送失败，请检查手机号或学号" },
                    needCaptcha = captchaRequired,
                    freshCaptchaBytes = freshBytes,
                )
            }
        } catch (e: IOException) {
            NativeDynamicCodeSendResult.Failed("网络连接异常，请稍后重试")
        } catch (e: Exception) {
            AppLog.w(BINDER_LOG_TAG, "sendDynamicLoginCode failed: ${e.message}")
            NativeDynamicCodeSendResult.Failed(e.message ?: "验证码发送失败，请稍后重试")
        }
    }

    /** 短信验证码登录（cllt=dynamicLogin）并自动签发 Passkey。 */
    suspend fun loginWithDynamicCodeAndRegisterPasskey(
        mobileOrUsername: String,
        dynamicCode: String,
        captcha: String = "",
    ): NativeLoginOutcome = withContext(Dispatchers.IO) {
        try {
            if (execution.isBlank()) {
                val init = prepare(mobileOrUsername)
                if (init.isFailure) {
                    return@withContext NativeLoginOutcome.FallbackToWebView(
                        IDS_LOGIN_URL,
                        init.exceptionOrNull()?.message ?: "初始化登录页失败，已切换网页登录",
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
            val resp = http.followPostForm(
                url = IDS_LOGIN_URL,
                form = form,
                referer = "$IDS_LOGIN_URL?type=dynamicLogin",
            )
            handlePostLoginResponse(resp, defaultError = "短信登录未通过，请检查手机号/学号或验证码")
        } catch (e: IOException) {
            NativeLoginOutcome.Failed("网络连接异常，请检查网络后重试", runCatching { http.fetchCaptchaBytes() }.getOrNull())
        } catch (e: Exception) {
            http.syncCookiesToWebView()
            NativeLoginOutcome.FallbackToWebView(
                PERSON_CENTER_SECURITY_URL,
                e.message ?: "原生绑定未完成，已为你切换到网页继续",
            )
        }
    }

    /** 拉取扫码登录二维码（uuid + 图片字节流）。 */
    suspend fun fetchQrCode(previousUuid: String? = null): Result<NativeQrCodeSession> = withContext(Dispatchers.IO) {
        runCatching {
            if (execution.isBlank()) {
                val init = prepare()
                if (init.isFailure) throw init.exceptionOrNull() ?: IllegalStateException("初始化登录页失败")
            }
            val ts = System.currentTimeMillis()
            val tokenUrl = buildString {
                append(IDS_QR_TOKEN_URL)
                append("?ts=").append(ts)
                if (!previousUuid.isNullOrBlank()) {
                    append("&uuid=").append(URLEncoder.encode(previousUuid, "UTF-8"))
                }
            }
            val tokenResp = http.rawRequest(
                method = "GET",
                url = tokenUrl,
                referer = "$IDS_LOGIN_URL?type=qrLogin",
                accept = "text/plain, */*",
                xhr = true,
            )
            val uuid = tokenResp.body.trim()
            if (tokenResp.status >= 400 || uuid.isBlank() || uuid.length > 128 || uuid.contains('<')) {
                error("获取登录二维码令牌失败，请重试")
            }
            val imageBytes = http.fetchQrCodeBytes(uuid)
            if (imageBytes.isEmpty()) error("二维码图片为空，请刷新重试")
            NativeQrCodeSession(uuid = uuid, imageBytes = imageBytes)
        }
    }

    /** 轮询扫码登录状态（0=等待，2=已扫待确认，1=已确认，3=已过期）。 */
    suspend fun checkQrCodeStatus(uuid: String): Result<NativeQrCodeStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$IDS_QR_STATUS_URL?ts=${System.currentTimeMillis()}&uuid=${URLEncoder.encode(uuid, "UTF-8")}"
            val resp = http.rawRequest(
                method = "GET",
                url = url,
                referer = "$IDS_LOGIN_URL?type=qrLogin",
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
    suspend fun loginWithQrCodeAndRegisterPasskey(uuid: String): NativeLoginOutcome = withContext(Dispatchers.IO) {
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
            val resp = http.followPostForm(
                url = "$IDS_LOGIN_URL?display=qrLogin",
                form = form,
                referer = "$IDS_LOGIN_URL?type=qrLogin",
            )
            handlePostLoginResponse(resp, defaultError = "扫码登录未通过，请刷新二维码重试")
        } catch (e: IOException) {
            NativeLoginOutcome.Failed("网络连接异常，请检查网络后重试", null)
        } catch (e: Exception) {
            http.syncCookiesToWebView()
            NativeLoginOutcome.FallbackToWebView(
                PERSON_CENTER_SECURITY_URL,
                e.message ?: "原生绑定未完成，已为你切换到网页继续",
            )
        }
    }

    private fun handlePostLoginResponse(
        resp: PortalNativeBinderHttpClient.SimpleResp,
        defaultError: String,
    ): NativeLoginOutcome {
        AppLog.i(
            BINDER_LOG_TAG,
            "login response url=${resp.url} status=${resp.status} location=${resp.location?.substringBefore('?')}",
        )
        if (isMultiFactorUrl(resp.url)) {
            val challengeUrl = resp.url
            val page = runCatching { http.followGet(challengeUrl) }.getOrNull()
            AppLog.i(
                BINDER_LOG_TAG,
                "mfa challenge url=${challengeUrl.substringBefore('?')} pageStatus=${page?.status} pageLength=${page?.body?.length}",
            )
            http.syncCookiesToWebView()
            page?.let { captureMultiFactorContext(challengeUrl, it.body) }
            if (mfaUserId == null) {
                return NativeLoginOutcome.FallbackToWebView(
                    challengeUrl,
                    "需要在新设备上完成一次校验，请通过网页完成",
                )
            }
            return NativeLoginOutcome.NeedsMultiFactor("新设备登录，需要短信验证")
        }
        if (resp.url.contains("/authserver/login", ignoreCase = true)) {
            extractFormTokens(resp.body)
            val errMsg = extractLoginError(resp.body)
            if (resp.body.contains("sliderCaptcha", ignoreCase = true) && errMsg.contains("滑块")) {
                http.syncCookiesToWebView()
                return NativeLoginOutcome.FallbackToWebView(
                    IDS_LOGIN_URL,
                    "触发滑块校验，请通过网页完成登录",
                )
            }
            val nextCaptcha = runCatching { http.fetchCaptchaBytes() }.getOrNull()
            return NativeLoginOutcome.Failed(
                message = errMsg.ifBlank { defaultError },
                captchaImageBytes = nextCaptcha,
            )
        }

        val alreadyAtCenter = resp.status == 200 &&
            resp.url.contains("/personalInfo/personCenter/", ignoreCase = true)
        return finishAfterAuthentication(alreadyAtPersonCenter = alreadyAtCenter)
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
            var centerPage = http.followGet("$IDS_ORIGIN/personalInfo/personCenter/index.html", traceTag = "center_1")
            AppLog.d(
                BINDER_LOG_TAG,
                "finishAfterAuthentication landed=${centerPage.url.substringBefore('?')} status=${centerPage.status}",
            )
            // 如果携带了旧 /authserver JSESSIONID 仍被拦在多因素页，但已持有 CASTGC，则丢弃旧 JSESSIONID 用 CASTGC 重新进个人中心
            val blockedByCas = isMultiFactorUrl(centerPage.url) ||
                centerPage.url.contains("/authserver/login", ignoreCase = true)
            if (blockedByCas && allowDropAuthSessionRetry && http.hasCookie("CASTGC")) {
                http.dropAuthServerJSessionIds()
                AppLog.i(BINDER_LOG_TAG, "retrying personCenter with CASTGC after dropping /authserver JSESSIONID")
                centerPage = http.followGet(
                    "$IDS_ORIGIN/personalInfo/personCenter/index.html",
                    traceTag = "center_2_castgc",
                )
                AppLog.d(
                    BINDER_LOG_TAG,
                    "finishAfterAuthentication retry landed=${centerPage.url.substringBefore('?')} status=${centerPage.status}",
                )
            }

            // 如果仍未能进入个人中心（仍被 CAS 拦在多因素或登录页），不能误判为安全页二次图形码校验
            if (isMultiFactorUrl(centerPage.url) || centerPage.url.contains("/authserver/login", ignoreCase = true)) {
                http.syncCookiesToWebView()
                return NativeLoginOutcome.FallbackToWebView(
                    targetUrl = centerPage.url,
                    message = "需要通过网页继续完成验证",
                )
            }
        }

        val recheckResp = http.requestApiJson("$PERSONAL_API_BASE/common/isUserRecheckNecessary", "GET", null)
        val recheckCode = recheckResp?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
        AppLog.d(BINDER_LOG_TAG, "finishAfterAuthentication recheckCode=$recheckCode")
        if (recheckCode != "0") {
            val approachBody = buildJsonObject {
                put("n", PortalWebAuthnCrypto.randomNonce())
            }.toString()
            val approachResp = http.requestApiJson("$PERSONAL_API_BASE/common/recheckApproach", "POST", approachBody)
            val approachCode = approachResp?.get("code")?.jsonPrimitive?.contentOrNull.orEmpty()
            val approachName = (approachResp?.get("datas") as? JsonObject)
                ?.get("approachName")?.jsonPrimitive?.contentOrNull.orEmpty()
            val hasEncKey = http.findCookieValue(WIS_PER_ENC_COOKIE).isNotBlank()
            AppLog.d(
                BINDER_LOG_TAG,
                "recheckApproach code=$approachCode approachName=$approachName hasEncKey=$hasEncKey",
            )
            if (approachCode == "0" &&
                (approachName.equals("password", ignoreCase = true) || approachName.isBlank()) &&
                hasEncKey
            ) {
                val captchaBytes = runCatching { http.fetchRecheckCaptchaBytes() }.getOrNull()
                if (captchaBytes != null && captchaBytes.isNotEmpty()) {
                    AppLog.d(BINDER_LOG_TAG, "native recheck captcha ready bytes=${captchaBytes.size}")
                    return NativeLoginOutcome.NeedsNativeRecheck(
                        captchaImageBytes = captchaBytes,
                        message = "需要完成二次图形验证",
                    )
                }
            }
            http.syncCookiesToWebView()
            return NativeLoginOutcome.NeedsWebRecheck(
                targetUrl = PERSON_CENTER_SECURITY_URL,
                message = "需要完成二次图形验证",
            )
        }
        return NativeLoginOutcome.BoundNative(registerPasskeyNatively())
    }

    private fun registerPasskeyNatively(): PortalPasskeyBundle {
        val startBody = buildJsonObject { put("n", PortalWebAuthnCrypto.randomNonce()) }.toString()
        val startJson = http.requestApiJson("$PERSONAL_API_BASE/accountSecurity/startRegister", "POST", startBody)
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

        val deviceName = "${DeviceProfileProvider.current().model.ifBlank { "Android" }} (南信拾光)"
        val finishBody = buildJsonObject {
            put("deviceName", deviceName)
            put("anonbiometricsd", null as String?)
            put("response", responseInner)
            put("n", "0.9239225681951135")
        }.toString()

        val finishJson = http.requestApiJson("$PERSONAL_API_BASE/accountSecurity/finishRegister", "POST", finishBody)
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
            credentialId = attestation.credentialIdB64Url,
            privateKeyPkcs8Pem = attestation.privateKeyPkcs8Pem,
            userId = userId,
            anonBiometricsId = anonId,
            deviceName = deviceName,
            createdAt = System.currentTimeMillis(),
        )
    }

    /** 发送多因素短信，返回给 UI 的展示信息。 */
    suspend fun sendMultiFactorCode(): NativeMultiFactorCodeSent = withContext(Dispatchers.IO) {
        val userId = mfaUserId ?: throw IllegalStateException("缺少多因素用户标识，请重新登录")
        val typeName = authCodeTypeNameOf(mfaReAuthType)
        val resp = http.rawRequest(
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
            val resp = http.rawRequest(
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
            AppLog.i(BINDER_LOG_TAG, "sms submit status=${resp.status} code=$resultCode servicePresent=${mfaService.isNotBlank()}")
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
            var finalized = http.followGet(finalizeLoginUrl, traceTag = "mfa_finalize")
            val cookieSummary = http.cookieSummary()
            val nextReAuthType = extractReAuthType(finalized.body)
            AppLog.i(
                BINDER_LOG_TAG,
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
                    finalized = http.followGet(finalizeLoginUrl, traceTag = "mfa_notice_finalize")
                    AppLog.i(
                        BINDER_LOG_TAG,
                        "mfa notice finalize landed=${finalized.url.substringBefore('?')} status=${finalized.status}",
                    )
                }
            }

            // 仅将持久化信任 Cookie（如 MULTIFACTOR_BROWSER_FINGERPRINT / happyVoyage）落盘
            http.syncPersistentCookiesToWebView()

            val alreadyAtCenter = finalized.status == 200 &&
                finalized.url.contains("/personalInfo/personCenter/", ignoreCase = true)
            var outcome = runCatching {
                finishAfterAuthentication(
                    allowDropAuthSessionRetry = true,
                    alreadyAtPersonCenter = alreadyAtCenter,
                )
            }.getOrElse { e ->
                http.syncCookiesToWebView()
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

    /** 已信任设备确认提醒（对应 reAuth.js doNotice）。 */
    private fun submitTrustedDeviceNotice(
        trustDevice: Boolean,
        service: String,
        referer: String,
    ): Boolean {
        val resp = http.rawRequest(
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
        AppLog.i(BINDER_LOG_TAG, "trusted device notice submit status=${resp.status} code=$code")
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
            val persistent = http.persistentCookies()
            http.clearCookies()
            execution = ""
            lt = ""
            pwdEncryptSalt = ""

            val page = http.followGet(IDS_LOGIN_URL, traceTag = "relogin_prepare")
            if (page.status >= 400) return fallback
            extractFormTokens(page.body)
            if (execution.isBlank()) return fallback
            http.restorePersistentCookiesIfAbsent(persistent)
            http.importPersistentCookiesFromWebView()
            http.ensureBrowserFingerprint()

            val needCap = http.checkNeedCaptcha(username.trim().ifBlank { "check" })
            val persistentNames = http.persistentCookieSummary()
            AppLog.i(BINDER_LOG_TAG, "mfa silent relogin prepared needCaptcha=$needCap persistent=[$persistentNames]")

            if (needCap) {
                val capBytes = runCatching { http.fetchCaptchaBytes() }.getOrNull()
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
            val resp = http.followPostForm(IDS_LOGIN_URL, form, referer = IDS_LOGIN_URL)
            AppLog.i(BINDER_LOG_TAG, "mfa silent relogin response url=${resp.url.substringBefore('?')} status=${resp.status}")
            if (isMultiFactorUrl(resp.url) || resp.url.contains("/authserver/login", ignoreCase = true)) {
                extractFormTokens(resp.body)
                val capBytes = runCatching { http.fetchCaptchaBytes() }.getOrNull()
                return NativeLoginOutcome.RetryNativeLogin(
                    message = "短信验证已通过，请点击登录继续",
                    needCaptcha = capBytes != null && capBytes.isNotEmpty(),
                    captchaImageBytes = capBytes,
                )
            }
            finishAfterAuthentication(allowDropAuthSessionRetry = false)
        }.getOrElse { e ->
            AppLog.w(BINDER_LOG_TAG, "mfa silent relogin failed: ${e.message}")
            fallback
        }
    }

    private fun extractFormTokens(html: String) {
        val tokens = PortalCasHtmlParser.extractFormTokens(html)
        tokens.pwdEncryptSalt?.let { pwdEncryptSalt = it }
        tokens.execution?.let { execution = it }
        tokens.lt?.let { lt = it }
    }

    private fun extractLoginError(html: String): String = PortalCasHtmlParser.extractLoginError(html)

    private fun isMultiFactorUrl(url: String): Boolean = PortalCasHtmlParser.isMultiFactorUrl(url)

    private fun captureMultiFactorContext(challengeUrl: String, html: String) {
        val ctx = PortalCasHtmlParser.parseMultiFactorContext(challengeUrl, html) ?: return
        mfaUserId = ctx.userId
        mfaReAuthType = ctx.reAuthType
        mfaChallengeUrl = ctx.challengeUrl
        mfaService = ctx.service
        AppLog.i(
            BINDER_LOG_TAG,
            "mfa context type=$mfaReAuthType userPresent=${mfaUserId != null} servicePresent=${mfaService.isNotBlank()} challenge=${challengeUrl.substringBefore('?')}",
        )
    }

    private fun extractReAuthType(html: String): String = PortalCasHtmlParser.extractReAuthType(html)

    private fun authCodeTypeNameOf(reAuthType: String): String = PortalCasHtmlParser.authCodeTypeNameOf(reAuthType)
}
