package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.vpn.PortalLoginHeld
import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.security.sha256
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleParser
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.GradeParseResult
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.parseAcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.parseEmapGradeRecordsResult
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
import com.wild0408.nanxinshiguang.feature.schedule.data.defaultNuistTimeSlots
import com.wild0408.nanxinshiguang.feature.classroom.data.*
import com.wild0408.nanxinshiguang.feature.grade.data.*
import com.wild0408.nanxinshiguang.feature.library.data.LibraryParser
import io.ktor.http.Url
import io.ktor.http.decodeURLQueryComponent
import io.ktor.client.HttpClient
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.encodeURLParameter
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okio.Path
import kotlin.random.Random

private const val KTOR_SESSION_TAG = "KtorPortalSession"
private const val KTOR_SESSION_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:155.0) Gecko/20100101 Firefox/155.0"
private const val KTOR_ASSERTION_PATH = "/authserver/startAssertion"
private const val KTOR_CASTGC_COOKIE = "CASTGC"
private const val KTOR_RATE_LIMIT_COOLDOWN_MS = 15 * 60 * 1000L
private const val KTOR_QR_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
private const val KTOR_JWXT_BASE = "https://jwxt.nuist.edu.cn"
private const val KTOR_WDKB_INDEX_URL = "$KTOR_JWXT_BASE/jwapp/sys/wdkb/*default/index.do?EMAP_LANG=zh"
private const val KTOR_WDKB_MODULE_BASE = "$KTOR_JWXT_BASE/jwapp/sys/wdkb/modules"
private const val KTOR_CJCX_INDEX_URL = "$KTOR_JWXT_BASE/jwapp/sys/cjcx/*default/index.do?EMAP_LANG=zh"
private const val KTOR_CJCX_QUERY_URL = "$KTOR_JWXT_BASE/jwapp/sys/cjcx/modules/cjcx/xscjcx.do"
private const val KTOR_EXAM_INDEX_URL = "$KTOR_JWXT_BASE/jwapp/sys/studentWdksapApp/*default/index.do"
private const val KTOR_EXAM_QUERY_URL = "$KTOR_JWXT_BASE/jwapp/sys/studentWdksapApp/WdksapController/cxxsksap.do"

enum class MultiplatformPortalService(val landingUrl: String) {
    ICARD("https://icard.nuist.edu.cn/berserker-auth/cas/callback/wisedu?redirectUrl=https%3A%2F%2Ficard.nuist.edu.cn%2Fplat-pc%2F%3Fname%3DloginTransit"),
    CXYJY("https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin"),
    LABOR("https://Labor.nuist.edu.cn/UnifiedAuth/CASLogin"),
    LIBRARY("https://elib.nuist.edu.cn:443/meta-local/opac/cas/rosetta"),
    BOOKING("http://meeting.nuist.edu.cn/wechat/bookingPortal/portal.html"),
    AUTH_SERVER("https://authserver.nuist.edu.cn/authserver/index"),
    IPORTAL("https://i.nuist.edu.cn/login"),
    JWXT("https://jwxt.nuist.edu.cn/jwapp/sys/emaphome/portal/index.do"),
    VPN_CONTROLLER("https://client.vpn.nuist.edu.cn/enlink/api/client/callback/cas"),
}

sealed interface KtorPortalLoginOutcome {
    data class Success(val landingUrl: String) : KtorPortalLoginOutcome
    data class CredentialInvalid(val message: String) : KtorPortalLoginOutcome
    data class MultiFactorRequired(val message: String) : KtorPortalLoginOutcome
    data class NetworkError(val message: String) : KtorPortalLoginOutcome
    data class Error(val message: String) : KtorPortalLoginOutcome
}

data class KtorSyncedSchedule(
    val semesterName: String,
    val semesterStartDateIso: String,
    val totalWeeks: Int,
    val timeSlots: List<ScheduleTimeSlotModel>,
    val courses: List<ScheduleCourseItem>,
)

/**
 * 纯 Ktor 跨平台统一门户 Passkey 免密会话引擎（Desktop / iOS / 鸿蒙通用）：
 * - Passkey `startAssertion` + ES256 签名直登 CAS；
 * - 复用加密持久化 `CASTGC` 与 15 分钟频控熔断；
 * - 支持真实拉取学生身份资料、教务课表、学业概览、成绩单与考试安排。
 */
class KtorPortalSession(
    private val repository: PortalCredentialRepository,
    filesDir: Path? = null,
    secureVault: SecureVault? = null,
    private val castgcStore: PortalCastgcStore? = if (filesDir != null && secureVault != null) {
        PortalCastgcStore(filesDir = filesDir, secureVault = secureVault)
    } else {
        null
    },
    private val dispatchers: AppDispatchers = DefaultAppDispatchers,
    private val vpnRoute: com.wild0408.nanxinshiguang.core.vpn.CampusVpnHttpRoute? = null,
    private val client: HttpClient = HttpClientFactory.createDirectClient(
        connectTimeoutMs = 15_000L,
        requestTimeoutMs = 25_000L,
        socketTimeoutMs = 25_000L,
        followRedirects = false,
    ),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val loginMutex = Mutex()
    private val cookieJar = KtorPortalCookieJar(filesDir = filesDir, secureVault = secureVault, dispatchers = dispatchers)

    private object InLoginMutexContext : AbstractCoroutineContextElement(Key) {
        object Key : CoroutineContext.Key<InLoginMutexContext>
    }

    internal fun cookieHeaderForUrl(url: String): String? = cookieJar.headerForUrl(url)

    internal fun cookieValue(name: String, host: String): String = cookieJar.findValue(name, host)

    private var sessionOwner: String? = null

    suspend fun clear() = loginMutex.withLock {
        sessionOwner = null
        cookieJar.clear()
        castgcStore?.clearAll()
    }

    suspend fun verifyCredential(
        service: MultiplatformPortalService = MultiplatformPortalService.AUTH_SERVER,
    ): KtorPortalLoginOutcome = login(service, force = true)

    suspend fun ensureLoggedIn(
        service: MultiplatformPortalService,
    ): KtorPortalLoginOutcome = login(service, force = false)

    /**
     * 扫描南信大统一身份认证电脑端登录二维码后，用本机通行密钥建立统一身份认证会话，
     * 再携带移动端 WebView UA 打开 `qrCodeLogin.do` 并解析确认入口。
     */
    suspend fun authorizePortalQr(qrUrl: String): KtorPortalQrScanResult = withContext(dispatchers.io) {
        val uuid = KtorPortalQrHelper.extractNuistQrUuid(qrUrl)
            ?: return@withContext KtorPortalQrScanResult.Error("请扫描南信大统一身份认证电脑端的登录二维码")
        val serviceUrl = KtorPortalQrHelper.buildQrLoginServiceUrl(uuid)

        when (val loginRes = login(MultiplatformPortalService.AUTH_SERVER, force = true)) {
            is KtorPortalLoginOutcome.Success -> {
                try {
                    // authserver 的 qrCodeLogin.do 对桌面 Firefox UA 会直接返回 500，
                    // 必须使用移动端 WebView UA 才能拿到确认页（与 Android 宿主一致）。
                    val landed = followGet(
                        url = serviceUrl,
                        accept = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                        service = MultiplatformPortalService.AUTH_SERVER,
                        userAgent = KTOR_QR_USER_AGENT,
                        extraHeaders = mapOf("Upgrade-Insecure-Requests" to "1"),
                    )
                    AppLog.d(
                        KTOR_SESSION_TAG,
                        "qr login landed path=${landed.url.substringBefore('?')} status=${landed.status} hasConfirm=${landed.body.contains("qrCodeConfirm", ignoreCase = true)}",
                    )
                    if (landed.status >= 400) {
                        val visible = Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
                            .replace(landed.body, " ")
                            .replace(Regex("<[^>]+>"), " ")
                            .replace(Regex("\\s+"), " ")
                            .replace(Regex("[A-Za-z0-9_%+.-]{24,}"), "<token>")
                            .trim()
                        AppLog.w(KTOR_SESSION_TAG, "qr login error page visible=${visible.take(200)}")
                        return@withContext KtorPortalQrScanResult.Error("扫码确认页加载失败（HTTP ${landed.status}）")
                    }
                    if (landed.url.contains("/authserver/login", ignoreCase = true)) {
                        return@withContext KtorPortalQrScanResult.NotLoggedIn("统一身份认证会话未建立，请刷新电脑端二维码后重试")
                    }
                    val confirmSpec = KtorPortalQrHelper.parseQrConfirmSpec(landed.url, landed.body, uuid)
                        ?: KtorPortalQrHelper.buildQrConfirmSpec()
                    AppLog.d(
                        KTOR_SESSION_TAG,
                        "qr confirm spec action=${confirmSpec.actionUrl.substringBefore('?')} method=${confirmSpec.method} fields=${confirmSpec.fields.entries.joinToString(",") { "${it.key}:${it.value.length}" }}",
                    )
                    KtorPortalQrScanResult.ReadyToConfirm(
                        uuid = uuid,
                        landedUrl = landed.url,
                        landedHtml = landed.body,
                        confirmSpec = confirmSpec,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLog.w(KTOR_SESSION_TAG, "qr authorize failed: ${e.message}")
                    KtorPortalQrScanResult.NetworkError("无法加载扫码确认页，请检查网络后重试")
                }
            }
            is KtorPortalLoginOutcome.CredentialInvalid -> KtorPortalQrScanResult.NotLoggedIn(loginRes.message)
            is KtorPortalLoginOutcome.NetworkError -> KtorPortalQrScanResult.NetworkError(loginRes.message)
            is KtorPortalLoginOutcome.Error -> KtorPortalQrScanResult.Error(loginRes.message)
            is KtorPortalLoginOutcome.MultiFactorRequired -> KtorPortalQrScanResult.NotLoggedIn("新设备登录需要短信验证")
        }
    }

    /**
     * 提交电脑端登录确认。仅允许访问 `https://authserver.nuist.edu.cn`，并校验返回 JSON `res == "1"`。
     */
    suspend fun confirmPortalQr(
        spec: KtorPortalQrConfirmSpec,
        referer: String,
    ): KtorPortalQrConfirmResult = withContext(dispatchers.io) {
        try {
            val actionUri = runCatching { Url(spec.actionUrl) }.getOrNull()
            if (actionUri == null ||
                actionUri.protocol.name != "https" ||
                actionUri.host.lowercase() != "authserver.nuist.edu.cn"
            ) {
                return@withContext KtorPortalQrConfirmResult.Error("确认地址非法")
            }
            val isGet = spec.method.equals("GET", ignoreCase = true)
            val initialMethod = if (isGet) HttpMethod.Get else HttpMethod.Post
            val initialUrl = if (isGet) {
                val query = spec.fields.entries.joinToString("&") { (k, v) ->
                    "${k.encodeURLParameter()}=${v.encodeURLParameter()}"
                }
                if (query.isEmpty()) {
                    spec.actionUrl
                } else {
                    val sep = if (spec.actionUrl.contains('?')) "&" else "?"
                    "${spec.actionUrl}$sep$query"
                }
            } else {
                spec.actionUrl
            }
            val initialBody = if (isGet) null else encodeUrlForm(spec.fields)
            val initialContentType = if (isGet) null else ContentType.Application.FormUrlEncoded
            val resp = followQrConfirmRequest(
                initialMethod = initialMethod,
                initialUrl = initialUrl,
                initialBody = initialBody,
                initialContentType = initialContentType,
                referer = referer,
                origin = if (isGet) null else PORTAL_IDS_ORIGIN,
            )
            val res = runCatching {
                json.parseToJsonElement(resp.body).jsonObject["res"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            if (resp.status in 200..299 && res == "1") {
                KtorPortalQrConfirmResult.Success("已确认电脑端登录")
            } else if (resp.url.contains("/authserver/login", ignoreCase = true)) {
                KtorPortalQrConfirmResult.Error("电脑端登录会话已失效，请刷新二维码后重试")
            } else {
                AppLog.d(KTOR_SESSION_TAG, "qr confirm status=${resp.status} res=${res ?: "-"}")
                KtorPortalQrConfirmResult.Error(
                    "确认登录失败（${res?.let { "res=$it" } ?: "HTTP ${resp.status}"}）",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(KTOR_SESSION_TAG, "confirmPortalQr failed: ${e.message}")
            KtorPortalQrConfirmResult.Error("网络连接异常，请重试")
        }
    }

    /**
     * 携带移动端 UA 跟随确认跳转：首跳保留原始 GET/POST，后续 30x 转为 GET，
     * 且仅允许跳转到 authserver.nuist.edu.cn 的 HTTPS 地址。
     */
    private suspend fun followQrConfirmRequest(
        initialMethod: HttpMethod,
        initialUrl: String,
        initialBody: String?,
        initialContentType: ContentType?,
        referer: String,
        origin: String?,
    ): KtorSimpleResponse {
        var method = initialMethod
        var currentUrl = initialUrl
        var currentBody = initialBody
        var currentContentType = initialContentType
        var currentReferer = referer
        var currentOrigin = origin
        val visited = hashSetOf(currentUrl)
        var lastResponse: KtorSimpleResponse? = null
        repeat(10) {
            val response = client.executePortalRequest(
                cookieJar = cookieJar,
                method = method,
                url = currentUrl,
                userAgent = KTOR_QR_USER_AGENT,
                body = currentBody,
                contentTypeHeader = currentContentType,
                referer = currentReferer,
                origin = currentOrigin,
                accept = "application/json, text/javascript, */*; q=0.01",
                xhr = true,
                route = vpnRoute,
            )
            lastResponse = response
            if (response.status !in 300..399) return response
            val location = response.location ?: return response
            val nextUrl = runCatching { resolveRelativeUrl(response.url, location) }.getOrNull() ?: return response
            val parsedNext = runCatching { Url(nextUrl) }.getOrNull() ?: return response
            if (parsedNext.protocol.name != "https" ||
                parsedNext.host.lowercase() != "authserver.nuist.edu.cn"
            ) {
                return response
            }
            if (!visited.add(nextUrl)) return response.copy(url = nextUrl)
            method = HttpMethod.Get
            currentUrl = nextUrl
            currentBody = null
            currentContentType = null
            currentReferer = response.url
            currentOrigin = null
        }
        return lastResponse ?: KtorSimpleResponse(status = 0, url = currentUrl, body = "", location = null)
    }

    private suspend fun landing(service: MultiplatformPortalService): String {
        val outcome = ensureLoggedIn(service)
        if (outcome !is KtorPortalLoginOutcome.Success) error(outcome.messageText())
        return outcome.landingUrl
    }

    suspend fun icardToken(): String {
        val target = landing(MultiplatformPortalService.ICARD)
        check(Url(target).host == "icard.nuist.edu.cn") { "一卡通认证跳转异常" }
        return Url(target).parameters["synjones-auth"]?.takeIf { it.isNotBlank() }
            ?: error("未获得一卡通登录票据")
    }

    suspend fun libraryLoans(page: Int) = runWithRetry(MultiplatformPortalService.LIBRARY) {
        val csrf = cookieJar.findValue("CSRF-TOKEN", "elib.nuist.edu.cn")
        val response = client.executePortalRequest(
            cookieJar, HttpMethod.Get, "https://elib.nuist.edu.cn/meta-local/opac/users/loans?page=$page&pageSize=20",
            KTOR_SESSION_UA, accept = "application/json", extraHeaders = buildMap {
                put("X-Hw-Lang", "zh_CN")
                put("X-Hw-explorer", "m")
                if (csrf.isNotBlank()) put("X-CSRF-TOKEN", csrf.decodeURLQueryComponent())
            },
            route = vpnRoute,
        )
        if (isCasLoginResponse(response)) null
        else LibraryParser.parseLoansPage(response.body) ?: error("图书馆未返回有效借阅信息")
    }.getOrThrow()

    private val roomsIndex = "$KTOR_JWXT_BASE/jwapp/sys/kxjas/*default/index.do?EMAP_LANG=zh"

    private suspend fun roomQuery(name: String, form: Map<String, String>): JsonObject {
        val response = postJwxtForm("$KTOR_JWXT_BASE/jwapp/sys/kxjas/modules/kxjas/$name.do", form, roomsIndex)
        return (parseJsonObj(response.body)?.get("datas") as? JsonObject)?.get(name) as? JsonObject
            ?: error("空教室查询失败，请检查教务登录状态")
    }

    suspend fun buildings() = runWithRetry(MultiplatformPortalService.JWXT) {
        if (isCasLoginResponse(followGet(roomsIndex))) return@runWithRetry null
        val section = roomQuery("jxlcx", mapOf("XXXQDM" to "01", "*order" to "+PX,+JXLDM"))
        FreeClassroomParser.parseBuildings(section["rows"] as? JsonArray).ifEmpty { error("教务未返回教学楼") }
    }.getOrThrow()

    suspend fun freeRooms(date: String, building: CampusBuilding) = runWithRetry(MultiplatformPortalService.JWXT) {
        if (isCasLoginResponse(followGet(roomsIndex))) return@runWithRetry null
        val term = roomQuery("gjrqcxdyxnxq", mapOf("KSRQ" to date, "JSRQ" to date))["rows"]?.jsonArray?.firstOrNull()?.jsonObject?.portalRawText("XQ")
            ?: error("该日期不在校历学期范围内")
        val section = roomQuery("rqzhzcjc", mapOf(
            "RQ" to date, "XN" to term.substringBeforeLast('-'), "XQ" to term.substringAfterLast('-'),
        ))
        val row = section["rows"]?.jsonArray?.firstOrNull()?.jsonObject ?: section
        val week = row.portalRawText("ZC")?.toIntOrNull() ?: error("无周次信息")
        val day = row.portalRawText("XQJ")?.toIntOrNull() ?: error("无星期信息")
        val periods = FreeClassroomParser.parsePeriodGroups(
            roomQuery("cxjcqk", mapOf("XNXQDM" to term))["rows"] as? JsonArray,
        )
        val filter = buildJsonObject {
            put("name", "JXLDM")
            put("caption", "教学楼代码")
            put("builder", "equal")
            put("linkOpt", "AND")
            put("value", building.code)
        }
        val rooms = roomQuery("cxjsqk", mapOf(
            "XNXQDM" to term, "ZC" to week.toString(), "XQ" to day.toString(), "RQ" to date,
            "querySetting" to "[$filter]", "*order" to "+LC,+JASMC", "pageSize" to "1000", "pageNumber" to "1",
        ))
        FreeClassroomDayData(date, term, week, day, periods, building,
            FreeClassroomParser.parseClassrooms(rooms["rows"]?.jsonArray ?: error("无教室数据"), periods.maxOfOrNull { it.end } ?: 11))
    }.getOrThrow()

    suspend fun laborScore() = runWithRetry(MultiplatformPortalService.LABOR) {
        suspend fun page(path: String): String {
            val response = followGet("https://labor.nuist.edu.cn/$path")
            check(response.status == 200 && !response.url.contains("login", true)) { "劳动积分会话失效" }
            return response.body
        }
        parseLaborScore(page("ResultManage/StudentResult"),
            page("Activity/StudentJiFen/Index?pc=%E7%94%9F%E6%B4%BB"),
            page("Activity/StudentJiFen/Index?pc=%E6%9C%8D%E5%8A%A1"),
            page("ResultManage/ZYLDScoreHZ/Index4DefaultGrades"), currentTimeMillis())
    }.getOrThrow()

    suspend fun innovationCredits(): InnovationCreditSnapshot {
        val base = "https://cxcyjy.nuist.edu.cn/pt"
        val page = followGet(landing(MultiplatformPortalService.CXYJY))
        val token = Regex("""name="__RequestVerificationToken"[^>]*value="([^"]+)"""").find(page.body)?.groupValues?.get(1)
        if (!token.isNullOrBlank()) {
            val response = client.executePortalRequest(cookieJar, HttpMethod.Post,
                "$base/HomePage/UnifiedAuthenticationLogin", KTOR_SESSION_UA,
                encodeUrlForm(mapOf("__RequestVerificationToken" to token)), ContentType.Application.FormUrlEncoded,
                referer = page.url, origin = "https://cxcyjy.nuist.edu.cn", xhr = true, route = vpnRoute)
            val next = parseJsonObj(response.body)?.get("Data") as? JsonObject
            next?.portalRawText("RedirectUrl")?.takeIf { it.isNotBlank() }?.let {
                followGet(if (it.startsWith("https://")) it else "$base/${it.trimStart('/')}")
            }
        }
        followGet("$base/System/Platform/AccessSubsystem/e8051115-0e26-47d1-963d-9a79992102ff")
        val url = "https://cxxf.nuist.edu.cn/XueFen"
        return InnovationCreditParser.parse(followGet("$url/SummaryQuery/Index").body,
            followGet("$url/Summary/Index?PageSize=200").body, currentTimeMillis()) ?: error("未获得双创学分信息")
    }

    suspend fun fetchUserProfile(force: Boolean = false): Result<PortalUserProfile> = withContext(dispatchers.io) {
        val loginRes = login(MultiplatformPortalService.IPORTAL, force = force)
        if (loginRes !is KtorPortalLoginOutcome.Success) {
            return@withContext Result.failure(IllegalStateException(loginRes.messageText()))
        }
        runCatching {
            val resp = followGet(
                "https://i.nuist.edu.cn/getLoginUserAndGuest?_t=${Random.nextDouble()}",
                accept = "application/json",
            )
            if (resp.status >= 400 || resp.body.trimStart().startsWith("<")) {
                if (!force) {
                    return@withContext fetchUserProfile(force = true)
                }
                error("信息门户未返回有效身份信息（HTTP ${resp.status}）")
            }
            val root = json.parseToJsonElement(resp.body).jsonObject
            val data = root["data"]?.jsonObject ?: error("信息门户返回缺少 data 字段")
            val studentId = data["userAccount"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (studentId.isBlank()) error("信息门户未返回学号信息")
            val category = data["categoryName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val deptPath = data["deptName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val segments = deptPath.removePrefix(category).split('/').map(String::trim).filter(String::isNotBlank)
            val department = segments.dropLast(1).joinToString(" · ").ifBlank { segments.firstOrNull().orEmpty() }
            val className = if (segments.size > 1) segments.last() else ""
            val profile = PortalUserProfile(
                name = data["userName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                studentId = studentId,
                categoryName = category,
                departmentName = department,
                className = className,
                fetchedAt = currentTimeMillis(),
            )
            repository.saveProfile(profile)
            profile
        }
    }

    suspend fun fetchAcademicSummary(): Result<AcademicSummary> = withContext(dispatchers.io) {
        val expectedStudentId = (repository.state.value as? PortalBindingState.Bound)?.bundle?.studentId
        runWithRetry(MultiplatformPortalService.IPORTAL) {
            val resp = followGet("https://i.nuist.edu.cn/cus/jxmh/czjl?xh=", accept = "application/json")
            if (resp.status == 401 || resp.status == 403 || resp.url.contains("/login", ignoreCase = true)) {
                return@runWithRetry null
            }
            if (resp.status >= 400) error("学业概览接口返回 HTTP ${resp.status}")
            val summary = parseAcademicSummary(resp.body, currentTimeMillis())
                ?: return@runWithRetry null
            if (!expectedStudentId.isNullOrBlank() && expectedStudentId != summary.studentId) {
                error("门户返回的学号与绑定账号不一致")
            }
            summary
        }
    }

    suspend fun fetchGrades(): Result<List<GradeRecord>> = withContext(dispatchers.io) {
        runWithRetry(MultiplatformPortalService.JWXT) {
            val idx = followGet(KTOR_CJCX_INDEX_URL)
            if (isCasLoginResponse(idx)) return@runWithRetry null
            if (idx.status >= 400) error("教务成绩页返回 HTTP ${idx.status}")
            val resp = postJwxtForm(
                url = KTOR_CJCX_QUERY_URL,
                form = mapOf(
                    "querySetting" to """[{"name":"SFYX","caption":"是否有效","builder":"m_value_equal","linkOpt":"AND","value":"1"}]""",
                    "*json" to "1",
                    "*order" to "-XNXQDM,-KCH,-KXH",
                    "pageSize" to "1000",
                    "pageNumber" to "1",
                ),
                referer = KTOR_CJCX_INDEX_URL,
            )
            if (isCasLoginResponse(resp)) return@runWithRetry null
            when (val parsed = parseEmapGradeRecordsResult(resp.body)) {
                is GradeParseResult.Success -> parsed.records
                is GradeParseResult.Invalid -> {
                    if (resp.body.trimStart().startsWith("<")) null else error("成绩数据解析失败：${parsed.reason}")
                }
            }
        }
    }

    suspend fun fetchCurrentCourseSchedule(): Result<KtorSyncedSchedule> = withContext(dispatchers.io) {
        runWithRetry(MultiplatformPortalService.JWXT) {
            val idx = followGet(KTOR_WDKB_INDEX_URL)
            if (isCasLoginResponse(idx)) return@runWithRetry null
            if (idx.status >= 400) error("教务课表页返回 HTTP ${idx.status}")

            val semResp = postJwxtForm("$KTOR_WDKB_MODULE_BASE/jshkcb/dqxnxq.do", emptyMap(), KTOR_WDKB_INDEX_URL)
            if (isCasLoginResponse(semResp)) return@runWithRetry null
            val semObj = parseJsonObj(semResp.body)?.portalSectionRows("dqxnxq")?.firstOrNull() as? JsonObject
                ?: error("教务系统未返回当前学期")
            val semesterCode = semObj.portalRawText("DM") ?: error("当前学期缺少学期代码")
            val semesterName = semObj.portalDisplayText("MC", "DM") ?: semesterCode

            val coursesResp = postJwxtForm(
                "$KTOR_WDKB_MODULE_BASE/xskcb/cxxszhxqkb.do",
                mapOf("XNXQDM" to semesterCode),
                KTOR_WDKB_INDEX_URL,
            )
            if (isCasLoginResponse(coursesResp)) return@runWithRetry null
            val courseRows = parseJsonObj(coursesResp.body)?.portalSectionRows("cxxszhxqkb").orEmpty()
            val palette = linkedMapOf<String, Int>()
            val items = courseRows.mapNotNull { elem ->
                val row = parsePortalCourseRow(elem) ?: return@mapNotNull null
                val color = palette.getOrPut(row.name) { palette.size % 12 }
                ScheduleCourseItem(
                    id = "portal_${row.name.hashCode()}_${row.day}_${row.startSection}_${row.weeks.firstOrNull() ?: 0}",
                    name = row.name,
                    teacher = row.teacher,
                    position = row.position,
                    day = row.day,
                    startSection = row.startSection,
                    endSection = row.endSection,
                    colorInt = color,
                    weeks = row.weeks,
                )
            }
            if (items.isEmpty()) error("当前学期暂无可同步的课程")

            val timeSlots = runCatching {
                val jcResp = postJwxtForm("$KTOR_WDKB_MODULE_BASE/jshkcb/jc.do", emptyMap(), KTOR_WDKB_INDEX_URL)
                parseJsonObj(jcResp.body)?.portalSectionRows("jc").orEmpty()
                    .mapNotNull { elem ->
                        val row = elem as? JsonObject ?: return@mapNotNull null
                        val num = row.portalRawText("DM")?.toIntOrNull() ?: return@mapNotNull null
                        val start = row.portalRawText("KSSJ") ?: return@mapNotNull null
                        val end = row.portalRawText("JSSJ") ?: return@mapNotNull null
                        ScheduleTimeSlotModel(num, start, end)
                    }
                    .sortedBy { it.number }
                    .ifEmpty { defaultNuistTimeSlots() }
            }.getOrElse { defaultNuistTimeSlots() }

            var startDateIso = ""
            var totalWeeks = 20
            val parts = semesterCode.split('-')
            if (parts.size >= 3) {
                runCatching {
                    val cfgResp = postJwxtForm(
                        "$KTOR_WDKB_MODULE_BASE/jshkcb/cxjcs.do",
                        mapOf("XN" to "${parts[0]}-${parts[1]}", "XQ" to parts[2]),
                        KTOR_WDKB_INDEX_URL,
                    )
                    val row = parseJsonObj(cfgResp.body)?.portalSectionRows("cxjcs")?.firstOrNull() as? JsonObject
                    startDateIso = row?.portalRawText("XQKSRQ", "XQKSRQ_DISPLAY", "KSRQ")
                        ?.substringBefore(' ')
                        ?.substringBefore('T')
                        ?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
                        .orEmpty()
                    totalWeeks = row?.portalRawText("ZZC", "ZCZ", "ZC")?.toIntOrNull()?.takeIf { it > 0 } ?: 20
                }
            }

            KtorSyncedSchedule(
                semesterName = semesterName,
                semesterStartDateIso = startDateIso,
                totalWeeks = totalWeeks,
                timeSlots = timeSlots,
                courses = items,
            )
        }
    }

    suspend fun fetchExamSchedule(): Result<ExamScheduleSnapshot> = withContext(dispatchers.io) {
        runWithRetry(MultiplatformPortalService.JWXT) {
            val wdkbIdx = followGet(KTOR_WDKB_INDEX_URL)
            if (isCasLoginResponse(wdkbIdx)) return@runWithRetry null
            val semResp = postJwxtForm("$KTOR_WDKB_MODULE_BASE/jshkcb/dqxnxq.do", emptyMap(), KTOR_WDKB_INDEX_URL)
            if (isCasLoginResponse(semResp)) return@runWithRetry null
            val semObj = parseJsonObj(semResp.body)?.portalSectionRows("dqxnxq")?.firstOrNull() as? JsonObject
                ?: error("教务系统未返回当前学期")
            val semesterCode = semObj.portalRawText("DM") ?: error("当前学期缺少学期代码")
            val semesterName = semObj.portalDisplayText("MC", "DM") ?: semesterCode

            val examIdx = followGet(KTOR_EXAM_INDEX_URL)
            if (isCasLoginResponse(examIdx)) return@runWithRetry null
            val reqParam = """{"XNXQDM":${Json.encodeToString(semesterCode)}}"""
            val examResp = postJwxtForm(KTOR_EXAM_QUERY_URL, mapOf("requestParamStr" to reqParam), KTOR_EXAM_INDEX_URL)
            if (isCasLoginResponse(examResp)) return@runWithRetry null

            val rows = parseJsonObj(examResp.body)?.portalSectionRows("cxxsksap")
                ?: parseJsonObj(examResp.body)?.let { it["datas"] as? JsonObject }?.let { it["rows"] as? JsonArray }
                ?: JsonArray(emptyList())
            val records = ExamScheduleParser.parse(semesterCode, rows)
            ExamScheduleSnapshot(
                semesterCode = semesterCode,
                semesterName = semesterName,
                exams = records,
                fetchedAtMillis = currentTimeMillis(),
            )
        }
    }

    private suspend fun <T> runWithRetry(
        service: MultiplatformPortalService,
        block: suspend () -> T?,
    ): Result<T> {
        val firstLogin = login(service, force = false)
        if (firstLogin !is KtorPortalLoginOutcome.Success) {
            return Result.failure(IllegalStateException(firstLogin.messageText()))
        }
        val firstAttempt = runCatching { block() }
        if (firstAttempt.isSuccess && firstAttempt.getOrNull() != null) {
            return Result.success(firstAttempt.getOrThrow()!!)
        }
        if (firstAttempt.isFailure) return Result.failure(firstAttempt.exceptionOrNull()!!)

        val forced = login(service, force = true)
        if (forced !is KtorPortalLoginOutcome.Success) {
            return Result.failure(IllegalStateException(forced.messageText()))
        }
        return runCatching { block() ?: error("统一门户会话已失效，请重新验证或重新绑定") }
    }

    private suspend fun login(
        service: MultiplatformPortalService,
        force: Boolean,
    ): KtorPortalLoginOutcome = withContext(dispatchers.io) {
        if (coroutineContext[InLoginMutexContext.Key] != null) {
            loginLocked(service, force)
        } else {
            vpnRoute?.prepareLoginRoute(service.landingUrl)
            loginMutex.withLock {
                withContext(InLoginMutexContext + PortalLoginHeld) {
                    loginLocked(service, force)
                }
            }
        }
    }

    private suspend fun loginLocked(
        service: MultiplatformPortalService,
        force: Boolean,
    ): KtorPortalLoginOutcome {
        val bundle = (repository.state.value as? PortalBindingState.Bound)?.bundle
            ?: return KtorPortalLoginOutcome.CredentialInvalid("尚未绑定统一门户")
        return try {
            if (sessionOwner != bundle.userId) {
                cookieJar.clear()
                sessionOwner = bundle.userId
            }
            if (force) {
                cookieJar.clear()
                castgcStore?.clearCastgc()
            }
            cookieJar.loadPersistedTrustedCookies()
            ensureBrowserFingerprint()

            var restoredCastgc: String? = null
            if (!force && cookieJar.findValue(KTOR_CASTGC_COOKIE).isBlank()) {
                val persisted = castgcStore?.loadValidCastgc(bundle.userId)
                if (!persisted.isNullOrBlank()) {
                    cookieJar.setCookie(KTOR_CASTGC_COOKIE, persisted, "/authserver")
                    restoredCastgc = persisted
                }
            }

            val loginUrl = "$PORTAL_IDS_LOGIN_URL?service=${encodeCasServiceParam(service.landingUrl)}"
            val loginPage = followGet(loginUrl, service = service)
            if (loginPage.status >= 400) {
                if (isCasRateLimitedResponse(loginPage.status, loginPage.body)) {
                    return recordRateLimitAndFail()
                }
                return KtorPortalLoginOutcome.Error("统一门户认证页返回 HTTP ${loginPage.status}")
            }
            if (!loginPage.url.contains("/authserver/login", ignoreCase = true)) {
                persistCastgcIfPresent(bundle.userId, skipIfUnchanged = restoredCastgc)
                return KtorPortalLoginOutcome.Success(loginPage.url)
            }

            if (restoredCastgc != null) {
                cookieJar.removeByName(KTOR_CASTGC_COOKIE)
                castgcStore?.clearCastgc()
            }

            val now = currentTimeMillis()
            val rateLimitUntil = castgcStore?.readRateLimitUntilMs() ?: 0L
            if (!force && now < rateLimitUntil) {
                val remainMin = ((rateLimitUntil - now) / 60_000L).coerceAtLeast(1L)
                return KtorPortalLoginOutcome.Error("门户登录频繁，已自动暂停静默认证，请约 $remainMin 分钟后再试")
            }

            val execution = PortalCasHtmlParser.extractFormTokens(loginPage.body).execution?.let(::unescapeHtml) ?: "e1s1"
            val assertion = requestAssertion(bundle, loginUrl)
            val requestObj = assertion["result"]?.jsonObject?.get("request")?.jsonObject
                ?: assertion["datas"]?.jsonObject?.get("request")?.jsonObject
                ?: return KtorPortalLoginOutcome.CredentialInvalid(
                    assertion["message"]?.jsonPrimitive?.contentOrNull ?: "服务器未返回断言参数",
                )
            val requestId = requestObj["requestId"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: return KtorPortalLoginOutcome.CredentialInvalid("服务器未返回 requestId")

            val credentialJson = makeAssertion(bundle, requestObj)
            val form = linkedMapOf(
                "_eventId" to "submit",
                "username" to bundle.userId,
                "responseJson" to buildJsonObject {
                    put("requestId", requestId)
                    put("credential", credentialJson)
                    put("sessionToken", JsonNull)
                }.toString(),
                "cllt" to "fidoLogin",
                "dllt" to "generalLogin",
                "lt" to "",
                "execution" to execution,
            )

            val submitted = client.executePortalRequest(
                cookieJar = cookieJar,
                method = HttpMethod.Post,
                url = loginUrl,
                userAgent = KTOR_SESSION_UA,
                body = encodeUrlForm(form),
                contentTypeHeader = ContentType.Application.FormUrlEncoded,
                referer = loginUrl,
                origin = PORTAL_IDS_ORIGIN,
                xhr = true,
                route = vpnRoute,
            )
            if (submitted.status !in 300..399) {
                if (isCasRateLimitedResponse(submitted.status, submitted.body)) {
                    return recordRateLimitAndFail()
                }
                return if (submitted.status == 401 || submitted.status == 403) {
                    KtorPortalLoginOutcome.CredentialInvalid("统一门户拒绝了通行密钥，请重新绑定")
                } else {
                    KtorPortalLoginOutcome.Error("登录未返回重定向（HTTP ${submitted.status}）")
                }
            }
            val loc = submitted.location ?: return KtorPortalLoginOutcome.Error("登录重定向缺少 Location")
            val redirectUrl = resolveRelativeUrl(loginUrl, loc)
            if (PortalCasHtmlParser.isMultiFactorUrl(redirectUrl)) {
                return KtorPortalLoginOutcome.MultiFactorRequired("新设备登录需要短信验证，请通过「重新绑定」完成一次设备信任")
            }
            if (service == MultiplatformPortalService.AUTH_SERVER) {
                persistCastgcIfPresent(bundle.userId)
                return KtorPortalLoginOutcome.Success(redirectUrl)
            }
            val landed = followGet(redirectUrl, service = service)
            if (PortalCasHtmlParser.isMultiFactorUrl(landed.url)) {
                return KtorPortalLoginOutcome.MultiFactorRequired("新设备登录需要短信验证，请通过「重新绑定」完成一次设备信任")
            }
            if (landed.url.contains("/authserver/login", ignoreCase = true)) {
                KtorPortalLoginOutcome.Error("登录后又跳回认证页，请检查服务状态")
            } else {
                persistCastgcIfPresent(bundle.userId)
                KtorPortalLoginOutcome.Success(landed.url)
            }
        } catch (e: RateLimitedError) {
            recordRateLimitAndFail()
        } catch (e: InvalidCredentialError) {
            KtorPortalLoginOutcome.CredentialInvalid(e.message ?: "通行密钥已失效")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w(KTOR_SESSION_TAG, "portal login failed: ${e.message}")
            KtorPortalLoginOutcome.NetworkError(e.message ?: "无法连接统一门户，请检查网络")
        }
    }

    private suspend fun requestAssertion(bundle: PortalPasskeyBundle, loginUrl: String): JsonObject {
        val reqBody = """{"userId":${Json.encodeToString(bundle.userId)},"id":${Json.encodeToString(bundle.anonBiometricsId)}}"""
        val resp = client.executePortalRequest(
            cookieJar = cookieJar,
            method = HttpMethod.Post,
            url = "$PORTAL_IDS_ORIGIN$KTOR_ASSERTION_PATH",
            userAgent = KTOR_SESSION_UA,
            body = reqBody,
            contentTypeHeader = ContentType.Application.Json,
            referer = loginUrl,
            origin = PORTAL_IDS_ORIGIN,
            accept = "application/json, text/javascript, */*; q=0.01",
            xhr = true,
            route = vpnRoute,
        )
        if (isCasRateLimitedResponse(resp.status, resp.body)) {
            throw RateLimitedError("门户断言请求触发频控")
        }
        if (resp.status >= 400) {
            throw InvalidCredentialError("门户断言请求失败（HTTP ${resp.status}）")
        }
        val body = json.parseToJsonElement(resp.body).jsonObject
        if (body["success"]?.jsonPrimitive?.contentOrNull == "false") {
            val msg = body["message"]?.jsonPrimitive?.contentOrNull ?: "门户拒绝了凭据"
            if (isCasRateLimitedResponse(resp.status, msg)) throw RateLimitedError(msg)
            throw InvalidCredentialError(msg)
        }
        return body
    }

    private fun makeAssertion(bundle: PortalPasskeyBundle, request: JsonObject): JsonObject {
        val options = request["publicKeyCredentialRequestOptions"]?.jsonObject
            ?: throw InvalidCredentialError("门户未返回有效的断言参数")
        val challenge = options["challenge"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: throw InvalidCredentialError("门户未返回 challenge")
        val rpId = options["rpId"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: bundle.rpId.takeIf { it.isNotBlank() }
            ?: throw InvalidCredentialError("门户未返回 rpId")
        val allowed = options["allowCredentials"]?.jsonArray
        if (allowed != null && allowed.isNotEmpty() &&
            allowed.none { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull == bundle.credentialId }
        ) {
            throw InvalidCredentialError("本机凭据不在服务端可用列表中")
        }
        val clientData =
            """{"type":"webauthn.get","challenge":${Json.encodeToString(challenge)},"origin":${Json.encodeToString(PORTAL_IDS_ORIGIN)},"crossOrigin":false}"""
        val clientDataBytes = clientData.encodeToByteArray()
        val authData = sha256(rpId.encodeToByteArray()) + byteArrayOf(0x05, 0, 0, 0, 0)
        val signature = PortalWebAuthnCrypto.signAssertion(
            privateKeyPkcs8Pem = bundle.privateKeyPkcs8Pem,
            data = authData + sha256(clientDataBytes),
        )
        return buildJsonObject {
            put("type", "public-key")
            put("id", bundle.credentialId)
            putJsonObject("response") {
                put("authenticatorData", PortalWebAuthnCrypto.base64UrlEncode(authData))
                put("clientDataJSON", PortalWebAuthnCrypto.base64UrlEncode(clientDataBytes))
                put("signature", PortalWebAuthnCrypto.base64UrlEncode(signature))
            }
            putJsonObject("clientExtensionResults") {
                put("appid", false)
            }
        }
    }

    private suspend fun ensureBrowserFingerprint() {
        if (cookieJar.hasCookie(PORTAL_BFP_COOKIE_NAME)) return
        runCatching {
            val bfp = PortalDeviceFingerprint.compute()
            val url = "$PORTAL_IDS_BFP_INFO_URL?bfp=$bfp&_=${currentTimeMillis()}"
            client.executePortalRequest(
                cookieJar = cookieJar,
                method = HttpMethod.Get,
                url = url,
                userAgent = KTOR_SESSION_UA,
                referer = PORTAL_IDS_LOGIN_URL,
                route = vpnRoute,
            )
            if (!cookieJar.hasCookie(PORTAL_BFP_COOKIE_NAME)) {
                cookieJar.setCookie(PORTAL_BFP_COOKIE_NAME, bfp, "/")
            }
            cookieJar.savePersistedTrustedCookies()
        }
    }

    private suspend fun persistCastgcIfPresent(userId: String, skipIfUnchanged: String? = null) {
        val castgc = cookieJar.findValue(KTOR_CASTGC_COOKIE).takeIf { it.isNotBlank() } ?: return
        if (skipIfUnchanged != null && castgc == skipIfUnchanged) return
        castgcStore?.saveCastgc(userId = userId, castgc = castgc)
    }

    private suspend fun recordRateLimitAndFail(): KtorPortalLoginOutcome.Error {
        castgcStore?.saveRateLimitUntilMs(currentTimeMillis() + KTOR_RATE_LIMIT_COOLDOWN_MS)
        return KtorPortalLoginOutcome.Error("当前账号登录频繁，已自动暂停自动认证 15 分钟，请稍后再试")
    }

    private suspend fun followGet(
        url: String,
        accept: String = "text/html,application/xhtml+xml,*/*",
        service: MultiplatformPortalService? = null,
        userAgent: String = KTOR_SESSION_UA,
        extraHeaders: Map<String, String> = emptyMap(),
    ): KtorSimpleResponse {
        fun stop(target: String): Boolean {
            val parsed = Url(target)
            if (service == MultiplatformPortalService.BOOKING && parsed.host == "meeting.nuist.edu.cn" &&
                !parsed.parameters["ticket"].isNullOrBlank()) return true
            require(parsed.protocol.name == "https" && parsed.host.endsWith(".nuist.edu.cn")) { "门户返回无效跳转" }
            return service == MultiplatformPortalService.ICARD && parsed.host == "icard.nuist.edu.cn" &&
                !parsed.parameters["synjones-auth"].isNullOrBlank()
        }
        if (stop(url)) return KtorSimpleResponse(status = 200, url = url, body = "", location = null)
        var resp = client.executePortalRequest(
            cookieJar = cookieJar,
            method = HttpMethod.Get,
            url = url,
            userAgent = userAgent,
            accept = accept,
            extraHeaders = extraHeaders,
            route = vpnRoute,
        )
        val visited = hashSetOf(resp.url)
        repeat(10) {
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            var nextUrl = resolveRelativeUrl(resp.url, loc)
            if (service == MultiplatformPortalService.ICARD && Url(resp.url).host == "icard.nuist.edu.cn" &&
                nextUrl.startsWith("http://") && listOf("172.", "10.", "192.168.").any { Url(nextUrl).host.startsWith(it) }) {
                val path = "/" + nextUrl.removePrefix("http://").substringAfter('/')
                nextUrl = "https://icard.nuist.edu.cn" + (if (path.startsWith("/cas/")) "/berserker-auth" else "") + path
            }
            if (stop(nextUrl)) return resp.copy(url = nextUrl)
            if (!visited.add(nextUrl)) return resp.copy(url = nextUrl)
            resp = client.executePortalRequest(
                cookieJar = cookieJar,
                method = HttpMethod.Get,
                url = nextUrl,
                userAgent = userAgent,
                referer = resp.url,
                accept = accept,
                extraHeaders = extraHeaders,
                route = vpnRoute,
            )
        }
        return resp
    }

    private suspend fun postJwxtForm(
        url: String,
        form: Map<String, String>,
        referer: String,
    ): KtorSimpleResponse = client.executePortalRequest(
        cookieJar = cookieJar,
        method = HttpMethod.Post,
        url = url,
        userAgent = KTOR_SESSION_UA,
        body = encodeUrlForm(form),
        contentTypeHeader = ContentType.Application.FormUrlEncoded,
        referer = referer,
        origin = KTOR_JWXT_BASE,
        accept = "application/json, text/javascript, */*; q=0.01",
        xhr = true,
        route = vpnRoute,
    )

    private fun isCasLoginResponse(resp: KtorSimpleResponse): Boolean =
        resp.status == 401 || resp.status == 403 ||
            resp.url.contains("/authserver/login", ignoreCase = true) ||
            (resp.body.contains("name=\"execution\"", ignoreCase = true) &&
                resp.body.contains("authserver/login", ignoreCase = true))

    private fun parseJsonObj(body: String): JsonObject? =
        runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()

    private fun unescapeHtml(value: String): String =
        value.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x2F;", "/")

    private fun KtorPortalLoginOutcome.messageText(): String = when (this) {
        is KtorPortalLoginOutcome.Success -> "登录成功"
        is KtorPortalLoginOutcome.CredentialInvalid -> message
        is KtorPortalLoginOutcome.MultiFactorRequired -> message
        is KtorPortalLoginOutcome.NetworkError -> message
        is KtorPortalLoginOutcome.Error -> message
    }

    private class InvalidCredentialError(message: String) : Exception(message)
    private class RateLimitedError(message: String) : Exception(message)
}
