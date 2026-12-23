package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.security.sha256
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.GradeParseResult
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.parseAcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.parseEmapGradeRecordsResult
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
import com.wild0408.nanxinshiguang.feature.schedule.data.defaultNuistTimeSlots
import io.ktor.client.HttpClient
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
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
private const val KTOR_JWXT_BASE = "https://jwxt.nuist.edu.cn"
private const val KTOR_WDKB_INDEX_URL = "$KTOR_JWXT_BASE/jwapp/sys/wdkb/*default/index.do?EMAP_LANG=zh"
private const val KTOR_WDKB_MODULE_BASE = "$KTOR_JWXT_BASE/jwapp/sys/wdkb/modules"
private const val KTOR_CJCX_INDEX_URL = "$KTOR_JWXT_BASE/jwapp/sys/cjcx/*default/index.do?EMAP_LANG=zh"
private const val KTOR_CJCX_QUERY_URL = "$KTOR_JWXT_BASE/jwapp/sys/cjcx/modules/cjcx/xscjcx.do"
private const val KTOR_EXAM_INDEX_URL = "$KTOR_JWXT_BASE/jwapp/sys/studentWdksapApp/*default/index.do"
private const val KTOR_EXAM_QUERY_URL = "$KTOR_JWXT_BASE/jwapp/sys/studentWdksapApp/WdksapController/cxxsksap.do"

enum class MultiplatformPortalService(val landingUrl: String) {
    AUTH_SERVER("https://authserver.nuist.edu.cn/authserver/index"),
    IPORTAL("https://i.nuist.edu.cn/login"),
    JWXT("https://jwxt.nuist.edu.cn/jwapp/sys/emaphome/portal/index.do"),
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

    suspend fun clear() {
        cookieJar.clear()
        castgcStore?.clearAll()
    }

    suspend fun verifyCredential(
        service: MultiplatformPortalService = MultiplatformPortalService.AUTH_SERVER,
    ): KtorPortalLoginOutcome = login(service, force = true)

    suspend fun ensureLoggedIn(
        service: MultiplatformPortalService,
    ): KtorPortalLoginOutcome = login(service, force = false)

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
            val records = rows.mapNotNull { elem ->
                val row = elem as? JsonObject ?: return@mapNotNull null
                val courseName = row.portalDisplayText("KCM") ?: return@mapNotNull null
                val kssj = row.portalDisplayText("KSSJ").orEmpty()
                val dateMatch = Regex("""(\d{4}-\d{2}-\d{2})""").find(kssj)?.groupValues?.getOrNull(1).orEmpty()
                val timeMatch = Regex("""(\d{2}:\d{2})\s*[-~～至]\s*(\d{2}:\d{2})""").find(kssj)
                ExamRecord(
                    id = "${semesterCode}_${row.portalRawText("KCH").orEmpty()}_${courseName.hashCode()}",
                    courseCode = row.portalRawText("KCH").orEmpty(),
                    courseName = courseName,
                    date = dateMatch,
                    startTime = timeMatch?.groupValues?.getOrNull(1).orEmpty(),
                    endTime = timeMatch?.groupValues?.getOrNull(2).orEmpty(),
                    location = row.portalDisplayText("JASMC", "KSDD").orEmpty().ifBlank { "待定" },
                    remark = row.portalRawText("ZWH")?.let { "座位号 $it" }.orEmpty(),
                )
            }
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
        loginMutex.withLock {
            loginLocked(service, force)
        }
    }

    private suspend fun loginLocked(
        service: MultiplatformPortalService,
        force: Boolean,
    ): KtorPortalLoginOutcome {
        val bundle = (repository.state.value as? PortalBindingState.Bound)?.bundle
            ?: return KtorPortalLoginOutcome.CredentialInvalid("尚未绑定统一门户")
        return try {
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
            val loginPage = followGet(loginUrl)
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
            val landed = followGet(redirectUrl)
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
    ): KtorSimpleResponse {
        var resp = client.executePortalRequest(
            cookieJar = cookieJar,
            method = HttpMethod.Get,
            url = url,
            userAgent = KTOR_SESSION_UA,
            accept = accept,
        )
        val visited = hashSetOf(resp.url)
        repeat(10) {
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            val nextUrl = resolveRelativeUrl(resp.url, loc)
            if (!visited.add(nextUrl)) return resp.copy(url = nextUrl)
            resp = client.executePortalRequest(
                cookieJar = cookieJar,
                method = HttpMethod.Get,
                url = nextUrl,
                userAgent = KTOR_SESSION_UA,
                referer = resp.url,
                accept = accept,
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
