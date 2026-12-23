package com.wild0408.nanxinshiguang.feature.pocketuni.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okio.IOException
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * PocketUni（口袋校园 / 第二课堂）直连 HTTPS 客户端（跨平台 KMP）。
 * 不走校园统一认证，也不依赖校园网 VPN，直连 apis.pocketuni.net。
 */
class PocketUniClient {

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000L
        private const val READ_TIMEOUT_MS = 18_000L
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }

    private val httpClient: HttpClient by lazy {
        HttpClientFactory.createDirectClient(
            connectTimeoutMs = CONNECT_TIMEOUT_MS,
            requestTimeoutMs = CONNECT_TIMEOUT_MS + READ_TIMEOUT_MS,
            socketTimeoutMs = READ_TIMEOUT_MS,
        ) {
            expectSuccess = false
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun loginWithPassword(
        username: String,
        password: String,
        sid: Long = PocketUniConstants.NUIST_SID,
    ): PocketUniLoginResult = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("userName", username.trim())
            put("password", password)
            put("sid", sid)
            put("device", "pc")
        }
        val root = requestJson(
            method = "POST",
            path = "/uc/user/login",
            body = body,
        )
        PocketUniParser.parseLoginResult(root, fallbackUsername = username.trim(), fallbackSid = sid)
    }

    suspend fun sendSmsCode(phone: String): Unit = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("phone", phone.trim())
            put("codeType", 0)
        }
        val root = requestJson(
            method = "POST",
            path = "/uc/active/verification/code",
            body = body,
        )
        ensureOk(root)
    }

    suspend fun verifySmsLogin(
        username: String,
        phone: String,
        code: String,
        sid: Long = PocketUniConstants.NUIST_SID,
    ): PocketUniLoginResult = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("device", "pc")
            put("type", 8)
            put("sid", sid)
            put("userName", username.trim())
            put("phone", phone.trim())
            put("code", code.trim())
        }
        val root = requestJson(
            method = "POST",
            path = "/uc/user/login",
            body = body,
        )
        PocketUniParser.parseLoginResult(root, fallbackUsername = username.trim(), fallbackSid = sid)
    }

    @OptIn(ExperimentalEncodingApi::class)
    suspend fun fetchQrCode(
        sid: Long = PocketUniConstants.NUIST_SID,
    ): PocketUniQrCode = withContext(platformIoDispatcher) {
        val root = requestJson(
            method = "GET",
            path = "/uc/user/qrcode",
            query = mapOf("sid" to sid.toString()),
        )
        ensureOk(root)
        val data = root.obj("data") ?: throw PocketUniApiException(-1, "二维码返回数据为空")
        val qrcodeId = data.str("qrcodeId")
        val rawUrl = data.str("url")
        if (qrcodeId.isBlank() || rawUrl.isBlank()) {
            throw PocketUniApiException(-1, "未能获取到有效的登录二维码")
        }
        val base64Part = rawUrl.substringAfter("base64,", rawUrl).trim()
        val imageBytes = runCatching { Base64.decode(base64Part) }
            .getOrElse { throw PocketUniApiException(-1, "二维码图像解码失败") }
        PocketUniQrCode(qrcodeId = qrcodeId, imageBytes = imageBytes)
    }

    suspend fun pollQrLogin(qrcodeId: String): PocketUniQrPollResult = withContext(platformIoDispatcher) {
        val root = requestJson(
            method = "GET",
            path = "/uc/user/qrnotify",
            query = mapOf("qrcodeId" to qrcodeId),
        )
        PocketUniParser.parseQrPollResult(root)
    }

    suspend fun fetchCurrentUser(
        token: String,
        sid: Long,
    ): PocketUniUserProfile = withContext(platformIoDispatcher) {
        val root = requestJson(
            method = "GET",
            path = "/uc/user/infocurr",
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseUserProfile(root.obj("data"))
    }

    suspend fun fetchCreditSummary(
        token: String,
        sid: Long,
    ): PocketUniCreditSummary = withContext(platformIoDispatcher) {
        val root = requestJson(
            method = "GET",
            path = "/apis/credit/index",
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseCreditSummary(root.obj("data") ?: throw PocketUniApiException(-1, "学分数据为空"))
    }

    suspend fun fetchCreditActivityCategories(
        token: String,
        sid: Long,
        year: Int = 0,
        puType: Int = 0,
    ): List<PocketUniCreditCategory> = withContext(platformIoDispatcher) {
        val root = requestJson(
            method = "GET",
            path = "/apis/credit/activity",
            query = mapOf("puType" to puType.toString(), "year" to year.toString()),
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseCreditCategories(root.obj("data"))
    }

    suspend fun fetchCreditActivityList(
        token: String,
        sid: Long,
        page: Int = 1,
        limit: Int = 15,
        name: String = "",
        categoryIds: List<Long> = emptyList(),
        year: Int = 0,
        puType: Int = 0,
    ): PocketUniPageResult<PocketUniCreditActivityRecord> = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("page", page)
            put("limit", limit)
            put("year", year)
            put("name", name.trim())
            put("type", 1)
            put("puType", puType)
            put("ids", buildJsonArray { categoryIds.forEach { add(JsonPrimitive(it)) } })
        }
        val root = requestJson(
            method = "POST",
            path = "/apis/credit/activityList",
            body = body,
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseCreditActivityList(root.obj("data"), page = page, limit = limit)
    }

    suspend fun fetchCreditApplyCategories(
        token: String,
        sid: Long,
        year: Int = 0,
        puType: Int = 0,
    ): List<PocketUniCreditCategory> = withContext(platformIoDispatcher) {
        val root = requestJson(
            method = "GET",
            path = "/apis/credit/apply",
            query = mapOf("puType" to puType.toString(), "year" to year.toString()),
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseCreditCategories(root.obj("data"))
    }

    suspend fun fetchCreditApplyList(
        token: String,
        sid: Long,
        page: Int = 1,
        limit: Int = 15,
        name: String = "",
        categoryIds: List<Long> = emptyList(),
        year: Int = 0,
        puType: Int = 0,
    ): PocketUniPageResult<PocketUniCreditApplyRecord> = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("page", page)
            put("limit", limit)
            put("year", year)
            put("name", name.trim())
            put("type", 1)
            put("puType", puType)
            put("ids", buildJsonArray { categoryIds.forEach { add(JsonPrimitive(it)) } })
        }
        val root = requestJson(
            method = "POST",
            path = "/apis/credit/applyList",
            body = body,
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseCreditApplyList(root.obj("data"), page = page, limit = limit)
    }

    suspend fun fetchActivityList(
        token: String,
        sid: Long,
        page: Int = 1,
        limit: Int = 12,
        sort: PocketUniActivitySort = PocketUniActivitySort.DEFAULT,
        title: String = "",
        puType: Int = 0,
    ): PocketUniPageResult<PocketUniActivityItem> = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("page", page)
            put("limit", limit)
            put("sort", sort.code)
            put("puType", puType)
            if (title.isNotBlank()) {
                put("title", title.trim())
            }
        }
        val root = requestJson(
            method = "POST",
            path = "/apis/activity/list",
            body = body,
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseActivityList(root.obj("data"), page = page, limit = limit)
    }

    suspend fun fetchMyActivities(
        token: String,
        sid: Long,
        type: PocketUniMyActivityType = PocketUniMyActivityType.APPROVED,
        page: Int = 1,
        limit: Int = 12,
    ): PocketUniPageResult<PocketUniActivityItem> = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("page", page)
            put("limit", limit)
            put("type", type.code)
        }
        val root = requestJson(
            method = "POST",
            path = "/apis/activity/myList",
            body = body,
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseActivityList(root.obj("data"), page = page, limit = limit)
    }

    suspend fun fetchActivityDetail(
        token: String,
        sid: Long,
        activityId: Long,
    ): PocketUniActivityDetail = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("id", activityId)
        }
        val root = requestJson(
            method = "POST",
            path = "/apis/activity/info",
            body = body,
            token = token,
            sid = sid,
        )
        ensureOk(root)
        PocketUniParser.parseActivityDetail(root.obj("data"), fallbackId = activityId)
    }

    suspend fun joinActivity(
        token: String,
        sid: Long,
        activityId: Long,
    ): String = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("activityId", activityId)
        }
        val root = requestJson(
            method = "POST",
            path = "/apis/activity/join",
            body = body,
            token = token,
            sid = sid,
            needXSign = true,
        )
        ensureOk(root)
        root.obj("data")?.str("msg")?.takeIf { it.isNotBlank() }
            ?: root.str("message").takeIf { it.isNotBlank() && it != "成功" }
            ?: "报名成功"
    }

    suspend fun cancelJoinActivity(
        token: String,
        sid: Long,
        activityId: Long,
    ): String = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("activityId", activityId)
        }
        val root = requestJson(
            method = "POST",
            path = "/apis/activity/cancel",
            body = body,
            token = token,
            sid = sid,
        )
        ensureOk(root)
        root.obj("data")?.str("msg")?.takeIf { it.isNotBlank() }
            ?: root.str("message").takeIf { it.isNotBlank() && it != "成功" }
            ?: "取消报名成功"
    }

    suspend fun cancelApplyActivity(
        token: String,
        sid: Long,
        activityId: Long,
        reason: String,
    ): String = withContext(platformIoDispatcher) {
        val body = buildJsonObject {
            put("activityId", activityId)
            put("reason", reason.trim())
        }
        val root = requestJson(
            method = "POST",
            path = "/apis/activity/cancel/apply",
            body = body,
            token = token,
            sid = sid,
        )
        ensureOk(root)
        root.obj("data")?.str("msg")?.takeIf { it.isNotBlank() }
            ?: root.str("message").takeIf { it.isNotBlank() && it != "成功" }
            ?: "取消申请已提交"
    }

    suspend fun logout(
        token: String,
        sid: Long,
    ) = withContext(platformIoDispatcher) {
        runCatching {
            requestJson(
                method = "GET",
                path = "/uc/user/exit",
                token = token,
                sid = sid,
            )
        }
    }

    private suspend fun requestJson(
        method: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        body: JsonObject? = null,
        token: String? = null,
        sid: Long? = null,
        needXSign: Boolean = false,
    ): JsonObject {
        val response = httpClient.request("${PocketUniConstants.BASE_URL}$path") {
            this.method = HttpMethod.parse(method)
            query.forEach { (k, v) -> parameter(k, v) }
            header(HttpHeaders.UserAgent, USER_AGENT)
            header(HttpHeaders.Origin, PocketUniConstants.ORIGIN)
            header(HttpHeaders.Referrer, PocketUniConstants.REFERER)
            header(HttpHeaders.Accept, "application/json, text/plain, */*")
            if (!token.isNullOrBlank() && sid != null) {
                header(HttpHeaders.Authorization, "Bearer $token:$sid")
            }
            if (needXSign) {
                header("X-Sign", PocketUniSigner.generateXSign())
            }
            if (method == "POST") {
                contentType(ContentType.Application.Json)
                setBody((body ?: buildJsonObject {}).toString())
            }
        }
        val httpCode = response.status.value
        val rawText = response.bodyAsText()
        if (httpCode == 401) {
            throw PocketUniUnauthorizedException()
        }
        if (rawText.isBlank()) {
            throw IOException("PU 服务无响应（HTTP $httpCode）")
        }
        val parsed = runCatching { json.parseToJsonElement(rawText).jsonObject }
            .getOrElse {
                throw IOException("PU 服务响应格式异常（HTTP $httpCode）")
            }
        if (parsed.int("code") == 401) {
            throw PocketUniUnauthorizedException(
                parsed.str("message").ifBlank { "PU 登录状态已过期，请重新登录" },
            )
        }
        return parsed
    }

    private fun ensureOk(root: JsonObject) {
        val code = root.int("code", default = -1)
        if (code == 401) {
            throw PocketUniUnauthorizedException(
                root.str("message").ifBlank { "PU 登录状态已过期，请重新登录" },
            )
        }
        if (code != 0) {
            val msg = root.str("message").ifBlank { "请求失败（错误码 $code）" }
            throw PocketUniApiException(code, msg)
        }
    }
}

object PocketUniParser {

    fun parseLoginResult(
        root: JsonObject,
        fallbackUsername: String,
        fallbackSid: Long,
    ): PocketUniLoginResult {
        val code = root.int("code", default = -1)
        val msg = root.str("message")
        val data = root.obj("data")

        if (code != 0) {
            return PocketUniLoginResult.Failure(msg.ifBlank { "登录失败（错误码 $code）" })
        }
        if (data == null) {
            return PocketUniLoginResult.Failure("登录返回数据为空")
        }

        val mobileLogin = data.obj("mobileLogin")
        if (mobileLogin?.bool("needCheck") == true) {
            val confirmPhone = mobileLogin.str("confirmPhone")
            val masked = mobileLogin.str("phone").ifBlank { confirmPhone }
            if (confirmPhone.isNotBlank()) {
                return PocketUniLoginResult.NeedSmsVerification(
                    username = fallbackUsername,
                    sid = data.long("sid", fallbackSid),
                    confirmPhone = confirmPhone,
                    maskedPhone = masked,
                )
            }
        }

        val token = data.str("token")
        if (token.isBlank()) {
            return PocketUniLoginResult.Failure(msg.ifBlank { "未获取到登录令牌" })
        }
        val sid = data.long("sid", fallbackSid)
        val deadline = data.str("deadline")
        val baseUser = data.obj("baseUserInfo")
        val profile = baseUser?.let { parseUserProfile(it, fallbackSid = sid, fallbackUsername = fallbackUsername) }
        return PocketUniLoginResult.Success(
            token = token,
            sid = sid,
            deadline = deadline,
            user = profile,
        )
    }

    fun parseQrPollResult(root: JsonObject): PocketUniQrPollResult {
        val code = root.int("code", default = -1)
        val msg = root.str("message")
        if (code == 9404) {
            return PocketUniQrPollResult.Waiting
        }
        if (code == 0) {
            val data = root.obj("data")
            val token = data?.str("token").orEmpty()
            val sid = data?.long("sid", PocketUniConstants.NUIST_SID) ?: PocketUniConstants.NUIST_SID
            val deadline = data?.str("deadline").orEmpty()
            return if (token.isNotBlank()) {
                PocketUniQrPollResult.Confirmed(token = token, sid = sid, deadline = deadline)
            } else {
                PocketUniQrPollResult.Waiting
            }
        }
        if (msg.contains("过期") || msg.contains("失效")) {
            return PocketUniQrPollResult.Expired(msg)
        }
        return PocketUniQrPollResult.Error(msg.ifBlank { "扫码状态检查失败（$code）" })
    }

    fun parseUserProfile(
        data: JsonObject?,
        fallbackSid: Long = PocketUniConstants.NUIST_SID,
        fallbackUsername: String = "",
    ): PocketUniUserProfile {
        if (data == null) {
            return PocketUniUserProfile(sid = fallbackSid, username = fallbackUsername)
        }
        return PocketUniUserProfile(
            id = data.long("id", 0L),
            sid = data.long("sid", fallbackSid),
            username = data.str("username").ifBlank { fallbackUsername },
            realname = data.str("realname"),
            nickname = data.str("nickname"),
            roleAliasName = data.str("roleAliasName"),
            degreeName = data.str("degreeName"),
            creditName = data.str("creditName").ifBlank { "学分" },
            schoolName = data.str("schoolName").ifBlank { PocketUniConstants.NUIST_SCHOOL_NAME },
        )
    }

    fun parseCreditSummary(
        data: JsonObject?,
        nowEpochMs: Long = currentTimeMillis(),
    ): PocketUniCreditSummary {
        if (data == null) return PocketUniCreditSummary(updatedAtEpochMs = nowEpochMs)
        val pai = data.obj("pai")
        return PocketUniCreditSummary(
            totalCredit = data.double("totalCredit", 0.0),
            activityCredit = data.double("activityCredit", 0.0),
            applyCredit = data.double("applyCredit", 0.0),
            rank = pai?.int("rank", 0) ?: 0,
            overPercent = pai?.double("over", 0.0) ?: 0.0,
            level = pai?.str("level").orEmpty(),
            updatedAtEpochMs = nowEpochMs,
        )
    }

    fun parseCreditCategories(data: JsonObject?): List<PocketUniCreditCategory> {
        if (data == null) return emptyList()
        val rawList = data.arr("list") ?: return emptyList()
        val result = mutableListOf<PocketUniCreditCategory>()
        var otherSum = 0.0
        var hasOther = false
        for (el in rawList) {
            val obj = el as? JsonObject ?: continue
            val isOther = obj.bool("isOther")
            val credit = obj.double("credit", 0.0)
            if (isOther) {
                otherSum += credit
                hasOther = true
            } else {
                val ids = obj.arr("ids")
                val firstId = (ids?.firstOrNull() as? JsonPrimitive)?.longOrNull
                result += PocketUniCreditCategory(
                    id = firstId,
                    name = obj.str("name").ifBlank { "未分类" },
                    credit = credit,
                    isOther = false,
                )
            }
        }
        if (hasOther) {
            result += PocketUniCreditCategory(
                id = null,
                name = "其他",
                credit = otherSum,
                isOther = true,
            )
        }
        return result
    }

    fun parseCreditActivityList(
        data: JsonObject?,
        page: Int,
        limit: Int,
    ): PocketUniPageResult<PocketUniCreditActivityRecord> {
        val total = data?.obj("pageInfo")?.int("count", 0) ?: 0
        val list = data?.arr("list").orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            PocketUniCreditActivityRecord(
                id = obj.long("id", 0L),
                name = obj.str("name"),
                credit = obj.double("credit", 0.0),
                puAmount = obj.double("puAmount", 0.0),
                startTime = obj.str("startTime"),
                endTime = obj.str("finishAt").ifBlank { obj.str("endTime") },
                isSignIn = obj.str("isSignIn"),
                isSignOut = obj.str("isSignOut"),
                statusName = obj.str("activityStatus").ifBlank { obj.str("statusName") },
            )
        }
        return PocketUniPageResult(items = list, totalCount = total, page = page, limit = limit)
    }

    fun parseCreditApplyList(
        data: JsonObject?,
        page: Int,
        limit: Int,
    ): PocketUniPageResult<PocketUniCreditApplyRecord> {
        val total = data?.obj("pageInfo")?.int("count", 0) ?: 0
        val list = data?.arr("list").orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val status = obj.int("status", 0)
            val statusText = when (status) {
                -2 -> "已撤销"
                -1 -> "已驳回"
                0 -> "待审核"
                1 -> "审核通过"
                else -> "未知"
            }
            PocketUniCreditApplyRecord(
                id = obj.long("id", 0L),
                name = obj.str("name"),
                formName = obj.str("formName"),
                credit = obj.double("credit", 0.0),
                createdAt = obj.str("createdAt"),
                auditTime = obj.str("auditTime"),
                status = status,
                statusText = statusText,
            )
        }
        return PocketUniPageResult(items = list, totalCount = total, page = page, limit = limit)
    }

    fun parseActivityList(
        data: JsonObject?,
        page: Int,
        limit: Int,
    ): PocketUniPageResult<PocketUniActivityItem> {
        val total = data?.obj("pageInfo")?.int("count", 0) ?: 0
        val list = data?.arr("list").orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            PocketUniActivityItem(
                id = obj.long("id", 0L),
                name = obj.str("name"),
                logoUrl = normalizeLogoUrl(obj.str("logo")),
                credit = obj.double("credit", 0.0),
                puAmount = obj.double("puAmount", 0.0),
                allowUserCount = obj.int("allowUserCount", 0),
                startTime = obj.str("startTime"),
                endTime = obj.str("endTime"),
                statusName = obj.str("statusName"),
                startTimeValue = obj.str("startTimeValue"),
                puType = obj.int("puType", 0),
            )
        }
        return PocketUniPageResult(items = list, totalCount = total, page = page, limit = limit)
    }

    fun parseActivityDetail(
        data: JsonObject?,
        fallbackId: Long,
    ): PocketUniActivityDetail {
        if (data == null) {
            throw PocketUniApiException(-1, "活动详情数据为空")
        }
        // /apis/activity/info 的活动主体字段位于 data.baseInfo 下，buttonInfo 与 iscreator 位于 data 顶层
        val info = data.obj("baseInfo") ?: data
        val actionEvents = setOf("join", "cancel", "cancel_apply", "signIn", "signOut", "evaluate")
        val primaryButton: JsonObject? = when (val rawButtons = data["buttonInfo"] ?: info["buttonInfo"]) {
            is JsonArray -> (rawButtons.getOrNull(1) as? JsonObject)
                ?: rawButtons.firstOrNull { (it as? JsonObject)?.str("event") in actionEvents } as? JsonObject
                ?: (rawButtons.firstOrNull() as? JsonObject)
            is JsonObject -> rawButtons.obj("1")
                ?: rawButtons.values.firstOrNull { (it as? JsonObject)?.str("event") in actionEvents } as? JsonObject
                ?: rawButtons.obj("0")
            else -> null
        }
        val isCreator = data.bool("iscreator") || info.bool("iscreator")
        var btnName = primaryButton?.str("name").orEmpty()
        var btnEvent = primaryButton?.str("event").orEmpty()
        if (isCreator && btnName == "取消报名") {
            btnName = ""
            btnEvent = ""
        }
        val rawDesc = info.str("description")
            .ifBlank { info.str("content") }
            .ifBlank { data.str("description") }
            .ifBlank { data.str("content") }

        val sponsorText = listOf(
            info.obj("szDetail")?.str("sponsor").orEmpty(),
            info.str("sponsor"),
            info.str("levelName"),
        ).firstOrNull { it.isNotBlank() }.orEmpty()

        val addressText = info.str("address")
            .ifBlank { info.str("signPlace") }
            .ifBlank { info.str("place") }

        return PocketUniActivityDetail(
            id = info.long("id", data.long("id", fallbackId)),
            name = info.str("name").ifBlank { data.str("name") },
            logoUrl = normalizeLogoUrl(info.str("logo").ifBlank { data.str("logo") }),
            statusName = info.str("statusName").ifBlank { data.str("statusName") },
            credit = info.double("credit", data.double("credit", 0.0)),
            puAmount = info.double("puAmount", data.double("puAmount", 0.0)),
            startTime = info.str("startTime").ifBlank { data.str("startTime") },
            endTime = info.str("endTime").ifBlank { data.str("endTime") },
            joinStartTime = info.str("joinStartTime").ifBlank { data.str("joinStartTime") },
            joinEndTime = info.str("joinEndTime").ifBlank { data.str("joinEndTime") },
            allowUserCount = info.int("allowUserCount", data.int("allowUserCount", 0)),
            joinUserCount = info.int("joinUserCount", data.int("joinUserCount", 0)),
            signInUserCount = info.int("signInUserCount", data.int("signInUserCount", 0)),
            signOutUserCount = info.int("signOutUserCount", data.int("signOutUserCount", 0)),
            needSignOut = info.bool("needSignOut") || data.bool("needSignOut"),
            address = addressText,
            categoryName = info.str("categoryName"),
            sponsor = sponsorText,
            description = stripHtml(rawDesc),
            buttonName = btnName,
            buttonEvent = btnEvent,
            isCreator = isCreator,
        )
    }

    fun normalizeLogoUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val withoutThumb = if (trimmed.endsWith("?imageView2/0/w/125/h/125")) {
            trimmed.dropLast(25)
        } else {
            trimmed
        }
        return withoutThumb.replace("://img.pocketuni.net//", "://img.pocketuni.net/")
    }

    fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}

private fun JsonObject.obj(key: String): JsonObject? {
    val el = this[key] ?: return null
    return el as? JsonObject
}

private fun JsonObject.arr(key: String): JsonArray? {
    val el = this[key] ?: return null
    return el as? JsonArray
}

private fun JsonObject.str(key: String): String {
    val el = this[key] ?: return ""
    if (el is JsonNull) return ""
    return (el as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
}

private fun JsonObject.int(key: String, default: Int = 0): Int {
    val prim = this[key] as? JsonPrimitive ?: return default
    return prim.intOrNull ?: prim.contentOrNull?.toIntOrNull() ?: default
}

private fun JsonObject.long(key: String, default: Long = 0L): Long {
    val prim = this[key] as? JsonPrimitive ?: return default
    return prim.longOrNull ?: prim.contentOrNull?.toLongOrNull() ?: default
}

private fun JsonObject.double(key: String, default: Double = 0.0): Double {
    val prim = this[key] as? JsonPrimitive ?: return default
    return prim.doubleOrNull ?: prim.contentOrNull?.toDoubleOrNull() ?: default
}

private fun JsonObject.bool(key: String): Boolean {
    val prim = this[key] as? JsonPrimitive ?: return false
    prim.booleanOrNull?.let { return it }
    val num = prim.intOrNull
    if (num != null) return num != 0
    return prim.contentOrNull.equals("true", ignoreCase = true) || prim.contentOrNull == "1"
}
