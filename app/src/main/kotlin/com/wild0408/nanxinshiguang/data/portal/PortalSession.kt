package com.wild0408.nanxinshiguang.data.portal

import com.wild0408.nanxinshiguang.data.repository.PortalCredentialRepository
import com.wild0408.nanxinshiguang.data.model.PortalUserProfile
import com.wild0408.nanxinshiguang.data.model.AcademicSummary
import com.wild0408.nanxinshiguang.data.model.CampusBuilding
import com.wild0408.nanxinshiguang.data.model.CourseImportExport
import com.wild0408.nanxinshiguang.data.model.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.data.model.FreeClassroomDayData
import com.wild0408.nanxinshiguang.data.model.GradeRecord
import com.wild0408.nanxinshiguang.data.model.InnovationCreditSnapshot
import com.wild0408.nanxinshiguang.data.model.LaborScore
import com.wild0408.nanxinshiguang.data.model.LibraryLoanItem
import com.wild0408.nanxinshiguang.data.model.LibraryPage

enum class PortalService(val landingUrl: String) {
    AUTH_SERVER("https://authserver.nuist.edu.cn/authserver/index"),
    JWXT("https://jwxt.nuist.edu.cn/jwapp/sys/emaphome/portal/index.do"),
    ICARD("https://icard.nuist.edu.cn/berserker-auth/cas/callback/wisedu?redirectUrl=https%3A%2F%2Ficard.nuist.edu.cn%2Fplat-pc%2F%3Fname%3DloginTransit"),
    IPORTAL("https://i.nuist.edu.cn/login"),
    CXYJY("https://cxcyjy.nuist.edu.cn/pt/HomePage/UnifiedAuthenticationLogin"),
    LABOR("https://Labor.nuist.edu.cn/UnifiedAuth/CASLogin"),
    LIBRARY("https://elib.nuist.edu.cn:443/meta-local/opac/cas/rosetta"),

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
