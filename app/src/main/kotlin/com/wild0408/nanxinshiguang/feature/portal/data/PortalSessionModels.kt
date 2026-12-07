package com.wild0408.nanxinshiguang.feature.portal.data

import android.content.Context
import com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.FreeClassroomDayData
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import com.wild0408.nanxinshiguang.feature.library.data.LibraryLoanItem
import com.wild0408.nanxinshiguang.feature.library.data.LibraryPage
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport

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

fun createPortalSession(
    repository: PortalCredentialRepository,
    campusVpnGatewayProvider: (() -> CampusVpnGateway?)? = null,
    campusNetworkDetectorProvider: (() -> CampusNetworkDetector?)? = null,
    context: Context? = null,
    secureCrypto: SecureCrypto? = null,
): PortalSession {
    val castgcStore = if (context != null && secureCrypto != null) {
        PortalCastgcStore(context = context, secureCrypto = secureCrypto)
    } else {
        null
    }
    return AndroidPortalSession(
        repository = repository,
        castgcStore = castgcStore,
    ).apply {
        this.campusVpnGatewayProvider = campusVpnGatewayProvider
        this.campusNetworkDetectorProvider = campusNetworkDetectorProvider
    }
}
