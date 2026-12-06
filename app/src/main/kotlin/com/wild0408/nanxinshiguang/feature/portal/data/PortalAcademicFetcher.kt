package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.FreeClassroomDayData
import com.wild0408.nanxinshiguang.feature.classroom.data.FreeClassroomParser
import com.wild0408.nanxinshiguang.feature.exam.data.ExamParseOutcome
import com.wild0408.nanxinshiguang.feature.exam.data.ExamParser
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.GradeParseResult
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditParser
import com.wild0408.nanxinshiguang.feature.grade.data.parseAcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.parseEmapGradeRecordsResult
import com.wild0408.nanxinshiguang.feature.grade.data.parseLaborScore
import com.wild0408.nanxinshiguang.feature.library.data.LibraryParser
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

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
private const val JSON_ACCEPT = "application/json, text/javascript, */*; q=0.01"

internal class PortalAcademicFetcher(
    private val repository: PortalCredentialRepository,
    private val transport: PortalHttpTransport,
    private val authenticate: suspend (PortalService, Boolean) -> PortalLoginResult,
) {

    suspend fun fetchAcademicSummary(): AcademicSummaryResult {
        val expectedStudentId = (repository.state.value as? PortalBindingState.Bound)?.bundle?.studentId
        var accountMismatch = false
        return withPortalRetry(
            service = PortalService.IPORTAL,
            tag = "academic summary",
            networkErrorMessage = "无法读取学业概览，请检查网络",
            unknownErrorMessage = "学业概览读取失败",
            expiredMessage = "信息门户未返回学业概览，请重新登录后重试",
            notLoggedIn = AcademicSummaryResult::NotLoggedIn,
            networkError = AcademicSummaryResult::NetworkError,
            error = AcademicSummaryResult::Error,
        ) { _, force ->
            val response = transport.follow(PortalHttpRequest.getJson("https://i.nuist.edu.cn/cus/jxmh/czjl?xh="))
            if (response.status >= 400 && response.status != 401 && response.status != 403) {
                return@withPortalRetry AcademicSummaryResult.Error("学业概览接口返回 HTTP ${response.status}")
            }
            if (response.status == 200 && !response.url.contains("/login", ignoreCase = true)) {
                parseAcademicSummary(
                    response.body,
                    kotlin.time.Clock.System.now().toEpochMilliseconds(),
                )?.let { summary ->
                    if (expectedStudentId == summary.studentId) {
                        return@withPortalRetry AcademicSummaryResult.Success(summary)
                    }
                    accountMismatch = true
                }
            }
            if (force) {
                AcademicSummaryResult.NotLoggedIn(
                    if (accountMismatch) "门户返回的学号与绑定账号不一致，请重新绑定"
                    else "信息门户未返回学业概览，请重新登录后重试",
                )
            } else {
                null
            }
        }
    }

    suspend fun fetchGrades(): GradeQueryResult = withPortalRetry(
        service = PortalService.JWXT,
        tag = "grade",
        networkErrorMessage = "无法连接教务系统，请检查网络",
        unknownErrorMessage = "成绩读取失败",
        expiredMessage = "教务系统登录状态已失效，请重新绑定",
        notLoggedIn = GradeQueryResult::NotLoggedIn,
        networkError = GradeQueryResult::NetworkError,
        error = GradeQueryResult::Error,
    ) { _, force ->
        val index = transport.follow(PortalHttpRequest.get(JWXT_INDEX_URL))
        if (transport.isLoginResponse(index)) return@withPortalRetry null
        if (index.status >= 400) {
            return@withPortalRetry GradeQueryResult.Error("教务成绩页面返回 HTTP ${index.status}")
        }
        val response = postJwxtForm(
            url = JWXT_QUERY_URL,
            form = mapOf(
                "querySetting" to """[{"name":"SFYX","caption":"是否有效","builder":"m_value_equal","linkOpt":"AND","value":"1"}]""",
                "*json" to "1",
                "*order" to "-XNXQDM,-KCH,-KXH",
                "pageSize" to "1000",
                "pageNumber" to "1",
            ),
            referer = JWXT_INDEX_URL,
        )
        if (transport.isLoginResponse(response)) return@withPortalRetry null
        if (response.status >= 400) {
            return@withPortalRetry GradeQueryResult.Error("成绩接口返回 HTTP ${response.status}")
        }
        when (val parseResult = parseEmapGradeRecordsResult(response.body)) {
            is GradeParseResult.Success -> GradeQueryResult.Success(parseResult.records)
            is GradeParseResult.Invalid -> {
                // 教务未返回 JSON 时通常是登录页失效，而不是"没有成绩"。
                val trimmed = response.body.trimStart()
                if (trimmed.startsWith("<!doctype", ignoreCase = true) ||
                    trimmed.startsWith("<html", ignoreCase = true)
                ) {
                    if (!force) null
                    else GradeQueryResult.NotLoggedIn("教务系统未返回成绩数据，请重新绑定")
                } else {
                    AppLog.w(PORTAL_LOG_TAG, "grade parse failed: ${parseResult.reason}")
                    GradeQueryResult.Error("成绩数据解析失败，可能教务接口已变更")
                }
            }
        }
    }

    suspend fun fetchLaborScore(): LaborScoreResult = withPortalRetry(
        service = PortalService.LABOR,
        tag = "labor score",
        networkErrorMessage = "无法连接劳动教育平台，请检查网络",
        unknownErrorMessage = "劳动积分读取失败",
        expiredMessage = "劳动教育平台登录状态已失效，请重新绑定",
        notLoggedIn = LaborScoreResult::NotLoggedIn,
        networkError = LaborScoreResult::NetworkError,
        error = LaborScoreResult::Error,
    ) { _, _ ->
        val result = transport.follow(PortalHttpRequest.get("$LABOR_BASE/ResultManage/StudentResult"))
        if (transport.isLaborLoginResponse(result)) return@withPortalRetry null
        val pages = listOf(
            transport.follow(PortalHttpRequest.get("$LABOR_BASE/Activity/StudentJiFen/Index?pc=%E7%94%9F%E6%B4%BB")),
            transport.follow(PortalHttpRequest.get("$LABOR_BASE/Activity/StudentJiFen/Index?pc=%E6%9C%8D%E5%8A%A1")),
            transport.follow(PortalHttpRequest.get("$LABOR_BASE/ResultManage/ZYLDScoreHZ/Index4DefaultGrades")),
        )
        if (pages.any(transport::isLaborLoginResponse)) return@withPortalRetry null
        LaborScoreResult.Success(
            parseLaborScore(
                result.body,
                pages[0].body,
                pages[1].body,
                pages[2].body,
                kotlin.time.Clock.System.now().toEpochMilliseconds(),
            ),
        )
    }

    suspend fun fetchCurrentCourseSchedule(): CourseScheduleResult = withPortalRetry(
        service = PortalService.JWXT,
        tag = "schedule",
        networkErrorMessage = "无法连接教务系统，请检查网络",
        unknownErrorMessage = "课表读取失败",
        expiredMessage = "教务系统登录状态已失效，请重新绑定",
        notLoggedIn = CourseScheduleResult::NotLoggedIn,
        networkError = CourseScheduleResult::NetworkError,
        error = CourseScheduleResult::Error,
    ) { _, force ->
        val index = transport.follow(PortalHttpRequest.get(WDKB_INDEX_URL))
        if (transport.isLoginResponse(index)) return@withPortalRetry null
        if (index.status >= 400) {
            return@withPortalRetry CourseScheduleResult.Error("教务课表页面返回 HTTP ${index.status}")
        }

        suspend fun postModule(path: String, form: Map<String, String?> = emptyMap()): PortalHttpResponse =
            postJwxtForm("$WDKB_MODULE_BASE/$path", form, WDKB_INDEX_URL)

        val semesterResponse = postModule("jshkcb/dqxnxq.do")
        if (transport.isLoginResponse(semesterResponse)) {
            return@withPortalRetry if (!force) null else CourseScheduleResult.NotLoggedIn("教务系统未返回当前学期，请重新绑定")
        }
        val semesterRoot = parsePortalJsonObject(semesterResponse.body)
            ?: return@withPortalRetry CourseScheduleResult.Error("当前学期接口返回数据格式异常")
        val semester = semesterRoot.sectionRows("dqxnxq")?.firstOrNull() as? JsonObject
            ?: return@withPortalRetry CourseScheduleResult.Error("教务系统未返回当前学期")
        val semesterCode = semester.rawText("DM")
            ?: return@withPortalRetry CourseScheduleResult.Error("当前学期缺少学期代码")
        val semesterName = semester.text("MC", "DM") ?: semesterCode

        val coursesResponse = postModule("xskcb/cxxszhxqkb.do", mapOf("XNXQDM" to semesterCode))
        if (transport.isLoginResponse(coursesResponse)) {
            return@withPortalRetry if (!force) null else CourseScheduleResult.NotLoggedIn("教务系统未返回课表，请重新绑定")
        }
        val coursesRoot = parsePortalJsonObject(coursesResponse.body)
            ?: return@withPortalRetry CourseScheduleResult.Error("课表接口返回数据格式异常")
        val courseSection = coursesRoot.section("cxxszhxqkb")
            ?: return@withPortalRetry CourseScheduleResult.Error("教务系统未返回课表数据")
        val extParams = courseSection["extParams"] as? JsonObject
        if (extParams?.rawText("code")?.toIntOrNull()?.let { it != 1 } == true) {
            return@withPortalRetry CourseScheduleResult.Error(
                extParams.text("msg") ?: "教务系统未发布当前学期课表",
            )
        }
        val courses = (courseSection["rows"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonObject)?.toImportCourse() }
        if (courses.isEmpty()) {
            return@withPortalRetry CourseScheduleResult.Error("当前学期没有可导入的课程")
        }

        val timeSlots = runCatching {
            val response = postModule("jshkcb/jc.do")
            parsePortalJsonObject(response.body)?.sectionRows("jc").orEmpty()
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
                val row = parsePortalJsonObject(response.body)?.sectionRows("cxjcs")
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

        CourseScheduleResult.Success(
            semesterName = semesterName,
            schedule = CourseImportExport.CourseTableImportModel(
                courses = courses,
                timeSlots = timeSlots,
                config = config,
            ),
        )
    }

    suspend fun fetchExamSchedule(): ExamScheduleResult = withPortalRetry(
        service = PortalService.JWXT,
        tag = "exam",
        networkErrorMessage = "无法连接教务系统，请检查网络",
        unknownErrorMessage = "考试安排读取失败",
        expiredMessage = "教务系统登录状态已失效，请重新绑定",
        notLoggedIn = ExamScheduleResult::NotLoggedIn,
        networkError = ExamScheduleResult::NetworkError,
        error = ExamScheduleResult::Error,
    ) { _, force ->
        // 先通过课表模块获取当前学期代码 XNXQDM
        val wdkbIndex = transport.follow(PortalHttpRequest.get(WDKB_INDEX_URL))
        if (transport.isLoginResponse(wdkbIndex)) return@withPortalRetry null
        val semesterResp = postJwxtForm("$WDKB_MODULE_BASE/jshkcb/dqxnxq.do", emptyMap(), WDKB_INDEX_URL)
        if (transport.isLoginResponse(semesterResp)) {
            return@withPortalRetry if (!force) null else ExamScheduleResult.NotLoggedIn("教务系统未返回当前学期，请重新绑定")
        }
        val semester = parsePortalJsonObject(semesterResp.body)?.sectionRows("dqxnxq")?.firstOrNull() as? JsonObject
        val semesterCode = semester?.rawText("DM")
            ?: return@withPortalRetry ExamScheduleResult.Error("教务系统未返回当前学期代码")
        val semesterName = semester.text("MC", "DM") ?: semesterCode

        // 进入「我的考试安排」应用建立子会话
        val examIndex = transport.follow(PortalHttpRequest.get(EXAM_INDEX_URL))
        if (transport.isLoginResponse(examIndex)) {
            return@withPortalRetry if (!force) null else ExamScheduleResult.NotLoggedIn("教务考试页面登录状态已失效，请重新绑定")
        }
        if (examIndex.status >= 400) {
            return@withPortalRetry ExamScheduleResult.Error("教务考试页面返回 HTTP ${examIndex.status}")
        }

        val requestParam = "{\"XNXQDM\":${portalJsonString(semesterCode)}}"
        val examResp = postJwxtForm(EXAM_QUERY_URL, mapOf("requestParamStr" to requestParam), EXAM_INDEX_URL)
        if (transport.isLoginResponse(examResp)) {
            return@withPortalRetry if (!force) null else ExamScheduleResult.NotLoggedIn("教务考试接口登录已失效，请重新绑定")
        }
        if (examResp.status >= 400) {
            return@withPortalRetry ExamScheduleResult.Error("教务考试接口返回 HTTP ${examResp.status}")
        }

        when (val parsed = ExamParser.parse(examResp.body, expectedTermCode = semesterCode)) {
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
                    if (!force) null else ExamScheduleResult.NotLoggedIn("教务考试接口会话已失效，请重新绑定")
                } else {
                    AppLog.w(PORTAL_LOG_TAG, "exam parse failed: ${parsed.reason}")
                    ExamScheduleResult.Error("考试数据解析失败")
                }
            }
        }
    }

    suspend fun fetchFreeClassroomBuildings(): FreeClassroomBuildingsResult = withPortalRetry(
        service = PortalService.JWXT,
        tag = "fetchFreeClassroomBuildings",
        networkErrorMessage = "无法连接教务系统，请检查网络",
        unknownErrorMessage = "教学楼列表加载失败",
        expiredMessage = "教务系统登录状态已失效，请重新绑定",
        notLoggedIn = FreeClassroomBuildingsResult::NotLoggedIn,
        networkError = FreeClassroomBuildingsResult::NetworkError,
        error = FreeClassroomBuildingsResult::Error,
    ) { _, force ->
        val index = transport.follow(PortalHttpRequest.get(KXJAS_INDEX_URL))
        if (transport.isLoginResponse(index)) return@withPortalRetry null
        val resp = postJwxtForm(
            "$KXJAS_MODULE_BASE/jxlcx.do",
            mapOf("XXXQDM" to "01", "*order" to "+PX,+JXLDM"),
            KXJAS_INDEX_URL,
        )
        if (transport.isLoginResponse(resp)) {
            return@withPortalRetry if (!force) null else FreeClassroomBuildingsResult.NotLoggedIn("教务空教室会话已失效，请重新绑定")
        }
        val rows = parsePortalJsonObject(resp.body)?.sectionRows("jxlcx")
        val buildings = FreeClassroomParser.parseBuildings(rows)
        if (buildings.isEmpty()) {
            FreeClassroomBuildingsResult.Error("教务未返回教学楼列表")
        } else {
            FreeClassroomBuildingsResult.Success(buildings)
        }
    }

    suspend fun fetchFreeClassrooms(
        dateKey: String,
        building: CampusBuilding,
    ): FreeClassroomQueryResult = withPortalRetry(
        service = PortalService.JWXT,
        tag = "fetchFreeClassrooms",
        networkErrorMessage = "无法连接教务系统，请检查网络",
        unknownErrorMessage = "空教室查询失败",
        expiredMessage = "教务系统登录状态已失效，请重新绑定",
        notLoggedIn = FreeClassroomQueryResult::NotLoggedIn,
        networkError = FreeClassroomQueryResult::NetworkError,
        error = FreeClassroomQueryResult::Error,
    ) { _, force ->
        val index = transport.follow(PortalHttpRequest.get(KXJAS_INDEX_URL))
        if (transport.isLoginResponse(index)) return@withPortalRetry null

        suspend fun postKxjas(name: String, form: Map<String, String>): PortalHttpResponse =
            postJwxtForm("$KXJAS_MODULE_BASE/$name.do", form, KXJAS_INDEX_URL)

        val termResp = postKxjas("gjrqcxdyxnxq", mapOf("KSRQ" to dateKey, "JSRQ" to dateKey))
        if (transport.isLoginResponse(termResp)) {
            return@withPortalRetry if (!force) null else FreeClassroomQueryResult.NotLoggedIn("教务空教室会话已失效，请重新绑定")
        }
        val termRow = parsePortalJsonObject(termResp.body)?.sectionRows("gjrqcxdyxnxq")?.firstOrNull() as? JsonObject
        val termCode = termRow?.rawText("XQ").orEmpty()
        if (termCode.isBlank()) {
            return@withPortalRetry FreeClassroomQueryResult.Error("该日期不在校历学期范围内（可能处于假期）")
        }
        val dash = termCode.lastIndexOf('-')
        val year = if (dash > 0) termCode.substring(0, dash) else termCode
        val term = if (dash > 0) termCode.substring(dash + 1) else ""

        val weekResp = postKxjas("rqzhzcjc", mapOf("RQ" to dateKey, "XN" to year, "XQ" to term))
        val weekSection = parsePortalJsonObject(weekResp.body)?.section("rqzhzcjc")
        val weekObj = (weekSection?.get("rows") as? JsonArray)?.firstOrNull() as? JsonObject ?: weekSection
        val week = weekObj?.rawText("ZC")?.toIntOrNull()
        val weekday = weekObj?.rawText("XQJ")?.toIntOrNull()
        if (week == null || weekday == null) {
            return@withPortalRetry FreeClassroomQueryResult.Error("教务未返回该日期的周次信息")
        }

        val periodsResp = postKxjas("cxjcqk", mapOf("XNXQDM" to termCode))
        val periodGroups = FreeClassroomParser.parsePeriodGroups(
            parsePortalJsonObject(periodsResp.body)?.sectionRows("cxjcqk"),
        )
        val maxPeriod = periodGroups.maxOfOrNull { it.end } ?: 11

        val querySetting = "[{\"name\":\"JXLDM\",\"caption\":\"教学楼代码\",\"builder\":\"equal\",\"linkOpt\":\"AND\",\"value\":${portalJsonString(building.code)}}]"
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
        if (transport.isLoginResponse(roomsResp)) {
            return@withPortalRetry if (!force) null else FreeClassroomQueryResult.NotLoggedIn("教务空教室会话已失效，请重新绑定")
        }
        val classrooms = FreeClassroomParser.parseClassrooms(
            parsePortalJsonObject(roomsResp.body)?.sectionRows("cxjsqk"),
            maxPeriod = maxPeriod,
        )
        FreeClassroomQueryResult.Success(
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
    }

    suspend fun fetchInnovationCredit(): InnovationCreditResult = withPortalRetry(
        service = PortalService.CXYJY,
        tag = "fetchInnovationCredit",
        networkErrorMessage = "无法连接双创学分平台，请检查网络",
        unknownErrorMessage = "双创学分读取失败",
        expiredMessage = "双创平台登录状态已失效，请重新绑定",
        notLoggedIn = InnovationCreditResult::NotLoggedIn,
        networkError = InnovationCreditResult::NetworkError,
        error = InnovationCreditResult::Error,
    ) { login, force ->
        // 三步换票：统一认证落地页 -> 提交防伪令牌完成登录 -> 访问子系统换取 cxxf 会话
        val landingPage = transport.follow(PortalHttpRequest.get(login.landingUrl))
        if (transport.isLoginResponse(landingPage)) {
            return@withPortalRetry if (!force) null else InnovationCreditResult.NotLoggedIn("双创平台登录已失效，请重新绑定")
        }
        val token = Regex("""name="__RequestVerificationToken"[^>]*value="([^"]+)"""")
            .find(landingPage.body)?.groupValues?.getOrNull(1)
        if (!token.isNullOrBlank()) {
            val completeResp = transport.follow(
                PortalHttpRequest.postForm(
                    "$CXCYJY_PLATFORM_BASE/HomePage/UnifiedAuthenticationLogin",
                    mapOf("__RequestVerificationToken" to token),
                    landingPage.url,
                    origin = "https://cxcyjy.nuist.edu.cn",
                    accept = JSON_ACCEPT,
                ),
            )
            val completeJson = parsePortalJsonObject(completeResp.body)
            val redirectUrl = (completeJson?.get("Data") as? JsonObject)?.rawText("RedirectUrl").orEmpty()
            if (redirectUrl.isNotBlank()) {
                val resolved = if (redirectUrl.startsWith("http")) redirectUrl
                else "$CXCYJY_PLATFORM_BASE/${redirectUrl.trimStart('/')}"
                transport.follow(PortalHttpRequest.get(resolved))
            }
        }

        // 换票进入双创学分子系统 cxxf.nuist.edu.cn
        val hop = transport.request(
            PortalHttpRequest.get(
                "$CXCYJY_PLATFORM_BASE/System/Platform/AccessSubsystem/$CXXF_SUBSYSTEM_ID",
                referer = "$CXCYJY_PLATFORM_BASE/",
            ),
        )
        val hopLocation = hop.headers["location"]
        if (hop.status in 300..399 && !hopLocation.isNullOrBlank()) {
            val nextUri = URI(hop.url).resolve(hopLocation).toString()
            transport.follow(PortalHttpRequest.get(nextUri, referer = "$CXCYJY_PLATFORM_BASE/"))
        }

        val summaryResp = transport.follow(
            PortalHttpRequest.get("$CXXF_BASE/XueFen/SummaryQuery/Index", accept = "text/html,application/xhtml+xml"),
        )
        val detailResp = transport.follow(
            PortalHttpRequest.get("$CXXF_BASE/XueFen/Summary/Index?PageSize=200", accept = "text/html,application/xhtml+xml"),
        )
        if (transport.isLoginResponse(summaryResp) || transport.isLoginResponse(detailResp)) {
            return@withPortalRetry if (!force) null else InnovationCreditResult.NotLoggedIn("双创学分系统登录状态已失效，请重新绑定")
        }

        val snapshot = InnovationCreditParser.parse(
            summaryHtml = summaryResp.body,
            detailHtml = detailResp.body,
            fetchedAtMillis = kotlin.time.Clock.System.now().toEpochMilliseconds(),
        )
        if (snapshot == null) {
            if (!force) null else InnovationCreditResult.Error("双创学分页面未返回预期表格")
        } else {
            InnovationCreditResult.Success(snapshot)
        }
    }

    suspend fun fetchLibraryLoans(page: Int): LibraryLoansResult = withPortalRetry(
        service = PortalService.LIBRARY,
        tag = "fetchLibraryLoans",
        networkErrorMessage = "无法连接图书馆服务器，请检查网络",
        unknownErrorMessage = "借阅记录读取失败",
        expiredMessage = "图书馆读者登录已失效，请重新绑定",
        notLoggedIn = LibraryLoansResult::NotLoggedIn,
        networkError = LibraryLoansResult::NetworkError,
        error = LibraryLoansResult::Error,
    ) { _, force ->
        val csrfToken = transport.cookie("CSRF-TOKEN")?.let {
            runCatching { URLDecoder.decode(it, StandardCharsets.UTF_8.name()) }.getOrDefault(it)
        }
        val headers = buildMap {
            put("X-Hw-Lang", "zh_CN")
            put("X-Hw-explorer", "m")
            if (!csrfToken.isNullOrBlank()) put("X-CSRF-TOKEN", csrfToken)
        }
        val resp = transport.request(
            PortalHttpRequest(
                method = "GET",
                url = "https://elib.nuist.edu.cn/meta-local/opac/users/loans?page=$page&pageSize=20",
                accept = "application/json",
                extraHeaders = headers,
            ),
        )
        if (transport.isLoginResponse(resp)) return@withPortalRetry null
        val parsed = LibraryParser.parseLoansPage(resp.body)
        if (parsed == null) {
            if (!force) null else LibraryLoansResult.Error("图书馆借阅接口返回了异常格式")
        } else {
            LibraryLoansResult.Success(parsed)
        }
    }

    private suspend fun <T> withPortalRetry(
        service: PortalService,
        tag: String,
        networkErrorMessage: String,
        unknownErrorMessage: String,
        expiredMessage: String,
        notLoggedIn: (String) -> T,
        networkError: (String) -> T,
        error: (String) -> T,
        block: suspend (login: PortalLoginResult.Success, force: Boolean) -> T?,
    ): T = withContext(Dispatchers.IO) {
        for (force in listOf(false, true)) {
            val login = authenticate(service, force)
            if (login !is PortalLoginResult.Success) {
                return@withContext when (login) {
                    is PortalLoginResult.CredentialInvalid -> notLoggedIn(login.message)
                    is PortalLoginResult.NetworkError -> networkError(login.message)
                    is PortalLoginResult.LoginError -> error(login.message)
                    is PortalLoginResult.MultiFactorRequired -> notLoggedIn("新设备登录需要短信验证")
                    is PortalLoginResult.Success -> error("unreachable")
                }
            }
            try {
                block(login, force)?.let { return@withContext it }
            } catch (e: IOException) {
                AppLog.w(PORTAL_LOG_TAG, "$tag network error: ${e::class.simpleName}")
                return@withContext networkError(networkErrorMessage)
            } catch (e: Exception) {
                AppLog.e(PORTAL_LOG_TAG, "$tag failed: ${e::class.simpleName}", e)
                return@withContext error(unknownErrorMessage)
            }
        }
        notLoggedIn(expiredMessage)
    }

    private suspend fun postJwxtForm(
        url: String,
        form: Map<String, String?>,
        referer: String,
    ): PortalHttpResponse = transport.follow(
        PortalHttpRequest.postForm(
            url = url,
            form = form,
            referer = referer,
            origin = JWXT_BASE,
            accept = JSON_ACCEPT,
        ),
    )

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
}
