package com.wild0408.nanxinshiguang.feature.portal.data

import android.util.Base64
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.classroom.data.FreeClassroomDayData
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import com.wild0408.nanxinshiguang.feature.library.data.LibraryLoanItem
import com.wild0408.nanxinshiguang.feature.library.data.LibraryPage
import com.wild0408.nanxinshiguang.feature.grade.data.parseAcademicSummary
import com.wild0408.nanxinshiguang.feature.exam.data.ExamParseOutcome
import com.wild0408.nanxinshiguang.feature.exam.data.ExamParser
import com.wild0408.nanxinshiguang.feature.classroom.data.FreeClassroomParser
import com.wild0408.nanxinshiguang.feature.grade.data.GradeParseResult
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditParser
import com.wild0408.nanxinshiguang.feature.grade.data.parseEmapGradeRecordsResult
import com.wild0408.nanxinshiguang.feature.grade.data.parseLaborScore
import com.wild0408.nanxinshiguang.core.common.AppLog
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

enum class PortalService(val landingUrl: String) {
    AUTH_SERVER("https://authserver.nuist.edu.cn/authserver/index"),
    JWXT("https://jwxt.nuist.edu.cn/jwapp/sys/emaphome/portal/index.do"),
    ICARD("https://icard.nuist.edu.cn/berserker-auth/cas/callback/wisedu?redirectUrl=https%3A%2F%2Ficard.nuist.edu.cn%2Fplat-pc%2F%3Fname%3DloginTransit"),
    IPORTAL("https://i.nuist.edu.cn/login"),
    CXYJY("https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin"),
    LABOR("https://Labor.nuist.edu.cn/UnifiedAuth/CASLogin"),
    LIBRARY("https://elib.nuist.edu.cn:443/meta-local/opac/cas/rosetta"),

    /**
     * 校园场馆与空间预约微信门户（仅 HTTP 可达，禁止访问根目录）。
     * 通过统一认证换取一次性 CAS ticket 后，交由 Ktor CIO 客户端在明文 HTTP 下建会话。
     */
    BOOKING("http://meeting.nuist.edu.cn/wechat/bookingPortal/portal.html"),

    /**
     * 校园 VPN 控制器：独立 CAS service，用于换取隧道凭据。
     * 控制器接口本身必须直连（这是建立隧道所必需的引导出口）。
     */
    VPN_CONTROLLER("https://client.vpn.nuist.edu.cn/enlink/api/client/callback/cas"),
}

sealed interface PortalLoginResult {
    data class Success(val landingUrl: String) : PortalLoginResult
    data class CredentialInvalid(val message: String) : PortalLoginResult
    data class NetworkError(val message: String) : PortalLoginResult
    data class LoginError(val message: String) : PortalLoginResult

    /**
     * 密码校验通过，但学校要求完成多因素校验（新设备/异常地点登录）。
     *
     * 命中 `/authserver/reAuthCheck/` 时返回；调用方应引导用户完成
     * [PortalSession.sendMultiFactorCode] + [PortalSession.submitMultiFactorCode] 后重试。
     */
    data class MultiFactorRequired(
        val challengeUrl: String,
        val message: String = "新设备登录，需要短信验证",
    ) : PortalLoginResult
}

sealed interface PortalProfileResult {
    data class Success(val profile: PortalUserProfile) : PortalProfileResult
    data class NotLoggedIn(val message: String) : PortalProfileResult
    data class NetworkError(val message: String) : PortalProfileResult
    data class Error(val message: String) : PortalProfileResult
}

sealed interface AcademicSummaryResult {
    data class Success(val summary: AcademicSummary) : AcademicSummaryResult
    data class NotLoggedIn(val message: String) : AcademicSummaryResult
    data class NetworkError(val message: String) : AcademicSummaryResult
    data class Error(val message: String) : AcademicSummaryResult
}

sealed interface GradeQueryResult {
    data class Success(val records: List<GradeRecord>) : GradeQueryResult
    data class NotLoggedIn(val message: String) : GradeQueryResult
    data class NetworkError(val message: String) : GradeQueryResult
    data class Error(val message: String) : GradeQueryResult
}

sealed interface LaborScoreResult {
    data class Success(val score: LaborScore) : LaborScoreResult
    data class NotLoggedIn(val message: String) : LaborScoreResult
    data class NetworkError(val message: String) : LaborScoreResult
    data class Error(val message: String) : LaborScoreResult
}

sealed interface CourseScheduleResult {
    data class Success(
        val semesterName: String,
        val schedule: CourseImportExport.CourseTableImportModel,
    ) : CourseScheduleResult
    data class NotLoggedIn(val message: String) : CourseScheduleResult
    data class NetworkError(val message: String) : CourseScheduleResult
    data class Error(val message: String) : CourseScheduleResult
}

sealed interface ExamScheduleResult {
    data class Success(val snapshot: ExamScheduleSnapshot) : ExamScheduleResult
    data class NotLoggedIn(val message: String) : ExamScheduleResult
    data class NetworkError(val message: String) : ExamScheduleResult
    data class Error(val message: String) : ExamScheduleResult
}

sealed interface FreeClassroomBuildingsResult {
    data class Success(val buildings: List<CampusBuilding>) : FreeClassroomBuildingsResult
    data class NotLoggedIn(val message: String) : FreeClassroomBuildingsResult
    data class NetworkError(val message: String) : FreeClassroomBuildingsResult
    data class Error(val message: String) : FreeClassroomBuildingsResult
}

sealed interface FreeClassroomQueryResult {
    data class Success(val data: FreeClassroomDayData) : FreeClassroomQueryResult
    data class NotLoggedIn(val message: String) : FreeClassroomQueryResult
    data class NetworkError(val message: String) : FreeClassroomQueryResult
    data class Error(val message: String) : FreeClassroomQueryResult
}

sealed interface InnovationCreditResult {
    data class Success(val snapshot: InnovationCreditSnapshot) : InnovationCreditResult
    data class NotLoggedIn(val message: String) : InnovationCreditResult
    data class NetworkError(val message: String) : InnovationCreditResult
    data class Error(val message: String) : InnovationCreditResult
}

sealed interface LibraryLoansResult {
    data class Success(val page: LibraryPage<LibraryLoanItem>) : LibraryLoansResult
    data class NotLoggedIn(val message: String) : LibraryLoansResult
    data class NetworkError(val message: String) : LibraryLoansResult
    data class Error(val message: String) : LibraryLoansResult
}

sealed interface PortalQrScanResult {
    data class ReadyToConfirm(
        val uuid: String,
        val landedUrl: String,
        val landedHtml: String,
        val confirmSpec: PortalQrConfirmSpec?,
    ) : PortalQrScanResult
    data class NotLoggedIn(val message: String) : PortalQrScanResult
    data class NetworkError(val message: String) : PortalQrScanResult
    data class Error(val message: String) : PortalQrScanResult
}

sealed interface PortalQrConfirmResult {
    data class Success(val message: String) : PortalQrConfirmResult
    data class Error(val message: String) : PortalQrConfirmResult
}

/**
 * 多因素（新设备二次校验）状态。
 *
 * 学校 CAS 在非常用设备登录时，密码校验通过后不会直接下发 ticket，
 * 而是 302 到 `/authserver/reAuthCheck/reAuthLoginView.do?isMultifactor=true`。
 * 该流程与登录页内的「短信验证码登录」不同：它是独立页面，必须单独完成。
 */
sealed interface PortalMultiFactorResult {
    /** 已请求发送验证码，`maskedMobile` 形如 `192****5985`，`cooldownSeconds` 为倒计时。 */
    data class CodeSent(
        val maskedMobile: String,
        val cooldownSeconds: Int,
        val message: String,
    ) : PortalMultiFactorResult

    /** 校验通过，会话已具备 CASTGC。 */
    data class Verified(val message: String) : PortalMultiFactorResult

    /** 校验未通过（验证码错误、过期等），可直接展示 `message`。 */
    data class Rejected(val message: String) : PortalMultiFactorResult

    data class NetworkError(val message: String) : PortalMultiFactorResult
    data class Error(val message: String) : PortalMultiFactorResult
}

interface PortalSession {
    /**
     * 强制走一次完整的门户 Passkey 登录，用教务服务作为稳定的认证探针。
     *
     * 不使用一卡通作为默认探针：一卡通落地页还可能有业务侧二次跳转，
     * 会把“门户凭据有效”与“业务服务登录完成”混在一起。
     */
    suspend fun verifyCredential(service: PortalService = PortalService.AUTH_SERVER): PortalLoginResult
    suspend fun ensureLoggedIn(service: PortalService): PortalLoginResult
    suspend fun fetchUserProfile(force: Boolean = false): PortalProfileResult
    suspend fun fetchAcademicSummary(): AcademicSummaryResult
    suspend fun fetchGrades(): GradeQueryResult
    suspend fun fetchLaborScore(): LaborScoreResult
    suspend fun fetchCurrentCourseSchedule(): CourseScheduleResult
    suspend fun fetchExamSchedule(): ExamScheduleResult = ExamScheduleResult.Error("未实现")
    suspend fun fetchFreeClassroomBuildings(): FreeClassroomBuildingsResult = FreeClassroomBuildingsResult.Error("未实现")
    suspend fun fetchFreeClassrooms(dateKey: String, building: CampusBuilding): FreeClassroomQueryResult =
        FreeClassroomQueryResult.Error("未实现")
    suspend fun fetchInnovationCredit(): InnovationCreditResult = InnovationCreditResult.Error("未实现")
    suspend fun fetchLibraryLoans(page: Int = 1): LibraryLoansResult = LibraryLoansResult.Error("未实现")
    suspend fun authorizePortalQr(qrUrl: String): PortalQrScanResult = PortalQrScanResult.Error("未实现")
    suspend fun confirmPortalQr(spec: PortalQrConfirmSpec, referer: String): PortalQrConfirmResult =
        PortalQrConfirmResult.Error("未实现")

    /**
     * 发送多因素校验短信。
     *
     * 仅在 [PortalLoginResult.MultiFactorRequired] 之后调用有效：
     * 该状态下服务端已完成密码校验，会话内带有待验证上下文。
     */
    suspend fun sendMultiFactorCode(): PortalMultiFactorResult =
        PortalMultiFactorResult.Error("未实现")

    /**
     * 提交多因素校验短信验证码。
     *
     * @param code 手机收到的短信验证码
     * @param trustDevice 是否勾选「信任此设备」；为 true 时本次不要求临时二次校验
     */
    suspend fun submitMultiFactorCode(code: String, trustDevice: Boolean = true): PortalMultiFactorResult =
        PortalMultiFactorResult.Error("未实现")

    suspend fun clear(includeWebView: Boolean = false)

    /**
     * 当前会话持有的 Cookie 快照（名 → 值）。
     *
     * 供校园 VPN 等需要读取控制器会话（`clientInfo` / `ENSSESSIONID`）的模块使用，
     * 避免它们自建 Cookie 容器而拿不到登录态。
     *
     * 返回值只读；不要持久化或打印完整内容。
     */
    fun cookieSnapshot(): Map<String, String> = emptyMap()
}

private const val AUTH_SERVER = "https://authserver.nuist.edu.cn"
private const val JWXT_BASE = "https://jwxt.nuist.edu.cn"
private const val JWXT_INDEX_URL = "$JWXT_BASE/jwapp/sys/cjcx/*default/index.do?EMAP_LANG=zh"
private const val JWXT_QUERY_URL = "$JWXT_BASE/jwapp/sys/cjcx/modules/cjcx/xscjcx.do"
private const val LABOR_BASE = "https://labor.nuist.edu.cn"
private const val WDKB_INDEX_URL = "$JWXT_BASE/jwapp/sys/wdkb/*default/index.do?EMAP_LANG=zh"
private const val WDKB_MODULE_BASE = "$JWXT_BASE/jwapp/sys/wdkb/modules"
private const val EXAM_INDEX_URL = "$JWXT_BASE/jwapp/sys/studentWdksapApp/*default/index.do"
private const val EXAM_QUERY_URL = "$JWXT_BASE/jwapp/sys/studentWdksapApp/WdksapController/cxxsksap.do"
private const val KXJAS_INDEX_URL = "$JWXT_BASE/jwapp/sys/kxjas/*default/index.do?EMAP_LANG=zh"
private const val KXJAS_MODULE_BASE = "$JWXT_BASE/jwapp/sys/kxjas/modules/kxjas"
private const val CXCYJY_PLATFORM_BASE = "https://cxcyjy.nuist.edu.cn/pt"
private const val CXXF_BASE = "https://cxxf.nuist.edu.cn"
private const val CXXF_SUBSYSTEM_ID = "e8051115-0e26-47d1-963d-9a79992102ff"
private const val LOGIN_PATH = "/authserver/login"
private const val ASSERTION_PATH = "/authserver/startAssertion"
private const val ORIGIN = AUTH_SERVER
private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:155.0) Gecko/20100101 Firefox/155.0"
private const val LOG_TAG = "PortalSession"

private class AndroidPortalSession(
    private val repository: PortalCredentialRepository,
) : PortalSession {

    /**
     * 校园 VPN 网关与探测器提供者：由 DI 注入。
     *
     * 用**提供者函数**而非直接实例，是为了打破循环依赖：
     * `VpnAuthClient` 依赖 `PortalSession`，而网关又依赖 `VpnAuthClient`。
     * 未注入时行为与改造前完全一致（全直连）。
     */
    var campusVpnGatewayProvider: (() -> com.wild0408.nanxinshiguang.core.network.CampusVpnGateway?)? = null
    var campusNetworkDetectorProvider: (() -> com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector?)? = null

    /** 正在建立隧道；期间的同域请求必须直连，避免自锁。 */
    private val establishingTunnel = java.util.concurrent.atomic.AtomicBoolean(false)

    private val cookies = linkedMapOf<String, String>()
    private val json = Json { ignoreUnknownKeys = true }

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

    override fun cookieSnapshot(): Map<String, String> = cookies.toMap()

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
                val response = follow(
                    HttpRequest.getJson(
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
                val body = json.parseToJsonElement(response.body).jsonObject
                val data = body["data"]?.jsonObject
                val studentId = data?.stringValue("userAccount").orEmpty()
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
                AppLog.w(LOG_TAG, "profile network error: ${e::class.simpleName}")
                PortalProfileResult.NetworkError("无法读取信息门户身份信息，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "profile request failed: ${e::class.simpleName}", e)
                PortalProfileResult.Error("信息门户身份信息读取失败")
            }
        }

    override suspend fun fetchAcademicSummary(): AcademicSummaryResult = withContext(Dispatchers.IO) {
        val expectedStudentId = (repository.state.value as? PortalBindingState.Bound)?.bundle?.studentId
        var accountMismatch = false
        for (force in listOf(false, true)) {
            val login = if (force) verifyCredential(PortalService.IPORTAL)
            else ensureLoggedIn(PortalService.IPORTAL)
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.CredentialInvalid -> AcademicSummaryResult.NotLoggedIn(login.message)
                    is PortalLoginResult.NetworkError -> AcademicSummaryResult.NetworkError(login.message)
                    is PortalLoginResult.LoginError -> AcademicSummaryResult.Error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> AcademicSummaryResult.NotLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                val response = follow(HttpRequest.getJson("https://i.nuist.edu.cn/cus/jxmh/czjl?xh="))
                if (response.status >= 400 && response.status != 401 && response.status != 403) {
                    return@withContext AcademicSummaryResult.Error("学业概览接口返回 HTTP ${response.status}")
                }
                if (response.status == 200 && !response.url.contains("/login", ignoreCase = true)) {
                    parseAcademicSummary(
                        response.body,
                        kotlin.time.Clock.System.now().toEpochMilliseconds(),
                    )?.let { summary ->
                        if (expectedStudentId == summary.studentId) {
                            return@withContext AcademicSummaryResult.Success(summary)
                        }
                        accountMismatch = true
                    }
                }
            } catch (e: IOException) {
                AppLog.w(LOG_TAG, "academic summary network error: ${e::class.simpleName}")
                return@withContext AcademicSummaryResult.NetworkError("无法读取学业概览，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "academic summary request failed: ${e::class.simpleName}", e)
                return@withContext AcademicSummaryResult.Error("学业概览读取失败")
            }
        }
        AcademicSummaryResult.NotLoggedIn(
            if (accountMismatch) "门户返回的学号与绑定账号不一致，请重新绑定"
            else "信息门户未返回学业概览，请重新登录后重试",
        )
    }

    override suspend fun fetchGrades(): GradeQueryResult = withContext(Dispatchers.IO) {
        for (force in listOf(false, true)) {
            val login = if (force) verifyCredential(PortalService.JWXT)
            else ensureLoggedIn(PortalService.JWXT)
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.CredentialInvalid -> GradeQueryResult.NotLoggedIn(login.message)
                    is PortalLoginResult.NetworkError -> GradeQueryResult.NetworkError(login.message)
                    is PortalLoginResult.LoginError -> GradeQueryResult.Error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> GradeQueryResult.NotLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                val index = follow(
                    HttpRequest.get(JWXT_INDEX_URL),
                )
                if (isLoginResponse(index)) {
                    if (!force) continue
                    return@withContext GradeQueryResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
                }
                if (index.status >= 400) {
                    return@withContext GradeQueryResult.Error("教务成绩页面返回 HTTP ${index.status}")
                }
                val response = follow(
                    HttpRequest.postForm(
                        JWXT_QUERY_URL,
                        mapOf(
                            "querySetting" to """[{"name":"SFYX","caption":"是否有效","builder":"m_value_equal","linkOpt":"AND","value":"1"}]""",
                            "*json" to "1",
                            "*order" to "-XNXQDM,-KCH,-KXH",
                            "pageSize" to "1000",
                            "pageNumber" to "1",
                        ),
                        JWXT_INDEX_URL,
                        origin = JWXT_BASE,
                        accept = "application/json, text/javascript, */*; q=0.01",
                    ),
                )
                if (isLoginResponse(response)) {
                    if (!force) continue
                    return@withContext GradeQueryResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
                }
                if (response.status >= 400) {
                    return@withContext GradeQueryResult.Error("成绩接口返回 HTTP ${response.status}")
                }
                val records = when (val parseResult = parseEmapGradeRecordsResult(response.body)) {
                    is GradeParseResult.Success -> parseResult.records
                    is GradeParseResult.Invalid -> {
                        // 教务未返回 JSON 时通常是登录页失效，而不是"没有成绩"。
                        val trimmed = response.body.trimStart()
                        if (trimmed.startsWith("<!doctype", ignoreCase = true) ||
                            trimmed.startsWith("<html", ignoreCase = true)
                        ) {
                            if (!force) continue
                            return@withContext GradeQueryResult.NotLoggedIn("教务系统未返回成绩数据，请重新绑定")
                        }
                        AppLog.w(LOG_TAG, "grade parse failed: ${parseResult.reason}")
                        return@withContext GradeQueryResult.Error("成绩数据解析失败，可能教务接口已变更")
                    }
                }
                return@withContext GradeQueryResult.Success(records)
            } catch (e: IOException) {
                AppLog.w(LOG_TAG, "grade network error: ${e::class.simpleName}")
                return@withContext GradeQueryResult.NetworkError("无法连接教务系统，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "grade request failed: ${e::class.simpleName}", e)
                return@withContext GradeQueryResult.Error("成绩读取失败")
            }
        }
        GradeQueryResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
    }

    override suspend fun fetchLaborScore(): LaborScoreResult = withContext(Dispatchers.IO) {
        for (force in listOf(false, true)) {
            val login = if (force) verifyCredential(PortalService.LABOR) else ensureLoggedIn(PortalService.LABOR)
            if (login !is PortalLoginResult.Success) return@withContext when (login) {
                is PortalLoginResult.CredentialInvalid -> LaborScoreResult.NotLoggedIn(login.message)
                is PortalLoginResult.NetworkError -> LaborScoreResult.NetworkError(login.message)
                is PortalLoginResult.LoginError -> LaborScoreResult.Error(login.message)
                is PortalLoginResult.MultiFactorRequired -> LaborScoreResult.NotLoggedIn("新设备登录需要短信验证")
                is PortalLoginResult.Success -> error("unreachable")
            }
            try {
                val result = follow(HttpRequest.get("$LABOR_BASE/ResultManage/StudentResult"))
                if (isLaborLoginResponse(result)) { if (!force) continue; return@withContext LaborScoreResult.NotLoggedIn("劳动教育平台登录状态已失效，请重新绑定") }
                val pages = listOf(
                    follow(HttpRequest.get("$LABOR_BASE/Activity/StudentJiFen/Index?pc=%E7%94%9F%E6%B4%BB")),
                    follow(HttpRequest.get("$LABOR_BASE/Activity/StudentJiFen/Index?pc=%E6%9C%8D%E5%8A%A1")),
                    follow(HttpRequest.get("$LABOR_BASE/ResultManage/ZYLDScoreHZ/Index4DefaultGrades")),
                )
                if (pages.any(::isLaborLoginResponse)) { if (!force) continue; return@withContext LaborScoreResult.NotLoggedIn("劳动教育平台登录状态已失效，请重新绑定") }
                return@withContext LaborScoreResult.Success(parseLaborScore(result.body, pages[0].body, pages[1].body, pages[2].body, kotlin.time.Clock.System.now().toEpochMilliseconds()))
            } catch (e: IOException) {
                return@withContext LaborScoreResult.NetworkError("无法连接劳动教育平台，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "labor score request failed", e)
                return@withContext LaborScoreResult.Error("劳动积分读取失败")
            }
        }
        LaborScoreResult.NotLoggedIn("劳动教育平台登录状态已失效，请重新绑定")
    }

    override suspend fun fetchCurrentCourseSchedule(): CourseScheduleResult = withContext(Dispatchers.IO) {
        attempt@ for (force in listOf(false, true)) {
            val login = if (force) verifyCredential(PortalService.JWXT)
            else ensureLoggedIn(PortalService.JWXT)
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.CredentialInvalid -> CourseScheduleResult.NotLoggedIn(login.message)
                    is PortalLoginResult.NetworkError -> CourseScheduleResult.NetworkError(login.message)
                    is PortalLoginResult.LoginError -> CourseScheduleResult.Error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> CourseScheduleResult.NotLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                val index = follow(HttpRequest.get(WDKB_INDEX_URL))
                if (isLoginResponse(index)) {
                    if (!force) continue@attempt
                    return@withContext CourseScheduleResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
                }
                if (index.status >= 400) {
                    return@withContext CourseScheduleResult.Error("教务课表页面返回 HTTP ${index.status}")
                }

                suspend fun postModule(path: String, form: Map<String, String?> = emptyMap()): HttpResponse =
                    follow(
                        HttpRequest.postForm(
                            "$WDKB_MODULE_BASE/$path",
                            form,
                            WDKB_INDEX_URL,
                            origin = JWXT_BASE,
                            accept = "application/json, text/javascript, */*; q=0.01",
                        ),
                    )

                val semesterResponse = postModule("jshkcb/dqxnxq.do")
                if (isLoginResponse(semesterResponse)) {
                    if (!force) continue@attempt
                    return@withContext CourseScheduleResult.NotLoggedIn("教务系统未返回当前学期，请重新绑定")
                }
                val semesterRoot = parseJsonObject(semesterResponse.body)
                    ?: return@withContext CourseScheduleResult.Error("当前学期接口返回数据格式异常")
                val semester = semesterRoot.sectionRows("dqxnxq")?.firstOrNull() as? JsonObject
                    ?: return@withContext CourseScheduleResult.Error("教务系统未返回当前学期")
                val semesterCode = semester.rawText("DM")
                    ?: return@withContext CourseScheduleResult.Error("当前学期缺少学期代码")
                val semesterName = semester.text("MC", "DM") ?: semesterCode

                val coursesResponse = postModule(
                    "xskcb/cxxszhxqkb.do",
                    mapOf("XNXQDM" to semesterCode),
                )
                if (isLoginResponse(coursesResponse)) {
                    if (!force) continue@attempt
                    return@withContext CourseScheduleResult.NotLoggedIn("教务系统未返回课表，请重新绑定")
                }
                val coursesRoot = parseJsonObject(coursesResponse.body)
                    ?: return@withContext CourseScheduleResult.Error("课表接口返回数据格式异常")
                val courseSection = coursesRoot.section("cxxszhxqkb")
                    ?: return@withContext CourseScheduleResult.Error("教务系统未返回课表数据")
                val extParams = courseSection["extParams"] as? JsonObject
                if (extParams?.rawText("code")?.toIntOrNull()?.let { it != 1 } == true) {
                    return@withContext CourseScheduleResult.Error(
                        extParams.text("msg") ?: "教务系统未发布当前学期课表",
                    )
                }
                val courses = (courseSection["rows"] as? JsonArray).orEmpty()
                    .mapNotNull { element ->
                        (element as? JsonObject)?.toImportCourse()
                    }
                if (courses.isEmpty()) {
                    return@withContext CourseScheduleResult.Error("当前学期没有可导入的课程")
                }

                val timeSlots = runCatching {
                    val response = postModule("jshkcb/jc.do")
                    parseJsonObject(response.body)?.sectionRows("jc").orEmpty()
                        .mapNotNull { element ->
                            val row = element as? JsonObject ?: return@mapNotNull null
                            val number = row.rawText("DM")?.toIntOrNull() ?: return@mapNotNull null
                            val start = row.rawText("KSSJ") ?: return@mapNotNull null
                            val end = row.rawText("JSSJ") ?: return@mapNotNull null
                            CourseImportExport.TimeSlotJsonModel(number, start, end)
                        }
                        .sortedBy { it.number }
                        .ifEmpty { defaultNuistTimeSlots() }
                }.getOrElse { defaultNuistTimeSlots() }

                val parts = semesterCode.split('-')
                val config = if (parts.size >= 3) {
                    runCatching {
                        val response = postModule(
                            "jshkcb/cxjcs.do",
                            mapOf("XN" to "${parts[0]}-${parts[1]}", "XQ" to parts[2]),
                        )
                        val row = parseJsonObject(response.body)?.sectionRows("cxjcs")
                            ?.firstOrNull() as? JsonObject
                        val startDate = row?.rawText("XQKSRQ", "XQKSRQ_DISPLAY", "KSRQ")
                            ?.substringBefore(' ')
                            ?.substringBefore('T')
                            ?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
                        val weeks = row?.rawText("ZZC", "ZCZ", "ZC")?.toIntOrNull()
                            ?.takeIf { it > 0 } ?: 20
                        CourseImportExport.CourseConfigJsonModel(
                            semesterStartDate = startDate,
                            semesterTotalWeeks = weeks,
                            defaultClassDuration = 45,
                            defaultBreakDuration = 10,
                            firstDayOfWeek = 1,
                        )
                    }.getOrElse { CourseImportExport.CourseConfigJsonModel() }
                } else {
                    CourseImportExport.CourseConfigJsonModel()
                }

                return@withContext CourseScheduleResult.Success(
                    semesterName = semesterName,
                    schedule = CourseImportExport.CourseTableImportModel(
                        courses = courses,
                        timeSlots = timeSlots,
                        config = config,
                    ),
                )
            } catch (e: IOException) {
                AppLog.w(LOG_TAG, "schedule network error: ${e::class.simpleName}")
                return@withContext CourseScheduleResult.NetworkError("无法连接教务系统，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "schedule request failed: ${e::class.simpleName}", e)
                return@withContext CourseScheduleResult.Error("课表读取失败")
            }
        }
        CourseScheduleResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
    }

    override suspend fun fetchExamSchedule(): ExamScheduleResult = withContext(Dispatchers.IO) {
        attempt@ for (force in listOf(false, true)) {
            val login = if (force) verifyCredential(PortalService.JWXT)
            else ensureLoggedIn(PortalService.JWXT)
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.CredentialInvalid -> ExamScheduleResult.NotLoggedIn(login.message)
                    is PortalLoginResult.NetworkError -> ExamScheduleResult.NetworkError(login.message)
                    is PortalLoginResult.LoginError -> ExamScheduleResult.Error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> ExamScheduleResult.NotLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                // 先通过课表模块获取当前学期代码 XNXQDM
                val wdkbIndex = follow(HttpRequest.get(WDKB_INDEX_URL))
                if (isLoginResponse(wdkbIndex)) {
                    if (!force) continue@attempt
                    return@withContext ExamScheduleResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
                }
                val semesterResp = follow(
                    HttpRequest.postForm(
                        "$WDKB_MODULE_BASE/jshkcb/dqxnxq.do",
                        emptyMap(),
                        WDKB_INDEX_URL,
                        origin = JWXT_BASE,
                        accept = "application/json, text/javascript, */*; q=0.01",
                    ),
                )
                if (isLoginResponse(semesterResp)) {
                    if (!force) continue@attempt
                    return@withContext ExamScheduleResult.NotLoggedIn("教务系统未返回当前学期，请重新绑定")
                }
                val semester = parseJsonObject(semesterResp.body)?.sectionRows("dqxnxq")?.firstOrNull() as? JsonObject
                val semesterCode = semester?.rawText("DM")
                    ?: return@withContext ExamScheduleResult.Error("教务系统未返回当前学期代码")
                val semesterName = semester.text("MC", "DM") ?: semesterCode

                // 进入「我的考试安排」应用建立子会话
                val examIndex = follow(HttpRequest.get(EXAM_INDEX_URL))
                if (isLoginResponse(examIndex)) {
                    if (!force) continue@attempt
                    return@withContext ExamScheduleResult.NotLoggedIn("教务考试页面登录状态已失效，请重新绑定")
                }
                if (examIndex.status >= 400) {
                    return@withContext ExamScheduleResult.Error("教务考试页面返回 HTTP ${examIndex.status}")
                }

                val requestParam = "{\"XNXQDM\":${jsonString(semesterCode)}}"
                val examResp = follow(
                    HttpRequest.postForm(
                        EXAM_QUERY_URL,
                        mapOf("requestParamStr" to requestParam),
                        EXAM_INDEX_URL,
                        origin = JWXT_BASE,
                        accept = "application/json, text/javascript, */*; q=0.01",
                    ),
                )
                if (isLoginResponse(examResp)) {
                    if (!force) continue@attempt
                    return@withContext ExamScheduleResult.NotLoggedIn("教务考试接口登录已失效，请重新绑定")
                }
                if (examResp.status >= 400) {
                    return@withContext ExamScheduleResult.Error("教务考试接口返回 HTTP ${examResp.status}")
                }

                return@withContext when (val parsed = ExamParser.parse(examResp.body, expectedTermCode = semesterCode)) {
                    is ExamParseOutcome.Success -> ExamScheduleResult.Success(
                        ExamScheduleSnapshot(
                            semesterCode = semesterCode,
                            semesterName = semesterName,
                            exams = parsed.records,
                            fetchedAtMillis = kotlin.time.Clock.System.now().toEpochMilliseconds(),
                        ),
                    )
                    is ExamParseOutcome.Invalid -> {
                        val trimmed = examResp.body.trimStart()
                        if (trimmed.startsWith("<!doctype", ignoreCase = true) ||
                            trimmed.startsWith("<html", ignoreCase = true)
                        ) {
                            if (!force) continue@attempt
                            ExamScheduleResult.NotLoggedIn("教务考试接口会话已失效，请重新绑定")
                        } else {
                            AppLog.w(LOG_TAG, "exam parse failed: ${parsed.reason}")
                            ExamScheduleResult.Error("考试数据解析失败")
                        }
                    }
                }
            } catch (e: IOException) {
                AppLog.w(LOG_TAG, "exam network error: ${e::class.simpleName}")
                return@withContext ExamScheduleResult.NetworkError("无法连接教务系统，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "exam request failed: ${e::class.simpleName}", e)
                return@withContext ExamScheduleResult.Error("考试安排读取失败")
            }
        }
        ExamScheduleResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
    }

    override suspend fun fetchFreeClassroomBuildings(): FreeClassroomBuildingsResult = withContext(Dispatchers.IO) {
        attempt@ for (force in listOf(false, true)) {
            val login = if (force) verifyCredential(PortalService.JWXT)
            else ensureLoggedIn(PortalService.JWXT)
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.CredentialInvalid -> FreeClassroomBuildingsResult.NotLoggedIn(login.message)
                    is PortalLoginResult.NetworkError -> FreeClassroomBuildingsResult.NetworkError(login.message)
                    is PortalLoginResult.LoginError -> FreeClassroomBuildingsResult.Error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> FreeClassroomBuildingsResult.NotLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                val index = follow(HttpRequest.get(KXJAS_INDEX_URL))
                if (isLoginResponse(index)) {
                    if (!force) continue@attempt
                    return@withContext FreeClassroomBuildingsResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
                }
                val resp = follow(
                    HttpRequest.postForm(
                        "$KXJAS_MODULE_BASE/jxlcx.do",
                        mapOf("XXXQDM" to "01", "*order" to "+PX,+JXLDM"),
                        KXJAS_INDEX_URL,
                        origin = JWXT_BASE,
                        accept = "application/json, text/javascript, */*; q=0.01",
                    ),
                )
                if (isLoginResponse(resp)) {
                    if (!force) continue@attempt
                    return@withContext FreeClassroomBuildingsResult.NotLoggedIn("教务空教室会话已失效，请重新绑定")
                }
                val rows = parseJsonObject(resp.body)?.sectionRows("jxlcx")
                val buildings = FreeClassroomParser.parseBuildings(rows)
                if (buildings.isEmpty()) {
                    return@withContext FreeClassroomBuildingsResult.Error("教务未返回教学楼列表")
                }
                return@withContext FreeClassroomBuildingsResult.Success(buildings)
            } catch (e: IOException) {
                return@withContext FreeClassroomBuildingsResult.NetworkError("无法连接教务系统，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "fetchFreeClassroomBuildings failed", e)
                return@withContext FreeClassroomBuildingsResult.Error("教学楼列表加载失败")
            }
        }
        FreeClassroomBuildingsResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
    }

    override suspend fun fetchFreeClassrooms(
        dateKey: String,
        building: CampusBuilding,
    ): FreeClassroomQueryResult = withContext(Dispatchers.IO) {
        attempt@ for (force in listOf(false, true)) {
            val login = if (force) verifyCredential(PortalService.JWXT)
            else ensureLoggedIn(PortalService.JWXT)
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.CredentialInvalid -> FreeClassroomQueryResult.NotLoggedIn(login.message)
                    is PortalLoginResult.NetworkError -> FreeClassroomQueryResult.NetworkError(login.message)
                    is PortalLoginResult.LoginError -> FreeClassroomQueryResult.Error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> FreeClassroomQueryResult.NotLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                val index = follow(HttpRequest.get(KXJAS_INDEX_URL))
                if (isLoginResponse(index)) {
                    if (!force) continue@attempt
                    return@withContext FreeClassroomQueryResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
                }

                suspend fun postKxjas(name: String, form: Map<String, String>): HttpResponse = follow(
                    HttpRequest.postForm(
                        "$KXJAS_MODULE_BASE/$name.do",
                        form,
                        KXJAS_INDEX_URL,
                        origin = JWXT_BASE,
                        accept = "application/json, text/javascript, */*; q=0.01",
                    ),
                )

                val termResp = postKxjas("gjrqcxdyxnxq", mapOf("KSRQ" to dateKey, "JSRQ" to dateKey))
                if (isLoginResponse(termResp)) {
                    if (!force) continue@attempt
                    return@withContext FreeClassroomQueryResult.NotLoggedIn("教务空教室会话已失效，请重新绑定")
                }
                val termRow = parseJsonObject(termResp.body)?.sectionRows("gjrqcxdyxnxq")?.firstOrNull() as? JsonObject
                val termCode = termRow?.rawText("XQ").orEmpty()
                if (termCode.isBlank()) {
                    return@withContext FreeClassroomQueryResult.Error("该日期不在校历学期范围内（可能处于假期）")
                }
                val dash = termCode.lastIndexOf('-')
                val year = if (dash > 0) termCode.substring(0, dash) else termCode
                val term = if (dash > 0) termCode.substring(dash + 1) else ""

                val weekResp = postKxjas("rqzhzcjc", mapOf("RQ" to dateKey, "XN" to year, "XQ" to term))
                val weekSection = parseJsonObject(weekResp.body)?.section("rqzhzcjc")
                val weekObj = (weekSection?.get("rows") as? JsonArray)?.firstOrNull() as? JsonObject ?: weekSection
                val week = weekObj?.rawText("ZC")?.toIntOrNull()
                val weekday = weekObj?.rawText("XQJ")?.toIntOrNull()
                if (week == null || weekday == null) {
                    return@withContext FreeClassroomQueryResult.Error("教务未返回该日期的周次信息")
                }

                val periodsResp = postKxjas("cxjcqk", mapOf("XNXQDM" to termCode))
                val periodGroups = FreeClassroomParser.parsePeriodGroups(
                    parseJsonObject(periodsResp.body)?.sectionRows("cxjcqk"),
                )
                val maxPeriod = periodGroups.maxOfOrNull { it.end } ?: 11

                val querySetting = "[{\"name\":\"JXLDM\",\"caption\":\"教学楼代码\",\"builder\":\"equal\",\"linkOpt\":\"AND\",\"value\":${jsonString(building.code)}}]"
                val roomsResp = postKxjas(
                    "cxjsqk",
                    mapOf(
                        "XNXQDM" to termCode,
                        "ZC" to week.toString(),
                        "XQ" to weekday.toString(),
                        "RQ" to dateKey,
                        "querySetting" to querySetting,
                        "*order" to "+LC,+JASMC",
                        "pageSize" to "1000",
                        "pageNumber" to "1",
                    ),
                )
                if (isLoginResponse(roomsResp)) {
                    if (!force) continue@attempt
                    return@withContext FreeClassroomQueryResult.NotLoggedIn("教务空教室会话已失效，请重新绑定")
                }
                val classrooms = FreeClassroomParser.parseClassrooms(
                    parseJsonObject(roomsResp.body)?.sectionRows("cxjsqk"),
                    maxPeriod = maxPeriod,
                )
                return@withContext FreeClassroomQueryResult.Success(
                    FreeClassroomDayData(
                        date = dateKey,
                        termCode = termCode,
                        week = week,
                        weekday = weekday,
                        periodGroups = periodGroups,
                        building = building,
                        classrooms = classrooms,
                    ),
                )
            } catch (e: IOException) {
                return@withContext FreeClassroomQueryResult.NetworkError("无法连接教务系统，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "fetchFreeClassrooms failed", e)
                return@withContext FreeClassroomQueryResult.Error("空教室查询失败")
            }
        }
        FreeClassroomQueryResult.NotLoggedIn("教务系统登录状态已失效，请重新绑定")
    }

    override suspend fun fetchInnovationCredit(): InnovationCreditResult = withContext(Dispatchers.IO) {
        attempt@ for (force in listOf(false, true)) {
            val login = if (force) verifyCredential(PortalService.CXYJY)
            else ensureLoggedIn(PortalService.CXYJY)
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.CredentialInvalid -> InnovationCreditResult.NotLoggedIn(login.message)
                    is PortalLoginResult.NetworkError -> InnovationCreditResult.NetworkError(login.message)
                    is PortalLoginResult.LoginError -> InnovationCreditResult.Error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> InnovationCreditResult.NotLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                // 三步换票：统一认证落地页 -> 提交防伪令牌完成登录 -> 访问子系统换取 cxxf 会话
                val landingPage = follow(HttpRequest.get(login.landingUrl))
                if (isLoginResponse(landingPage)) {
                    if (!force) continue@attempt
                    return@withContext InnovationCreditResult.NotLoggedIn("双创平台登录已失效，请重新绑定")
                }
                val token = Regex("""name="__RequestVerificationToken"[^>]*value="([^"]+)"""")
                    .find(landingPage.body)?.groupValues?.getOrNull(1)
                if (!token.isNullOrBlank()) {
                    val completeResp = follow(
                        HttpRequest.postForm(
                            "$CXCYJY_PLATFORM_BASE/HomePage/UnifiedAuthenticationLogin",
                            mapOf("__RequestVerificationToken" to token),
                            landingPage.url,
                            origin = "https://cxcyjy.nuist.edu.cn",
                            accept = "application/json, text/javascript, */*; q=0.01",
                        ),
                    )
                    val completeJson = parseJsonObject(completeResp.body)
                    val redirectUrl = (completeJson?.get("Data") as? JsonObject)?.rawText("RedirectUrl").orEmpty()
                    if (redirectUrl.isNotBlank()) {
                        val resolved = if (redirectUrl.startsWith("http")) redirectUrl
                        else "$CXCYJY_PLATFORM_BASE/${redirectUrl.trimStart('/')}"
                        follow(HttpRequest.get(resolved))
                    }
                }

                // 换票进入双创学分子系统 cxxf.nuist.edu.cn
                val hop = request(
                    HttpRequest.get(
                        "$CXCYJY_PLATFORM_BASE/System/Platform/AccessSubsystem/$CXXF_SUBSYSTEM_ID",
                        referer = "$CXCYJY_PLATFORM_BASE/",
                    ),
                )
                val hopLocation = hop.headers["location"]
                if (hop.status in 300..399 && !hopLocation.isNullOrBlank()) {
                    val nextUri = URI(hop.url).resolve(hopLocation).toString()
                    follow(HttpRequest.get(nextUri, referer = "$CXCYJY_PLATFORM_BASE/"))
                }

                val summaryResp = follow(
                    HttpRequest.get(
                        "$CXXF_BASE/XueFen/SummaryQuery/Index",
                        accept = "text/html,application/xhtml+xml",
                    ),
                )
                val detailResp = follow(
                    HttpRequest.get(
                        "$CXXF_BASE/XueFen/Summary/Index?PageSize=200",
                        accept = "text/html,application/xhtml+xml",
                    ),
                )
                if (isLoginResponse(summaryResp) || isLoginResponse(detailResp)) {
                    if (!force) continue@attempt
                    return@withContext InnovationCreditResult.NotLoggedIn("双创学分系统登录状态已失效，请重新绑定")
                }

                val snapshot = InnovationCreditParser.parse(
                    summaryHtml = summaryResp.body,
                    detailHtml = detailResp.body,
                    fetchedAtMillis = kotlin.time.Clock.System.now().toEpochMilliseconds(),
                )
                if (snapshot == null) {
                    if (!force) continue@attempt
                    return@withContext InnovationCreditResult.Error("双创学分页面未返回预期表格")
                }
                return@withContext InnovationCreditResult.Success(snapshot)
            } catch (e: IOException) {
                return@withContext InnovationCreditResult.NetworkError("无法连接双创学分平台，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "fetchInnovationCredit failed", e)
                return@withContext InnovationCreditResult.Error("双创学分读取失败")
            }
        }
        InnovationCreditResult.NotLoggedIn("双创平台登录状态已失效，请重新绑定")
    }

    override suspend fun fetchLibraryLoans(page: Int): LibraryLoansResult = withContext(Dispatchers.IO) {
        for (force in listOf(false, true)) {
            when (val loginResult = login(PortalService.LIBRARY, force = force)) {
                is PortalLoginResult.Success -> Unit
                is PortalLoginResult.CredentialInvalid -> return@withContext LibraryLoansResult.NotLoggedIn(loginResult.message)
                is PortalLoginResult.NetworkError -> return@withContext LibraryLoansResult.NetworkError(loginResult.message)
                is PortalLoginResult.LoginError -> return@withContext LibraryLoansResult.Error(loginResult.message)
                is PortalLoginResult.MultiFactorRequired -> return@withContext LibraryLoansResult.NotLoggedIn("新设备登录需要短信验证")
            }
            try {
                val csrfToken = cookies["CSRF-TOKEN"]?.let {
                    runCatching { URLDecoder.decode(it, StandardCharsets.UTF_8.name()) }.getOrDefault(it)
                }
                val headers = buildMap {
                    put("X-Hw-Lang", "zh_CN")
                    put("X-Hw-explorer", "m")
                    if (!csrfToken.isNullOrBlank()) put("X-CSRF-TOKEN", csrfToken)
                }
                val url = "https://elib.nuist.edu.cn/meta-local/opac/users/loans?page=$page&pageSize=20"
                val resp = request(
                    HttpRequest(
                        method = "GET",
                        url = url,
                        accept = "application/json",
                        extraHeaders = headers,
                    ),
                )
                if (isLoginResponse(resp)) {
                    if (!force) continue
                    return@withContext LibraryLoansResult.NotLoggedIn("图书馆读者登录已失效，请重新绑定")
                }
                val parsed = com.wild0408.nanxinshiguang.feature.library.data.LibraryParser.parseLoansPage(resp.body)
                if (parsed == null) {
                    if (!force) continue
                    return@withContext LibraryLoansResult.Error("图书馆借阅接口返回了异常格式")
                }
                return@withContext LibraryLoansResult.Success(parsed)
            } catch (e: IOException) {
                return@withContext LibraryLoansResult.NetworkError("无法连接图书馆服务器，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "fetchLibraryLoans failed", e)
                return@withContext LibraryLoansResult.Error("借阅记录读取失败")
            }
        }
        LibraryLoansResult.NotLoggedIn("图书馆读者登录已失效，请重新绑定")
    }

    override suspend fun authorizePortalQr(qrUrl: String): PortalQrScanResult = withContext(Dispatchers.IO) {
        val uuid = PortalQrHelper.extractNuistQrUuid(qrUrl)
            ?: return@withContext PortalQrScanResult.Error("请扫描南信大统一身份认证电脑端的登录二维码")
        val serviceUrl = PortalQrHelper.buildQrLoginServiceUrl(uuid)

        when (val loginRes = login(PortalService.AUTH_SERVER, force = true)) {
            is PortalLoginResult.Success -> {
                syncCookiesToWebView()
                PortalQrScanResult.ReadyToConfirm(
                    uuid = uuid,
                    landedUrl = serviceUrl,
                    landedHtml = "",
                    confirmSpec = null,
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
                val resp = if (spec.method.equals("GET", ignoreCase = true)) {
                    follow(HttpRequest.get(spec.actionUrl, referer = referer))
                } else {
                    follow(HttpRequest.postForm(spec.actionUrl, spec.fields, referer = referer))
                }
                if (resp.status in 200..399 && !resp.url.contains(LOGIN_PATH, ignoreCase = true)) {
                    PortalQrConfirmResult.Success("已确认电脑端登录")
                } else {
                    PortalQrConfirmResult.Error("确认登录失败（HTTP ${resp.status}）")
                }
            } catch (e: IOException) {
                PortalQrConfirmResult.Error("网络连接异常，请重试")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "confirmPortalQr failed", e)
                PortalQrConfirmResult.Error("确认登录失败，请重试")
            }
        }

    override suspend fun sendMultiFactorCode(): PortalMultiFactorResult = withContext(Dispatchers.IO) {
        val ctx = multiFactorContext
            ?: return@withContext PortalMultiFactorResult.Error("当前不在多因素校验流程中，请重新登录")
        try {
            val resp = request(
                HttpRequest.postForm(
                    url = "$AUTH_SERVER/authserver/dynamicCode/getDynamicCodeByReauth.do",
                    form = mapOf(
                        "userName" to ctx.userId,
                        "authCodeTypeName" to ctx.authCodeTypeName,
                    ),
                    referer = ctx.challengeUrl,
                    origin = AUTH_SERVER,
                ),
            )
            val obj = parseJsonObject(resp.body)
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
            AppLog.w(LOG_TAG, "sendMultiFactorCode network error", e)
            PortalMultiFactorResult.NetworkError("网络连接异常，请检查网络后重试")
        } catch (e: Exception) {
            AppLog.e(LOG_TAG, "sendMultiFactorCode failed", e)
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
            val resp = request(
                HttpRequest.postForm(
                    url = "$AUTH_SERVER/authserver/reAuthCheck/reAuthSubmit.do",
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
                    origin = AUTH_SERVER,
                ),
            )
            val obj = parseJsonObject(resp.body)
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
                        follow(
                            HttpRequest.get(
                                "$AUTH_SERVER$LOGIN_PATH?service=${encodeService(service)}",
                            ),
                            stopAtTicket = false,
                        )
                    }
                }
                PortalMultiFactorResult.Verified(
                    obj["msg"]?.jsonPrimitive?.contentOrNull ?: "验证通过",
                )
            } else {
                PortalMultiFactorResult.Rejected(
                    obj["msg"]?.jsonPrimitive?.contentOrNull ?: "验证码错误，请重新输入",
                )
            }
        } catch (e: IOException) {
            AppLog.w(LOG_TAG, "submitMultiFactorCode network error", e)
            PortalMultiFactorResult.NetworkError("网络连接异常，请检查网络后重试")
        } catch (e: Exception) {
            AppLog.e(LOG_TAG, "submitMultiFactorCode failed", e)
            PortalMultiFactorResult.Error("校验失败，请重试")
        }
    }

    private fun importPersistentCookiesFromWebView() {
        val volatileNames = setOf("JSESSIONID", "CASTGC", "MOD_AUTH_CAS", "route")
        runCatching {
            val cm = android.webkit.CookieManager.getInstance()
            listOf(AUTH_SERVER, "$AUTH_SERVER$LOGIN_PATH").forEach { url ->
                cm.getCookie(url).orEmpty()
                    .split(';')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { pair ->
                        val parts = pair.split('=', limit = 2)
                        if (parts.size == 2) {
                            val name = parts[0].trim()
                            val value = parts[1].trim()
                            if (name.isNotBlank() &&
                                volatileNames.none { it.equals(name, ignoreCase = true) } &&
                                !cookies.containsKey(name)
                            ) {
                                cookies[name] = value
                            }
                        }
                    }
            }
        }
    }

    private suspend fun ensureBrowserFingerprint() {
        if (cookies.keys.any { it.equals(PortalDeviceFingerprint.COOKIE_NAME, ignoreCase = true) }) return
        runCatching {
            val bfp = PortalDeviceFingerprint.compute()
            val url = "${PortalDeviceFingerprint.BFP_INFO_URL}?bfp=$bfp&_=${System.currentTimeMillis()}"
            request(HttpRequest.get(url, referer = "$AUTH_SERVER$LOGIN_PATH"))
            if (cookies.keys.none { it.equals(PortalDeviceFingerprint.COOKIE_NAME, ignoreCase = true) }) {
                cookies[PortalDeviceFingerprint.COOKIE_NAME] = bfp
            }
        }.onFailure { e ->
            AppLog.w(LOG_TAG, "ensureBrowserFingerprint failed: ${e.message}")
        }
    }

    private fun syncCookiesToWebView() {
        runCatching {
            val cm = android.webkit.CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cookies.forEach { (k, v) ->
                cm.setCookie(ORIGIN, "$k=$v; Path=/")
            }
            cm.flush()
        }
    }

    override suspend fun clear(includeWebView: Boolean) {
        cookies.clear()
        if (includeWebView) android.webkit.CookieManager.getInstance().removeAllCookies(null)
    }

    private suspend fun login(service: PortalService, force: Boolean): PortalLoginResult =
        withContext(Dispatchers.IO) {
            val bundle = (repository.state.value as? PortalBindingState.Bound)?.bundle
                ?: return@withContext PortalLoginResult.CredentialInvalid("尚未绑定统一门户")
            try {
                if (force) cookies.clear()
                importPersistentCookiesFromWebView()
                ensureBrowserFingerprint()
                val loginUrl = "$AUTH_SERVER$LOGIN_PATH?service=${encodeService(service.landingUrl)}"
                val stopAtBookingTicket = service == PortalService.BOOKING
                val stopAtIcardJwt = service == PortalService.ICARD
                val stopAtVpnCookie = service == PortalService.VPN_CONTROLLER
                val loginPage = follow(
                    HttpRequest.get(loginUrl),
                    stopAtTicket = stopAtBookingTicket,
                    stopAtIcardJwt = stopAtIcardJwt,
                    stopAtVpnCookie = stopAtVpnCookie,
                )
                AppLog.d(LOG_TAG, "login page status=${loginPage.status} redirected=${!loginPage.url.contains(LOGIN_PATH)}")
                if (loginPage.status >= 400) {
                    return@withContext PortalLoginResult.LoginError("统一门户认证页返回 HTTP ${loginPage.status}")
                }
                if (!loginPage.url.contains(LOGIN_PATH)) {
                    return@withContext PortalLoginResult.Success(loginPage.url)
                }

                val execution = Regex("name=[\\\"']execution[\\\"'][^>]*value=[\\\"']([^\\\"']+)", RegexOption.IGNORE_CASE)
                    .find(loginPage.body)?.groupValues?.getOrNull(1)?.let(::unescapeHtml) ?: "e1s1"

                val assertion = requestAssertion(bundle, loginUrl)
                val request = assertion["result"]?.jsonObject?.get("request")?.jsonObject
                    ?: assertion["datas"]?.jsonObject?.get("request")?.jsonObject
                    ?: return@withContext classifyCredential(assertion)
                val requestId = request["requestId"]?.jsonPrimitive?.content
                    ?.takeIf { it.isNotBlank() }
                    ?: return@withContext classifyCredential(assertion)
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
                val submitted = request(HttpRequest.postForm(loginUrl, form, loginUrl))
                if (submitted.status !in 300..399) {
                    return@withContext if (submitted.status == 401 || submitted.status == 403) {
                        PortalLoginResult.CredentialInvalid("统一门户拒绝了通行密钥，请重新绑定")
                    } else {
                        PortalLoginResult.LoginError("登录未返回重定向（HTTP ${submitted.status}）")
                    }
                }
                val location = submitted.headers["location"]
                    ?: return@withContext PortalLoginResult.LoginError("登录重定向缺少 Location")
                val redirectUrl = URI(loginUrl).resolve(location).toString()
                if (isMultiFactorUrl(redirectUrl)) {
                    return@withContext enterMultiFactor(
                        challengeUrl = redirectUrl,
                        service = service.landingUrl,
                    )
                }
                if (service == PortalService.AUTH_SERVER) {
                    // 测试登录只需要确认 CAS 接受了断言；不再访问一个可能
                    // 暂停或仅校内可达的业务站点，避免把网络问题误报成凭据失效。
                    return@withContext PortalLoginResult.Success(
                        URI(loginUrl).resolve(location).toString(),
                    )
                }
                if (stopAtBookingTicket && (containsTicket(redirectUrl) || redirectUrl.startsWith("http://", ignoreCase = true))) {
                    // 场馆预约站点仅支持 HTTP：拿到一次性 CAS ticket 后立刻交回 Ktor CIO 客户端，
                    // 绝不经由 HttpURLConnection 访问明文 URL，以免触发全局 NetworkSecurityPolicy。
                    return@withContext PortalLoginResult.Success(redirectUrl)
                }
                val landed = follow(
                    HttpRequest.get(URI(loginUrl).resolve(location).toString()),
                    stopAtTicket = service == PortalService.ICARD || stopAtBookingTicket,
                    stopAtVpnCookie = stopAtVpnCookie,
                )
                if (isMultiFactorUrl(landed.url)) {
                    return@withContext enterMultiFactor(
                        challengeUrl = landed.url,
                        service = service.landingUrl,
                    )
                }
                if (landed.url.contains(LOGIN_PATH)) {
                    PortalLoginResult.LoginError("登录后又跳回认证页，请检查服务地址")
                } else {
                    PortalLoginResult.Success(landed.url)
                }
            } catch (e: CredentialException) {
                AppLog.w(LOG_TAG, "credential rejected: ${e.message}")
                PortalLoginResult.CredentialInvalid(e.message ?: "通行密钥已失效")
            } catch (e: IOException) {
                AppLog.w(LOG_TAG, "network error: ${e::class.simpleName}: ${e.message}")
                PortalLoginResult.NetworkError("无法连接统一门户，请检查网络")
            } catch (e: Exception) {
                AppLog.e(LOG_TAG, "portal login failed: ${e::class.simpleName}: ${e.message}", e)
                PortalLoginResult.LoginError(e.message ?: "统一门户登录失败（${e::class.simpleName ?: "未知错误"}）")
            }
        }

    private suspend fun requestAssertion(bundle: com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle, loginUrl: String): JsonObject {
        val response = request(
            HttpRequest.postJson(
                "$AUTH_SERVER$ASSERTION_PATH",
                "{\"userId\":${jsonString(bundle.userId)},\"id\":${jsonString(bundle.anonBiometricsId)}}",
                loginUrl,
            )
        )
        if (response.status >= 400) {
            throw CredentialException("门户断言请求失败（HTTP ${response.status}）")
        }
        val body = json.parseToJsonElement(response.body).jsonObject
        AppLog.d(
            LOG_TAG,
            "startAssertion status=${response.status} hasResult=${body["result"] != null} hasDatas=${body["datas"] != null} hasMessage=${body["message"] != null}",
        )
        if (body["success"]?.jsonPrimitive?.content == "false") throw CredentialException(body["message"]?.jsonPrimitive?.content ?: "门户拒绝了凭据")
        return body
    }

    private fun makeAssertion(
        bundle: com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle,
        request: JsonObject,
    ): JsonObject {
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
        val clientData = "{\"type\":\"webauthn.get\",\"challenge\":${jsonString(challenge)},\"origin\":${jsonString(ORIGIN)},\"crossOrigin\":false}"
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

    private fun sign(pem: String, data: ByteArray): ByteArray {
        val encoded = pem.replace(Regex("-----BEGIN [^-]+-----|-----END [^-]+-----|\\s"), "")
        val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(Base64.decode(encoded, Base64.DEFAULT)))
        return Signature.getInstance("SHA256withECDSA").apply {
            initSign(key)
            update(data)
        }.sign()
    }

    private suspend fun follow(
        initial: HttpRequest,
        stopAtTicket: Boolean = false,
        stopAtIcardJwt: Boolean = false,
        stopAtVpnCookie: Boolean = false,
    ): HttpResponse {
        var response = request(initial)
        // 去重键使用**完整 URL（含 query）**。
        //
        // 不能用「去掉 query 的路径」：实测双创换票就是靠 query 推进的——
        //   UnifiedAuthenticationLogin?ticket=x → UnifiedAuthenticationLogin → ...Redirect → 200
        // 三者路径前缀相同但含义不同，按路径去重会把正常流程误判成环，
        // 导致触发多余的 force 重登（实测多花约 1 秒）。
        //
        // 而真正的死循环（URL 一字不差地重复）依然能被拦下。
        val visited = HashSet<String>()
        visited.add(response.url)
        repeat(10) {
            if (response.status !in 300..399) return response
            val location = response.headers["location"] ?: return response
            val rawNextUrl = URI(response.url).resolve(location).toString()
            val nextUrl = normalizeLeakedInternalRedirect(response.url, rawNextUrl)
            if (stopAtVpnCookie &&
                nextUrl.contains("/enlink/", ignoreCase = true) &&
                !cookies["clientInfo"].isNullOrBlank() &&
                !cookies["ENSSESSIONID"].isNullOrBlank()
            ) {
                // callback/cas 返回 302 到 SPA 空壳页时，控制器会话 Cookie 已下发完毕，
                // 无需再多跑一次前端空壳页面 GET（省掉 ~800ms）。
                AppLog.d(LOG_TAG, "captured vpn controller session cookie before SPA landing")
                return response.copy(url = nextUrl)
            }
            if ((stopAtTicket && containsTicket(nextUrl)) || (stopAtIcardJwt && containsIcardJwt(nextUrl))) {
                AppLog.d(LOG_TAG, "captured service ticket before final landing")
                return response.copy(url = nextUrl)
            }
            if (!visited.add(nextUrl)) {
                // 同一 URL 再次出现：继续跟随也不会改变结果，交给调用方判定登录态。
                AppLog.d(LOG_TAG, "redirect loop detected at ${nextUrl.substringBefore('?')}, stop following")
                return response.copy(url = nextUrl)
            }
            AppLog.d(LOG_TAG, "redirect location=" + nextUrl.substringBefore('?') + " queryKeys=" + queryKeys(nextUrl))
            response = request(HttpRequest.get(nextUrl))
        }
        return response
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
        val page = runCatching { follow(HttpRequest.get(challengeUrl)) }.getOrNull()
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

    private fun containsTicket(url: String): Boolean =
        runCatching {
            val decoded = URLDecoder.decode(url, StandardCharsets.UTF_8.name())
            Regex("(?:[?&#]|%3f|%26)(?:ticket|synjones-auth)(?:=|%3d)", RegexOption.IGNORE_CASE).containsMatchIn(decoded)
        }.getOrDefault(false)

    private fun containsIcardJwt(url: String): Boolean =
        runCatching {
            val decoded = URLDecoder.decode(url, StandardCharsets.UTF_8.name())
            Regex("(?:[?&#]|%3f|%26)synjones-auth(?:=|%3d)", RegexOption.IGNORE_CASE).containsMatchIn(decoded)
        }.getOrDefault(false)

    /**
     * 一卡通反向代理偶发在 302 Location 中泄漏上游内网明文地址（如 http://172.16.39.83:60021/cas/callback/wisedu），
     * 若直接跟随会被 Android 全局禁明文策略拦截；此处将其规范回公网 HTTPS 入口。
     */
    private fun normalizeLeakedInternalRedirect(currentUrl: String, nextUrl: String): String =
        runCatching {
            val currentUri = URI(currentUrl)
            val nextUri = URI(nextUrl)
            val isFromIcard = currentUri.host.equals("icard.nuist.edu.cn", ignoreCase = true)
            val host = nextUri.host.orEmpty()
            val isPrivateHttp = nextUri.scheme.equals("http", ignoreCase = true) &&
                (host.startsWith("172.") || host.startsWith("10.") || host.startsWith("192.168."))
            if (!isFromIcard || !isPrivateHttp) return nextUrl

            val rawPath = nextUri.rawPath.orEmpty()
            val normalizedPath = if (rawPath.startsWith("/cas/")) "/berserker-auth$rawPath" else rawPath
            val querySuffix = nextUri.rawQuery?.let { "?$it" }.orEmpty()
            val fragmentSuffix = nextUri.rawFragment?.let { "#$it" }.orEmpty()
            val rewritten = "https://icard.nuist.edu.cn$normalizedPath$querySuffix$fragmentSuffix"
            AppLog.w(LOG_TAG, "rewrote leaked icard internal redirect -> https://icard.nuist.edu.cn$normalizedPath")
            rewritten
        }.getOrDefault(nextUrl)

    private fun queryKeys(url: String): String =
        runCatching {
            URI(url).rawQuery.orEmpty().split('&')
                .mapNotNull { it.substringBefore('=').takeIf(String::isNotBlank) }
                .joinToString(",")
                .ifBlank { "-" }
        }.getOrDefault("?")

    private fun isLoginResponse(response: HttpResponse): Boolean =
        response.status == 401 || response.status == 403 ||
            response.url.contains("/authserver/login", ignoreCase = true) ||
            response.body.contains("name=\"execution\"", ignoreCase = true) &&
            response.body.contains("authserver/login", ignoreCase = true)

    private fun isLaborLoginResponse(response: HttpResponse): Boolean =
        response.status == 401 || response.status == 403 ||
            response.url.contains("/AuthServer/Login", ignoreCase = true) ||
            response.url.contains("/UnifiedAuth", ignoreCase = true) ||
            response.body.contains("统一身份认证登录")

    private suspend fun request(request: HttpRequest): HttpResponse {
        val connection = openCampusAware(request.url)
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 30_000
        connection.readTimeout = 30_000
        connection.requestMethod = request.method
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept-Encoding", "identity")
        connection.setRequestProperty("Accept", request.accept)
        if (request.requestedWith) {
            connection.setRequestProperty("X-Requested-With", "XMLHttpRequest")
        }
        if (request.upgradeInsecureRequests) {
            connection.setRequestProperty("Upgrade-Insecure-Requests", "1")
        }
        if (cookies.isNotEmpty()) {
            connection.setRequestProperty(
                "Cookie",
                cookies.entries.joinToString("; ") { "${it.key}=${it.value}" },
            )
        }
        request.referer?.let { connection.setRequestProperty("Referer", it) }
        request.origin?.let { connection.setRequestProperty("Origin", it) }
        request.extraHeaders.forEach { (k, v) -> connection.setRequestProperty(k, v) }
        if (request.body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", request.contentType)
            connection.outputStream.use { it.write(request.body.toByteArray(StandardCharsets.UTF_8)) }
        }
        val status = connection.responseCode
        connection.headerFields.entries
            .firstOrNull { it.key?.equals("Set-Cookie", ignoreCase = true) == true }
            ?.value
            .orEmpty()
            .forEach { raw ->
                raw.substringBefore(';')
                    .split('=', limit = 2)
                    .takeIf { it.size == 2 }
                    ?.let { cookies[it[0]] = it[1] }
            }
        val stream = if (status >= 400) connection.errorStream else connection.inputStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val headers = connection.headerFields.entries.mapNotNull { (key, values) -> key?.lowercase()?.let { it to values.firstOrNull().orEmpty() } }.toMap()
        AppLog.d(LOG_TAG, "http ${request.method} ${request.url.substringBefore('?')} -> $status location=${headers["location"] != null}")
        return HttpResponse(status, body, headers, connection.url.toString())
    }

    /**
     * 按域名决定是否走校园 VPN。
     *
     * 只有双创相关域（`cxxf` / `cxcyjy`）需要校内网络；其余门户请求保持直连，
     * 避免登录等环节被隧道拖慢或引入额外故障点。
     */
    /**
     * 按域名决定是否走校园 VPN。
     *
     * **只放行双创的两个内容域**（`cxxf` 学分系统、`cxcyjy` 换票平台）。
     *
     * 绝不能像通用规则那样「凡是 *.nuist.edu.cn 都走隧道」：CAS 登录需要访问
     * `authserver.nuist.edu.cn`，而建立隧道又必须先完成 CAS 登录，
     * 两者会互相等待形成死锁（实测表现为界面一直加载、日志里连一条 HTTP 记录都没有）。
     */
    private suspend fun openCampusAware(url: String): HttpURLConnection {
        val host = runCatching { URL(url).host }.getOrNull().orEmpty()
        // 路由判定统一由 CampusRoutePolicy 决定，避免与公告/图书馆出现两套白名单。
        if (!com.wild0408.nanxinshiguang.core.network.CampusRoutePolicy.needsTunnel(host)) {
            return URL(url).openConnection() as HttpURLConnection
        }
        // 防重入：建立隧道的过程中会回调 CAS 登录（经由本类发起请求）。
        // 若此时再次走隧道就会自锁，因此同一线程内的隧道建立期一律直连。
        if (!establishingTunnel.compareAndSet(false, true)) {
            return URL(url).openConnection() as HttpURLConnection
        }
        try {
            val gateway = campusVpnGatewayProvider?.invoke()
                ?: return URL(url).openConnection() as HttpURLConnection
            val detector = campusNetworkDetectorProvider?.invoke()
                ?: return URL(url).openConnection() as HttpURLConnection
            return com.wild0408.nanxinshiguang.core.network.CampusRequest.openConnection(
                url = url,
                gateway = gateway,
                detector = detector,
                timeoutMs = 30_000,
            )
        } finally {
            establishingTunnel.set(false)
        }
    }

    private fun classifyCredential(body: JsonObject): Nothing {
        val message = body["message"]?.jsonPrimitive?.content
        throw CredentialException(message ?: "服务器未返回断言参数")
    }

    private fun parseJsonObject(body: String): JsonObject? =
        runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()

    private fun JsonObject.section(name: String): JsonObject? =
        ((this["datas"] as? JsonObject)?.get(name) as? JsonObject)

    private fun JsonObject.sectionRows(name: String): JsonArray? =
        section(name)?.get("rows") as? JsonArray

    private fun JsonObject.text(vararg keys: String): String? = keys.asSequence()
        .mapNotNull { key ->
            sequenceOf("${key}_DISPLAY", key).mapNotNull { candidate ->
                runCatching { this[candidate]?.jsonPrimitive?.content?.trim() }.getOrNull()
            }.firstOrNull { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        }
        .firstOrNull()

    private fun JsonObject.rawText(vararg keys: String): String? = keys.asSequence()
        .mapNotNull { key ->
            runCatching { this[key]?.jsonPrimitive?.content?.trim() }.getOrNull()
        }
        .firstOrNull { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

    private fun JsonObject.toImportCourse(): CourseImportExport.ImportCourseJsonModel? {
        // 解析规则已抽到 commonMain 的 parsePortalCourseRow，便于在 commonTest 覆盖边界。
        val row = parsePortalCourseRow(this) ?: return null
        return CourseImportExport.ImportCourseJsonModel(
            id = null,
            name = row.name,
            teacher = row.teacher,
            position = row.position,
            day = row.day,
            startSection = row.startSection,
            endSection = row.endSection,
            weeks = row.weeks,
        )
    }

    private fun defaultNuistTimeSlots(): List<CourseImportExport.TimeSlotJsonModel> = listOf(
        CourseImportExport.TimeSlotJsonModel(1, "08:00", "08:45"),
        CourseImportExport.TimeSlotJsonModel(2, "08:55", "09:40"),
        CourseImportExport.TimeSlotJsonModel(3, "10:10", "10:55"),
        CourseImportExport.TimeSlotJsonModel(4, "11:05", "11:50"),
        CourseImportExport.TimeSlotJsonModel(5, "13:45", "14:30"),
        CourseImportExport.TimeSlotJsonModel(6, "14:40", "15:25"),
        CourseImportExport.TimeSlotJsonModel(7, "15:55", "16:40"),
        CourseImportExport.TimeSlotJsonModel(8, "16:50", "17:35"),
        CourseImportExport.TimeSlotJsonModel(9, "18:45", "19:30"),
        CourseImportExport.TimeSlotJsonModel(10, "19:40", "20:25"),
        CourseImportExport.TimeSlotJsonModel(11, "20:35", "21:20"),
        CourseImportExport.TimeSlotJsonModel(12, "21:25", "22:00"),
    )

    private fun JsonObject?.stringValue(key: String): String =
        this?.get(key)?.jsonPrimitive?.content?.trim().orEmpty()

    private data class HttpRequest(
        val method: String,
        val url: String,
        val body: String? = null,
        val contentType: String = "",
        val referer: String? = null,
        val origin: String? = null,
        val accept: String = "*/*",
        val requestedWith: Boolean = false,
        val upgradeInsecureRequests: Boolean = false,
        val extraHeaders: Map<String, String> = emptyMap(),
    ) {
        companion object {
            fun get(
                url: String,
                referer: String? = null,
                accept: String = "text/html,application/xhtml+xml",
            ) = HttpRequest("GET", url, referer = referer, accept = accept)
            fun getJson(url: String) = HttpRequest("GET", url, accept = "application/json")
            fun postJson(url: String, body: String, referer: String) = HttpRequest("POST", url, body, "application/json;charset=utf-8", referer, ORIGIN, "application/json, text/javascript, */*; q=0.01", requestedWith = true)
            fun postForm(
                url: String,
                form: Map<String, String?>,
                referer: String,
                origin: String = ORIGIN,
                accept: String = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            ) = HttpRequest(
                "POST",
                url,
                form.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value.orEmpty())}" },
                "application/x-www-form-urlencoded; charset=UTF-8",
                referer,
                origin,
                accept,
                requestedWith = true,
            )
            private fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
        }
    }

    private data class HttpResponse(val status: Int, val body: String, val headers: Map<String, String>, val url: String)
    private class CredentialException(message: String) : IOException(message)

    private fun jsonString(value: String) = Json.encodeToString(value)
    private fun sha256(value: ByteArray) = MessageDigest.getInstance("SHA-256").digest(value)
    private fun base64Url(value: ByteArray) = Base64.encodeToString(value, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    private fun encodeService(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("%3A", ":").replace("%2F", "/")
    private fun unescapeHtml(value: String) = value.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x2F;", "/")
}

fun createPortalSession(
    repository: PortalCredentialRepository,
    campusVpnGatewayProvider: (() -> com.wild0408.nanxinshiguang.core.network.CampusVpnGateway?)? = null,
    campusNetworkDetectorProvider: (() -> com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector?)? = null,
): PortalSession = AndroidPortalSession(repository).apply {
    this.campusVpnGatewayProvider = campusVpnGatewayProvider
    this.campusNetworkDetectorProvider = campusNetworkDetectorProvider
}
