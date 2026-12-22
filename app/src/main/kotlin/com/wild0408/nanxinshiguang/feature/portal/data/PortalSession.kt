package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private const val ASSERTION_PATH = "/authserver/startAssertion"
private const val CASTGC_COOKIE_NAME = "CASTGC"
private const val CAS_RATE_LIMIT_COOLDOWN_MS = 15 * 60 * 1000L
private const val PORTAL_QR_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private val CAS_RATE_LIMIT_KEYWORDS = listOf(
    "登录频繁",
    "操作频繁",
    "访问频繁",
    "次数过多",
    "账号已被锁定",
)

internal fun isCasRateLimitedResponse(status: Int, body: String): Boolean {
    if (status == 429) return true
    if (body.isBlank()) return false
    return CAS_RATE_LIMIT_KEYWORDS.any { keyword -> body.contains(keyword) }
}

internal class AndroidPortalSession(
    private val repository: PortalCredentialRepository,
    private val castgcStore: PortalCastgcStore? = null,
) : PortalSession {

    private val loginMutex = Mutex()
    private val transport = PortalHttpTransport()
    private val academicFetcher = PortalAcademicFetcher(
        repository = repository,
        transport = transport,
        authenticate = ::login,
    )

    private object InLoginMutexContext : AbstractCoroutineContextElement(Key) {
        object Key : CoroutineContext.Key<InLoginMutexContext>
    }

    var campusVpnGatewayProvider: (() -> CampusVpnGateway?)?
        get() = transport.campusVpnGatewayProvider
        set(value) {
            transport.campusVpnGatewayProvider = value
        }

    var campusNetworkDetectorProvider: (() -> CampusNetworkDetector?)?
        get() = transport.campusNetworkDetectorProvider
        set(value) {
            transport.campusNetworkDetectorProvider = value
        }

    /**
     * 多因素校验上下文：命中 `/authserver/reAuthCheck/` 后填充，
     * 供 [sendMultiFactorCode] / [submitMultiFactorCode] 使用。
     */
    private data class MultiFactorContext(
        val challengeUrl: String,
        val userId: String,
        val reAuthType: String,
        val authCodeTypeName: String,
        val service: String,
    )

    private var multiFactorContext: MultiFactorContext? = null

    override fun cookieSnapshot(): Map<String, String> = transport.cookieSnapshot()

    override suspend fun verifyCredential(service: PortalService): PortalLoginResult = login(service, force = true)

    override suspend fun ensureLoggedIn(service: PortalService): PortalLoginResult = login(service, force = false)

    override suspend fun fetchUserProfile(force: Boolean): PortalProfileResult =
        withContext(Dispatchers.IO) {
            val login = if (force) {
                verifyCredential(PortalService.IPORTAL)
            } else {
                ensureLoggedIn(PortalService.IPORTAL)
            }
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.NetworkError -> PortalProfileResult.NetworkError(login.message)
                    is PortalLoginResult.CredentialInvalid -> PortalProfileResult.NotLoggedIn(login.message)
                    is PortalLoginResult.LoginError -> PortalProfileResult.Error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> PortalProfileResult.NotLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                val response = transport.follow(
                    PortalHttpRequest.getJson(
                        "https://i.nuist.edu.cn/getLoginUserAndGuest?_t=${kotlin.random.Random.nextDouble()}",
                    ),
                )
                if (response.status == 401 || response.status == 403 ||
                    response.url.contains("/login", ignoreCase = true)
                ) {
                    if (!force) return@withContext fetchUserProfile(force = true)
                    return@withContext PortalProfileResult.NotLoggedIn("信息门户登录状态已失效，请重新绑定")
                }
                if (response.status >= 400) {
                    return@withContext PortalProfileResult.Error("信息门户返回 HTTP ${response.status}")
                }
                // 参考项目将“返回 HTML”视为未登录/会话未建立，而不是直接尝试
                // JSON 解析。门户在缺少 Accept: application/json 时会返回首页 HTML。
                if (response.body.trimStart().startsWith("<!doctype", ignoreCase = true) ||
                    response.body.trimStart().startsWith("<html", ignoreCase = true)
                ) {
                    if (!force) return@withContext fetchUserProfile(force = true)
                    return@withContext PortalProfileResult.NotLoggedIn("信息门户未返回身份 JSON，请重新登录后重试")
                }
                val body = portalJson.parseToJsonElement(response.body).jsonObject
                val data = body["data"]?.jsonObject
                val studentId = data.stringValue("userAccount")
                if (studentId.isBlank()) {
                    if (!force) return@withContext fetchUserProfile(force = true)
                    return@withContext PortalProfileResult.NotLoggedIn("信息门户未返回当前登录人信息")
                }
                val category = data.stringValue("categoryName")
                val departmentPath = data.stringValue("deptName")
                val path = departmentPath
                    .removePrefix(category)
                    .split('/')
                    .map(String::trim)
                    .filter(String::isNotBlank)
                val department = path.dropLast(1).joinToString(" · ").ifBlank {
                    path.firstOrNull().orEmpty()
                }
                val className = if (path.size > 1) path.last() else ""
                PortalProfileResult.Success(
                    PortalUserProfile(
                        name = data.stringValue("userName"),
                        studentId = studentId,
                        categoryName = category,
                        departmentName = department,
                        className = className,
                        fetchedAt = kotlin.time.Clock.System.now().toEpochMilliseconds(),
                    ),
                )
            } catch (e: IOException) {
                AppLog.w(PORTAL_LOG_TAG, "profile network error: ${e::class.simpleName}")
                PortalProfileResult.NetworkError("无法读取信息门户身份信息，请检查网络")
            } catch (e: Exception) {
                AppLog.e(PORTAL_LOG_TAG, "profile request failed: ${e::class.simpleName}", e)
                PortalProfileResult.Error("信息门户身份信息读取失败")
            }
        }

    override suspend fun fetchAcademicSummary(): AcademicSummaryResult =
        academicFetcher.fetchAcademicSummary()

    override suspend fun fetchGrades(): GradeQueryResult =
        academicFetcher.fetchGrades()

    override suspend fun fetchLaborScore(): LaborScoreResult =
        academicFetcher.fetchLaborScore()

    override suspend fun fetchCurrentCourseSchedule(): CourseScheduleResult =
        academicFetcher.fetchCurrentCourseSchedule()

    override suspend fun fetchExamSchedule(): ExamScheduleResult =
        academicFetcher.fetchExamSchedule()

    override suspend fun fetchFreeClassroomBuildings(): FreeClassroomBuildingsResult =
        academicFetcher.fetchFreeClassroomBuildings()

    override suspend fun fetchFreeClassrooms(dateKey: String, building: CampusBuilding): FreeClassroomQueryResult =
        academicFetcher.fetchFreeClassrooms(dateKey, building)

    override suspend fun fetchInnovationCredit(): InnovationCreditResult =
        academicFetcher.fetchInnovationCredit()

    override suspend fun fetchLibraryLoans(page: Int): LibraryLoansResult =
        academicFetcher.fetchLibraryLoans(page)

    override suspend fun authorizePortalQr(qrUrl: String): PortalQrScanResult = withContext(Dispatchers.IO) {
        val uuid = PortalQrHelper.extractNuistQrUuid(qrUrl)
            ?: return@withContext PortalQrScanResult.Error("请扫描南信大统一身份认证电脑端的登录二维码")
        val serviceUrl = PortalQrHelper.buildQrLoginServiceUrl(uuid)

        when (val loginRes = login(PortalService.AUTH_SERVER, force = true)) {
            is PortalLoginResult.Success -> {
                // authserver 的 qrCodeLogin.do 对桌面 Firefox UA 会直接返回 500，
                // 必须使用移动端 WebView UA 才能拿到确认页。
                val landed = transport.follow(
                    PortalHttpRequest(
                        method = "GET",
                        url = serviceUrl,
                        accept = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                        upgradeInsecureRequests = true,
                        extraHeaders = mapOf("User-Agent" to PORTAL_QR_USER_AGENT),
                    ),
                )
                AppLog.d(
                    PORTAL_LOG_TAG,
                    "qr login landed path=${landed.url.substringBefore('?')} status=${landed.status} hasConfirm=${landed.body.contains("qrCodeConfirm", ignoreCase = true)}",
                )
                if (landed.status >= 400) {
                    val visible = Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
                        .replace(landed.body, " ")
                        .replace(Regex("<[^>]+>"), " ")
                        .replace(Regex("\\s+"), " ")
                        .replace(Regex("[A-Za-z0-9_%+.-]{24,}"), "<token>")
                        .trim()
                    AppLog.w(
                        PORTAL_LOG_TAG,
                        "qr login error page visible=${visible.take(200)}",
                    )
                    return@withContext PortalQrScanResult.Error("扫码确认页加载失败（HTTP ${landed.status}）")
                }
                if (landed.url.contains(PORTAL_LOGIN_PATH, ignoreCase = true)) {
                    return@withContext PortalQrScanResult.NotLoggedIn("统一身份认证会话未建立，请刷新电脑端二维码后重试")
                }
                val confirmSpec = PortalQrHelper.parseQrConfirmSpec(landed.url, landed.body, uuid)
                    ?: PortalQrHelper.buildQrConfirmSpec()
                AppLog.d(
                    PORTAL_LOG_TAG,
                    "qr confirm spec action=${confirmSpec.actionUrl.substringBefore('?')} method=${confirmSpec.method} fields=${confirmSpec.fields.entries.joinToString(",") { "${it.key}:${it.value.length}" }}",
                )
                PortalQrScanResult.ReadyToConfirm(
                    uuid = uuid,
                    landedUrl = landed.url,
                    landedHtml = landed.body,
                    confirmSpec = confirmSpec,
                )
            }
            is PortalLoginResult.CredentialInvalid -> PortalQrScanResult.NotLoggedIn(loginRes.message)
            is PortalLoginResult.NetworkError -> PortalQrScanResult.NetworkError(loginRes.message)
            is PortalLoginResult.LoginError -> PortalQrScanResult.Error(loginRes.message)
            is PortalLoginResult.MultiFactorRequired -> PortalQrScanResult.NotLoggedIn("新设备登录需要短信验证")
        }
    }

    override suspend fun confirmPortalQr(spec: PortalQrConfirmSpec, referer: String): PortalQrConfirmResult =
        withContext(Dispatchers.IO) {
            try {
                val actionUri = runCatching { URI(spec.actionUrl) }.getOrNull()
                if (actionUri?.scheme?.equals("https", ignoreCase = true) != true ||
                    actionUri.host?.lowercase() != "authserver.nuist.edu.cn"
                ) {
                    return@withContext PortalQrConfirmResult.Error("确认地址非法")
                }
                val isGet = spec.method.equals("GET", ignoreCase = true)
                val request = if (isGet) {
                    val query = spec.fields.entries.joinToString("&") { (k, v) ->
                        "${URLEncoder.encode(k, StandardCharsets.UTF_8.name())}=${URLEncoder.encode(v, StandardCharsets.UTF_8.name())}"
                    }
                    val targetUrl = if (query.isEmpty()) {
                        spec.actionUrl
                    } else {
                        val sep = if (spec.actionUrl.contains('?')) "&" else "?"
                        "${spec.actionUrl}$sep$query"
                    }
                    PortalHttpRequest(
                        method = "GET",
                        url = targetUrl,
                        referer = referer,
                        accept = "application/json, text/javascript, */*; q=0.01",
                        requestedWith = true,
                        extraHeaders = mapOf("User-Agent" to PORTAL_QR_USER_AGENT),
                    )
                } else {
                    PortalHttpRequest.postForm(spec.actionUrl, spec.fields, referer = referer).copy(
                        extraHeaders = mapOf("User-Agent" to PORTAL_QR_USER_AGENT),
                    )
                }
                val resp = transport.follow(request)
                val res = parsePortalJsonObject(resp.body)?.get("res")?.jsonPrimitive?.contentOrNull
                if (resp.status in 200..299 && res == "1") {
                    PortalQrConfirmResult.Success("已确认电脑端登录")
                } else if (resp.url.contains(PORTAL_LOGIN_PATH, ignoreCase = true)) {
                    PortalQrConfirmResult.Error("电脑端登录会话已失效，请刷新二维码后重试")
                } else {
                    AppLog.d(PORTAL_LOG_TAG, "qr confirm status=${resp.status} res=${res ?: "-"}")
                    PortalQrConfirmResult.Error("确认登录失败（${res?.let { "res=$it" } ?: "HTTP ${resp.status}"}）")
                }
            } catch (e: IOException) {
                PortalQrConfirmResult.Error("网络连接异常，请重试")
            } catch (e: Exception) {
                AppLog.e(PORTAL_LOG_TAG, "confirmPortalQr failed", e)
                PortalQrConfirmResult.Error("确认登录失败，请重试")
            }
        }

    override suspend fun sendMultiFactorCode(): PortalMultiFactorResult = withContext(Dispatchers.IO) {
        val ctx = multiFactorContext
            ?: return@withContext PortalMultiFactorResult.Error("当前不在多因素校验流程中，请重新登录")
        try {
            val resp = transport.request(
                PortalHttpRequest.postForm(
                    url = "$PORTAL_AUTH_SERVER/authserver/dynamicCode/getDynamicCodeByReauth.do",
                    form = mapOf(
                        "userName" to ctx.userId,
                        "authCodeTypeName" to ctx.authCodeTypeName,
                    ),
                    referer = ctx.challengeUrl,
                    origin = PORTAL_AUTH_SERVER,
                ),
            )
            val obj = parsePortalJsonObject(resp.body)
                ?: return@withContext PortalMultiFactorResult.Error("验证码发送失败：返回内容异常")
            if (obj["res"]?.jsonPrimitive?.contentOrNull != "success") {
                val message = obj["returnMessage"]?.jsonPrimitive?.contentOrNull
                    ?: obj["message"]?.jsonPrimitive?.contentOrNull
                    ?: "验证码发送失败，请稍后重试"
                return@withContext PortalMultiFactorResult.Rejected(message)
            }
            val mobile = obj["mobile"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val cooldown = obj["codeTime"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 120
            val text = obj["returnMessage"]?.jsonPrimitive?.contentOrNull ?: "验证码已发送"
            PortalMultiFactorResult.CodeSent(
                maskedMobile = mobile,
                cooldownSeconds = cooldown,
                message = text,
            )
        } catch (e: IOException) {
            AppLog.w(PORTAL_LOG_TAG, "sendMultiFactorCode network error", e)
            PortalMultiFactorResult.NetworkError("网络连接异常，请检查网络后重试")
        } catch (e: Exception) {
            AppLog.e(PORTAL_LOG_TAG, "sendMultiFactorCode failed", e)
            PortalMultiFactorResult.Error("验证码发送失败，请重试")
        }
    }

    override suspend fun submitMultiFactorCode(
        code: String,
        trustDevice: Boolean,
    ): PortalMultiFactorResult = withContext(Dispatchers.IO) {
        val ctx = multiFactorContext
            ?: return@withContext PortalMultiFactorResult.Error("当前不在多因素校验流程中，请重新登录")
        if (code.isBlank()) {
            return@withContext PortalMultiFactorResult.Rejected("请输入短信验证码")
        }
        try {
            val resp = transport.request(
                PortalHttpRequest.postForm(
                    url = "$PORTAL_AUTH_SERVER/authserver/reAuthCheck/reAuthSubmit.do",
                    form = mapOf(
                        "isMultifactor" to "true",
                        "reAuthType" to ctx.reAuthType,
                        "userName" to ctx.userId,
                        "dynamicCode" to code.trim(),
                        "password" to "",
                        "uuid" to "",
                        "answer1" to "",
                        "answer2" to "",
                        "otpCode" to "",
                        "skipTmpReAuth" to trustDevice.toString(),
                    ),
                    referer = ctx.challengeUrl,
                    origin = PORTAL_AUTH_SERVER,
                ),
            )
            val obj = parsePortalJsonObject(resp.body)
                ?: return@withContext PortalMultiFactorResult.Error("校验失败：返回内容异常")
            val resultCode = obj["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (resultCode == "reAuth_success") {
                // 校验通过：CASTGC 已下发，清空上下文避免重复提交
                val service = ctx.service
                multiFactorContext = null
                // 带着 service 重走一次 login，换取该服务的 ST；失败也不阻断，
                // 调用方会在后续业务请求中按未登录处理。
                runCatching {
                    if (service.isNotBlank()) {
                        transport.follow(
                            PortalHttpRequest.get(
                                "$PORTAL_AUTH_SERVER$PORTAL_LOGIN_PATH?service=${encodeService(service)}",
                            ),
                            stopAtTicket = false,
                        )
                    }
                }
                persistCastgcIfPresent(ctx.userId)
                PortalMultiFactorResult.Verified(
                    obj["msg"]?.jsonPrimitive?.contentOrNull ?: "验证通过",
                )
            } else {
                PortalMultiFactorResult.Rejected(
                    obj["msg"]?.jsonPrimitive?.contentOrNull ?: "验证码错误，请重新输入",
                )
            }
        } catch (e: IOException) {
            AppLog.w(PORTAL_LOG_TAG, "submitMultiFactorCode network error", e)
            PortalMultiFactorResult.NetworkError("网络连接异常，请检查网络后重试")
        } catch (e: Exception) {
            AppLog.e(PORTAL_LOG_TAG, "submitMultiFactorCode failed", e)
            PortalMultiFactorResult.Error("校验失败，请重试")
        }
    }

    override suspend fun clear(includeWebView: Boolean) {
        transport.clearCookies(includeWebView)
        multiFactorContext = null
        castgcStore?.clearAll()
    }

    private suspend fun ensureBrowserFingerprint() {
        if (transport.hasCookieIgnoreCase(PortalDeviceFingerprint.COOKIE_NAME)) return
        runCatching {
            val bfp = PortalDeviceFingerprint.compute()
            val url = "${PortalDeviceFingerprint.BFP_INFO_URL}?bfp=$bfp&_=${System.currentTimeMillis()}"
            transport.request(PortalHttpRequest.get(url, referer = "$PORTAL_AUTH_SERVER$PORTAL_LOGIN_PATH"))
            if (!transport.hasCookieIgnoreCase(PortalDeviceFingerprint.COOKIE_NAME)) {
                transport.setCookie(PortalDeviceFingerprint.COOKIE_NAME, bfp)
            }
        }.onFailure { e ->
            AppLog.w(PORTAL_LOG_TAG, "ensureBrowserFingerprint failed: ${e.message}")
        }
    }

    private suspend fun login(service: PortalService, force: Boolean): PortalLoginResult =
        withContext(Dispatchers.IO) {
            if (coroutineContext[InLoginMutexContext.Key] != null) {
                loginLocked(service, force)
            } else {
                loginMutex.withLock {
                    withContext(InLoginMutexContext) {
                        loginLocked(service, force)
                    }
                }
            }
        }

    private suspend fun loginLocked(service: PortalService, force: Boolean): PortalLoginResult {
        val bundle = (repository.state.value as? PortalBindingState.Bound)?.bundle
            ?: return PortalLoginResult.CredentialInvalid("尚未绑定统一门户")
        return try {
            if (force) {
                transport.clearCookies()
                castgcStore?.clearCastgc()
            }
            transport.importPersistentCookiesFromWebView()
            ensureBrowserFingerprint()
            var restoredCastgc: String? = null
            if (!force && transport.getCookie(CASTGC_COOKIE_NAME).isNullOrBlank()) {
                val persisted = castgcStore?.loadValidCastgc(bundle.userId)
                if (!persisted.isNullOrBlank()) {
                    transport.setCookie(CASTGC_COOKIE_NAME, persisted)
                    restoredCastgc = persisted
                    AppLog.d(PORTAL_LOG_TAG, "restored persisted CASTGC for ${service.name}")
                }
            }
            val loginUrl = "$PORTAL_AUTH_SERVER$PORTAL_LOGIN_PATH?service=${encodeService(service.landingUrl)}"
            val stopAtBookingTicket = service == PortalService.BOOKING
            val stopAtIcardJwt = service == PortalService.ICARD
            val stopAtVpnCookie = service == PortalService.VPN_CONTROLLER
            val loginPage = transport.follow(
                PortalHttpRequest.get(loginUrl),
                stopAtTicket = stopAtBookingTicket,
                stopAtIcardJwt = stopAtIcardJwt,
                stopAtVpnCookie = stopAtVpnCookie,
            )
            AppLog.d(PORTAL_LOG_TAG, "login page status=${loginPage.status} redirected=${!loginPage.url.contains(PORTAL_LOGIN_PATH)}")
            if (loginPage.status >= 400) {
                if (isCasRateLimitedResponse(loginPage.status, loginPage.body)) {
                    return recordRateLimitAndFail()
                }
                return PortalLoginResult.LoginError("统一门户认证页返回 HTTP ${loginPage.status}")
            }
            if (!loginPage.url.contains(PORTAL_LOGIN_PATH)) {
                persistCastgcIfPresent(bundle.userId, skipIfUnchangedFrom = restoredCastgc)
                return PortalLoginResult.Success(loginPage.url)
            }

            if (restoredCastgc != null) {
                transport.removeCookie(CASTGC_COOKIE_NAME)
                castgcStore?.clearCastgc()
            }

            val now = System.currentTimeMillis()
            val rateLimitUntil = castgcStore?.readRateLimitUntilMs() ?: 0L
            if (!force && now < rateLimitUntil) {
                val remainMinutes = ((rateLimitUntil - now) / 60_000L).coerceAtLeast(1L)
                AppLog.w(PORTAL_LOG_TAG, "CAS rate-limit circuit breaker active (${remainMinutes}m remaining)")
                return PortalLoginResult.LoginError(
                    "门户登录频繁，已自动暂停静默认证，请约 ${remainMinutes} 分钟后再试",
                )
            }

            val execution = Regex("name=[\\\"']execution[\\\"'][^>]*value=[\\\"']([^\\\"']+)", RegexOption.IGNORE_CASE)
                .find(loginPage.body)?.groupValues?.getOrNull(1)?.let(::unescapeHtml) ?: "e1s1"

            val assertion = requestAssertion(bundle, loginUrl)
            val request = assertion["result"]?.jsonObject?.get("request")?.jsonObject
                ?: assertion["datas"]?.jsonObject?.get("request")?.jsonObject
                ?: return classifyCredential(assertion)
            val requestId = request["requestId"]?.jsonPrimitive?.content
                ?.takeIf { it.isNotBlank() }
                ?: return classifyCredential(assertion)
            val credential = makeAssertion(bundle, request)
            val form = linkedMapOf(
                "_eventId" to "submit",
                "username" to bundle.userId,
                "responseJson" to buildJsonObject {
                    put("requestId", requestId)
                    put("credential", credential)
                    put("sessionToken", JsonNull)
                }.toString(),
                "cllt" to "fidoLogin",
                "dllt" to "generalLogin",
                "lt" to "",
                "execution" to execution,
            )
            val submitted = transport.request(PortalHttpRequest.postForm(loginUrl, form, loginUrl))
            if (submitted.status !in 300..399) {
                if (isCasRateLimitedResponse(submitted.status, submitted.body)) {
                    return recordRateLimitAndFail()
                }
                return if (submitted.status == 401 || submitted.status == 403) {
                    PortalLoginResult.CredentialInvalid("统一门户拒绝了通行密钥，请重新绑定")
                } else {
                    PortalLoginResult.LoginError("登录未返回重定向（HTTP ${submitted.status}）")
                }
            }
            val location = submitted.headers["location"]
                ?: return PortalLoginResult.LoginError("登录重定向缺少 Location")
            val redirectUrl = URI(loginUrl).resolve(location).toString()
            if (isMultiFactorUrl(redirectUrl)) {
                return enterMultiFactor(
                    challengeUrl = redirectUrl,
                    service = service.landingUrl,
                )
            }
            if (service == PortalService.AUTH_SERVER) {
                // 测试登录只需要确认 CAS 接受了断言；不再访问一个可能
                // 暂停或仅校内可达的业务站点，避免把网络问题误报成凭据失效。
                persistCastgcIfPresent(bundle.userId)
                return PortalLoginResult.Success(redirectUrl)
            }
            if (stopAtBookingTicket && (transport.containsTicket(redirectUrl) || redirectUrl.startsWith("http://", ignoreCase = true))) {
                // 场馆预约站点仅支持 HTTP：拿到一次性 CAS ticket 后立刻交回 Ktor CIO 客户端，
                // 绝不经由 HttpURLConnection 访问明文 URL，以免触发全局 NetworkSecurityPolicy。
                persistCastgcIfPresent(bundle.userId)
                return PortalLoginResult.Success(redirectUrl)
            }
            val landed = transport.follow(
                PortalHttpRequest.get(redirectUrl),
                stopAtTicket = service == PortalService.ICARD || stopAtBookingTicket,
                stopAtVpnCookie = stopAtVpnCookie,
            )
            if (isMultiFactorUrl(landed.url)) {
                return enterMultiFactor(
                    challengeUrl = landed.url,
                    service = service.landingUrl,
                )
            }
            if (landed.url.contains(PORTAL_LOGIN_PATH)) {
                PortalLoginResult.LoginError("登录后又跳回认证页，请检查服务地址")
            } else {
                persistCastgcIfPresent(bundle.userId)
                PortalLoginResult.Success(landed.url)
            }
        } catch (e: CasRateLimitException) {
            AppLog.w(PORTAL_LOG_TAG, "CAS rate-limited during login: ${e.message}")
            recordRateLimitAndFail()
        } catch (e: CredentialException) {
            AppLog.w(PORTAL_LOG_TAG, "credential rejected: ${e.message}")
            PortalLoginResult.CredentialInvalid(e.message ?: "通行密钥已失效")
        } catch (e: IOException) {
            AppLog.w(PORTAL_LOG_TAG, "network error: ${e::class.simpleName}: ${e.message}")
            PortalLoginResult.NetworkError("无法连接统一门户，请检查网络")
        } catch (e: Exception) {
            AppLog.e(PORTAL_LOG_TAG, "portal login failed: ${e::class.simpleName}: ${e.message}", e)
            PortalLoginResult.LoginError(e.message ?: "统一门户登录失败（${e::class.simpleName ?: "未知错误"}）")
        }
    }

    private suspend fun persistCastgcIfPresent(
        userId: String,
        skipIfUnchangedFrom: String? = null,
    ) {
        val castgc = transport.getCookie(CASTGC_COOKIE_NAME)?.takeIf { it.isNotBlank() } ?: return
        if (skipIfUnchangedFrom != null && castgc == skipIfUnchangedFrom) return
        castgcStore?.saveCastgc(userId = userId, castgc = castgc)
    }

    private suspend fun recordRateLimitAndFail(): PortalLoginResult.LoginError {
        val untilMs = System.currentTimeMillis() + CAS_RATE_LIMIT_COOLDOWN_MS
        castgcStore?.saveRateLimitUntilMs(untilMs)
        return PortalLoginResult.LoginError("当前账号登录频繁，已自动暂停自动认证 15 分钟，请稍后再试")
    }

    private suspend fun requestAssertion(bundle: PortalPasskeyBundle, loginUrl: String): JsonObject {
        val response = transport.request(
            PortalHttpRequest.postJson(
                "$PORTAL_AUTH_SERVER$ASSERTION_PATH",
                "{\"userId\":${portalJsonString(bundle.userId)},\"id\":${portalJsonString(bundle.anonBiometricsId)}}",
                loginUrl,
            ),
        )
        if (isCasRateLimitedResponse(response.status, response.body)) {
            throw CasRateLimitException("门户断言请求触发频控（HTTP ${response.status}）")
        }
        if (response.status >= 400) {
            throw CredentialException("门户断言请求失败（HTTP ${response.status}）")
        }
        val body = portalJson.parseToJsonElement(response.body).jsonObject
        AppLog.d(
            PORTAL_LOG_TAG,
            "startAssertion status=${response.status} hasResult=${body["result"] != null} hasDatas=${body["datas"] != null} hasMessage=${body["message"] != null}",
        )
        if (body["success"]?.jsonPrimitive?.content == "false") {
            val message = body["message"]?.jsonPrimitive?.content ?: "门户拒绝了凭据"
            if (isCasRateLimitedResponse(response.status, message)) {
                throw CasRateLimitException(message)
            }
            throw CredentialException(message)
        }
        return body
    }

    private fun makeAssertion(bundle: PortalPasskeyBundle, request: JsonObject): JsonObject {
        val options = request["publicKeyCredentialRequestOptions"]?.jsonObject
            ?: throw CredentialException("门户未返回有效的断言参数")
        val challenge = options["challenge"]?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() }
            ?: throw CredentialException("门户未返回 challenge")
        val rpId = options["rpId"]?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() }
            ?: bundle.rpId.takeIf { it.isNotBlank() }
            ?: throw CredentialException("门户未返回 rpId")
        val allowed = options["allowCredentials"]?.jsonArray
        // WebAuthn 允许服务端省略 allowCredentials 或返回空列表，空列表表示
        // “不限制凭据”，不能把它误判成本机凭据已失效。
        if (allowed != null && allowed.isNotEmpty() &&
            allowed.none { it.jsonObject["id"]?.jsonPrimitive?.content == bundle.credentialId }
        ) {
            throw CredentialException("本机凭据不在服务端可用列表中")
        }
        val clientData = "{\"type\":\"webauthn.get\",\"challenge\":${portalJsonString(challenge)},\"origin\":${portalJsonString(PORTAL_ORIGIN)},\"crossOrigin\":false}"
        val authData = sha256(rpId.toByteArray(StandardCharsets.UTF_8)) + byteArrayOf(0x05, 0, 0, 0, 0)
        val signature = sign(bundle.privateKeyPkcs8Pem, authData + sha256(clientData.toByteArray(StandardCharsets.UTF_8)))
        return buildJsonObject {
            put("type", "public-key")
            put("id", bundle.credentialId)
            putJsonObject("response") {
                put("authenticatorData", base64Url(authData))
                put("clientDataJSON", base64Url(clientData.toByteArray(StandardCharsets.UTF_8)))
                put("signature", base64Url(signature))
            }
            putJsonObject("clientExtensionResults") {
                put("appid", false)
            }
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun sign(pem: String, data: ByteArray): ByteArray {
        val encoded = pem.replace(Regex("-----BEGIN [^-]+-----|-----END [^-]+-----|\\s"), "")
        val decoded = Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(encoded)
        val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(decoded))
        return Signature.getInstance("SHA256withECDSA").apply {
            initSign(key)
            update(data)
        }.sign()
    }

    /** 是否落在了 CAS 多因素校验流程（新设备/异常地点登录）。 */
    private fun isMultiFactorUrl(url: String): Boolean =
        url.contains("/authserver/reAuthCheck/", ignoreCase = true) ||
            url.contains("isMultifactor=true", ignoreCase = true)

    /**
     * 进入多因素校验：拉取挑战页解析 `reAuthUserId` / `reAuthType`，缓存上下文。
     *
     * 失败时降级为普通 [PortalLoginResult.LoginError]，不吞掉原始跳转地址。
     */
    private suspend fun enterMultiFactor(challengeUrl: String, service: String): PortalLoginResult {
        val page = runCatching { transport.follow(PortalHttpRequest.get(challengeUrl)) }.getOrNull()
            ?: return PortalLoginResult.MultiFactorRequired(challengeUrl)
        val html = page.body
        val userId = Regex(""""reAuthUserId"\s*:\s*"([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
        val reAuthType = Regex(""""reAuthType"\s*:\s*"([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?: "3"
        if (userId == null) {
            // 解析不到用户标识时仍然把地址交回上层，允许其走人工兜底。
            return PortalLoginResult.MultiFactorRequired(challengeUrl)
        }
        multiFactorContext = MultiFactorContext(
            challengeUrl = challengeUrl,
            userId = userId,
            reAuthType = reAuthType,
            authCodeTypeName = authCodeTypeNameOf(reAuthType),
            service = service,
        )
        return PortalLoginResult.MultiFactorRequired(challengeUrl)
    }

    /** `reAuthType` → 短信发送接口的 `authCodeTypeName` 映射（取自 reAuth.js）。 */
    private fun authCodeTypeNameOf(reAuthType: String): String = when (reAuthType) {
        "4" -> "reAuthWChatDynamicCodeType"
        "5" -> "reAuthCpdailyDynamicCodeType"
        "11" -> "reAuthEmailDynamicCodeType"
        "12" -> "reAuthDingTalkDynamicCodeType"
        "13" -> "reAuthWeLinkDynamicCodeType"
        "15" -> "reAuthWeChatServiceDynamicCodeType"
        else -> "reAuthDynamicCodeType"
    }

    private fun classifyCredential(body: JsonObject): Nothing {
        val message = body["message"]?.jsonPrimitive?.content
        throw CredentialException(message ?: "服务器未返回断言参数")
    }

    private fun JsonObject?.stringValue(key: String): String =
        this?.get(key)?.jsonPrimitive?.content?.trim().orEmpty()

    private class CredentialException(message: String) : IOException(message)
    private class CasRateLimitException(message: String) : IOException(message)

    private fun sha256(value: ByteArray) = MessageDigest.getInstance("SHA-256").digest(value)
    @OptIn(ExperimentalEncodingApi::class)
    private fun base64Url(value: ByteArray) =
        Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(value)
    private fun encodeService(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("%3A", ":").replace("%2F", "/")
    private fun unescapeHtml(value: String) = value.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x2F;", "/")
}
