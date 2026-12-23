package com.wild0408.nanxinshiguang.feature.booking.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.network.splitCombinedSetCookieHeader
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.feature.portal.data.resolveRelativeUrl
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okio.IOException

private const val BOOKING_HOST = "meeting.nuist.edu.cn"
private const val BOOKING_ORIGIN = "http://meeting.nuist.edu.cn"
private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

/**
 * 校园场馆预约 HTTP 客户端（基于 Ktor）。
 *
 * 关键约束：
 * 1. `meeting.nuist.edu.cn` 仅支持明文 HTTP；使用 Ktor CIO 原生 Socket 引擎通信，
 *    避免修改全局 `network_security_config.xml` 影响 TLS。
 * 2. 禁止访问站点根目录 `/`；CAS 换票严格固定入口 `/wechat/bookingPortal/portal.html`。
 * 3. 会话态由同源 Session Cookie 维持；遇到 302 跳回 CAS 或 401/403 时自动清 Cookie 重换票一次。
 */
class CampusBookingClient(
    private val ticket: suspend (force: Boolean) -> BookingResult<String>,
) {
    private val http = HttpClientFactory.createDirectClient(
        connectTimeoutMs = 10_000L,
        socketTimeoutMs = 20_000L,
        requestTimeoutMs = 25_000L,
        followRedirects = false,
    )

    private val authMutex = Mutex()
    private var session: Session? = null
    private var failedLogin: Pair<TimeMark, BookingResult<Nothing>>? = null

    // 每次换票使用独立的 Cookie 容器，旧请求不得修改新会话。
    private class Session {
        val cookies = MutableStateFlow(emptyMap<String, String>())
    }

    fun close() = http.close()

    suspend fun getLoginUser(): BookingResult<BookingUser> =
        executeApi(method = "GET", path = "user/getLoginUser") { envelope ->
            val user = CampusBookingParser.parseLoginUser(envelope)
            if (user != null) BookingResult.Success(user)
            else BookingResult.Error("未能解析当前预约用户信息")
        }

    suspend fun getEventDetail(eventId: String, fallbackBookWay: Int = 2): BookingResult<BookingEventDetail> =
        executeApi(
            method = "POST",
            path = "event/detail",
            body = buildJsonObject { put("id", eventId) },
        ) { envelope ->
            val detail = CampusBookingParser.parseEventDetail(envelope, fallbackBookWay)
            if (detail != null) BookingResult.Success(detail)
            else BookingResult.Error("未能解析场馆详情")
        }

    suspend fun getRules(eventId: String, categoryCode: String): BookingResult<List<BookingRuleItem>> =
        executeApi(
            method = "POST",
            path = "rule/instances/list",
            body = buildJsonObject {
                put("categoryCode", categoryCode)
                put("eventId", eventId)
            },
        ) { envelope ->
            BookingResult.Success(CampusBookingParser.parseRuleList(envelope))
        }

    suspend fun getVisibleDates(eventId: String): BookingResult<List<String>> =
        executeApi(
            method = "POST",
            path = "date/visible/searchByEvent",
            body = buildJsonObject { put("eventId", eventId) },
        ) { envelope ->
            BookingResult.Success(CampusBookingParser.parseVisibleDates(envelope))
        }

    suspend fun getCourtSlotsByDate(eventId: String, date: String): BookingResult<List<BookingResourceSlots>> =
        executeApi(
            method = "POST",
            path = "date/slot/searchByDate",
            body = buildJsonObject {
                put("eventId", eventId)
                put("date", date)
            },
        ) { envelope ->
            BookingResult.Success(CampusBookingParser.parseCourtSlots(envelope))
        }

    suspend fun getSpaceResources(
        eventId: String,
        date: String,
        pageNum: Int = 1,
        pageSize: Int = 50,
    ): BookingResult<List<BookingSpaceResource>> =
        executeApi(
            method = "POST",
            path = "resource/list",
            body = buildJsonObject {
                put("eventId", eventId)
                put("bookDate", date)
                put("fuzzy", "")
                putJsonObject("pager") {
                    put("pageNum", pageNum)
                    put("pageSize", pageSize)
                }
                put("propertyIds", JsonArray(emptyList()))
                put("startTime", "")
                put("endTime", "")
            },
        ) { envelope ->
            BookingResult.Success(CampusBookingParser.parseSpaceResources(envelope))
        }

    suspend fun submitBooking(selection: BookingSlotSelection): BookingResult<BookingSubmitResult> =
        executeApi(
            method = "POST",
            path = "book/afterConfirm",
            body = buildJsonObject {
                put("eventId", selection.eventId)
                put("extAttr", "")
                put("payAmount", 0)
                put(
                    "records",
                    buildJsonArray {
                        addJsonObject {
                            put("bookDate", selection.date)
                            put("bookSlotId", selection.slot.slotId)
                            put("bookSlot", selection.slot.displayTimeRange)
                            put("number", 1)
                            put("price", selection.slot.price)
                            put("resourceId", selection.resourceId)
                            put("slotOrder", selection.slot.slotOrder)
                            put("seatIds", JsonArray(emptyList()))
                            put("scheduleId", selection.slot.scheduleId)
                            put("resourceName", selection.resourceName)
                        }
                    },
                )
            },
        ) { envelope ->
            BookingResult.Success(CampusBookingParser.parseSubmitResult(envelope))
        }

    suspend fun getMyBookings(
        bookStatus: Int? = null,
        pageNum: Int = 1,
        pageSize: Int = 30,
    ): BookingResult<List<BookingMineItem>> =
        executeApi(
            method = "POST",
            path = "mine/list",
            body = buildJsonObject {
                if (bookStatus == null) {
                    put("bookStatus", JsonNull)
                } else {
                    put("bookStatus", bookStatus)
                }
                put("startDate", "")
                put("endDate", "")
                put("eventName", "")
                putJsonObject("pager") {
                    put("pageNum", pageNum)
                    put("pageSize", pageSize)
                }
            },
        ) { envelope ->
            BookingResult.Success(CampusBookingParser.parseMineList(envelope))
        }

    suspend fun getMyBookingDetail(bookMineId: String): BookingResult<BookingMineDetail> =
        executeApi(
            method = "POST",
            path = "mine/detail",
            body = buildJsonObject { put("bookMineId", bookMineId) },
        ) { envelope ->
            val detail = CampusBookingParser.parseMineDetail(envelope)
            if (detail != null) BookingResult.Success(detail)
            else BookingResult.Error("未能解析预约详情")
        }

    suspend fun cancelBooking(bookMineId: String): BookingResult<String> =
        executeApi(
            method = "POST",
            path = "mine/cancel",
            body = buildJsonObject { put("id", bookMineId) },
        ) { envelope ->
            BookingResult.Success(envelope.message.ifBlank { "已取消预约" })
        }

    private suspend fun <T> executeApi(
        method: String,
        path: String,
        body: JsonObject? = null,
        parse: (CampusBookingParser.ApiEnvelope) -> BookingResult<T>,
    ): BookingResult<T> = withContext(platformIoDispatcher) {
        val url = "${CampusBookingCatalog.API_BASE_URL}/$path"
        var attempt = 0
        while (attempt < 2) {
            try {
                val active = when (val login = ensureSession()) {
                    is BookingResult.Success -> login.data
                    is BookingResult.Error -> return@withContext login
                    is BookingResult.NotLoggedIn -> return@withContext login
                    is BookingResult.NetworkError -> return@withContext login
                }
                val response = active.sendRaw(method, url, body)
                active.harvestCookies(response)
                val status = response.status.value
                val location = response.headers[HttpHeaders.Location].orEmpty()
                val text = response.bodyAsText()

                val isSessionExpired = status == 401 || status == 403 ||
                    (status in 300..399 && isAuthRedirect(location)) ||
                    text.trimStart().startsWith("<")

                if (isSessionExpired) {
                    authMutex.withLock { if (session === active) session = null }
                    // 预约与取消均不可安全重放。响应不确定时让用户先检查订单。
                    if (path == "book/afterConfirm" || path == "mine/cancel") {
                        return@withContext BookingResult.Error("会话已失效，请先刷新我的预约核对结果")
                    }
                    attempt++
                    continue
                }

                if (status !in 200..299) {
                    return@withContext BookingResult.Error("预约服务返回 HTTP $status")
                }

                val envelope = CampusBookingParser.parseEnvelope(text)
                    ?: return@withContext BookingResult.Error("预约服务响应格式异常")

                if (!envelope.isSuccess) {
                    val msg = envelope.message.ifBlank { "预约服务拒绝了请求（状态码 ${envelope.status}）" }
                    return@withContext BookingResult.Error(msg)
                }

                return@withContext parse(envelope)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                return@withContext BookingResult.NetworkError("无法连接场馆预约服务，请检查网络后重试")
            } catch (e: Exception) {
                return@withContext BookingResult.Error("场馆预约请求失败")
            }
        }
        BookingResult.NotLoggedIn("统一门户会话已失效，请重新登录")
    }

    private suspend fun ensureSession(): BookingResult<Session> = authMutex.withLock {
        session?.let { return@withLock BookingResult.Success(it) }
        // 首页并行查询多个场馆，避免故障时逐个触发门户认证。
        failedLogin?.let { (whenFailed, error) ->
            if (whenFailed.elapsedNow().inWholeSeconds < 3) return@withLock error
        }
        val active = Session()
        val failure = try {
            active.redeemTicket(force = false)
        } catch (e: IOException) {
            BookingResult.NetworkError("无法连接场馆预约服务，请检查网络后重试")
        }
        if (failure != null) {
            failedLogin = TimeSource.Monotonic.markNow() to failure
            return@withLock failure
        }
        failedLogin = null
        session = active
        BookingResult.Success(active)
    }

    private suspend fun Session.redeemTicket(force: Boolean): BookingResult<Nothing>? {
        var url = when (val login = ticket(force)) {
            is BookingResult.Success -> login.data
            is BookingResult.Error -> return login
            is BookingResult.NotLoggedIn -> return login
            is BookingResult.NetworkError -> return login
        }
        if (!isBookingTicketUrl(url)) return BookingResult.Error("门户未返回有效的场馆预约票据")
        repeat(8) {
            val response = sendRaw("GET", url, null)
            harvestCookies(response)
            val status = response.status.value
            val ready = cookies.value.isNotEmpty()
            if (status in 200..299 && ready) return null
            if (status !in 300..399) return BookingResult.Error("预约会话建立失败（HTTP $status）")
            val location = response.headers[HttpHeaders.Location]
                ?: return BookingResult.Error("预约换票重定向缺少目标地址")
            url = resolveRelativeUrl(url, location)
            if (isAuthRedirect(url)) {
                if (force) return BookingResult.NotLoggedIn("统一认证会话已过期")
                cookies.value = emptyMap()
                return redeemTicket(force = true)
            }
            if (!isBookingOrigin(url)) return BookingResult.Error("预约门户返回了未知重定向地址")
            if (Url(url).encodedPath.trim('/').isEmpty()) {
                return if (ready) null else BookingResult.Error("预约门户入口异常重定向")
            }
        }
        return BookingResult.Error("预约会话跳转次数过多")
    }

    private suspend fun Session.sendRaw(
        method: String,
        url: String,
        body: JsonObject?,
    ): HttpResponse {
        val cookieHeader = cookies.value.entries.joinToString("; ") { it.key + "=" + it.value }
        return if (method == "POST") {
            http.post(url) {
                header(HttpHeaders.UserAgent, MOBILE_UA)
                header(HttpHeaders.Accept, "application/json, text/plain, */*")
                header(HttpHeaders.Referrer, CampusBookingCatalog.PORTAL_ENTRY_URL)
                header(HttpHeaders.Origin, BOOKING_ORIGIN)
                if (cookieHeader.isNotBlank()) {
                    header(HttpHeaders.Cookie, cookieHeader)
                }
                contentType(ContentType.Application.Json)
                setBody((body ?: JsonObject(emptyMap())).toString())
            }
        } else {
            http.get(url) {
                header(HttpHeaders.UserAgent, MOBILE_UA)
                header(HttpHeaders.Accept, "application/json, text/plain, */*")
                header(HttpHeaders.Referrer, CampusBookingCatalog.PORTAL_ENTRY_URL)
                if (cookieHeader.isNotBlank()) {
                    header(HttpHeaders.Cookie, cookieHeader)
                }
            }
        }
    }

    private fun Session.harvestCookies(response: HttpResponse) {
        val setCookies = response.headers.getAll(HttpHeaders.SetCookie).orEmpty()
        if (setCookies.isEmpty()) return
        cookies.update { previous ->
            val next = previous.toMutableMap()
            setCookies.flatMap(::splitCombinedSetCookieHeader).forEach { raw ->
                val pair = raw.substringBefore(';').split('=', limit = 2)
                if (pair.size == 2) {
                    val key = pair[0].trim()
                    val value = pair[1].trim()
                    if (key.isNotEmpty()) {
                        if (value.isEmpty() || value.equals("deleted", ignoreCase = true)) {
                            next.remove(key)
                        } else {
                            next[key] = value
                        }
                    }
                }
            }
            next
        }
    }

    private fun isAuthRedirect(url: String): Boolean =
        url.contains("authserver.nuist.edu.cn", ignoreCase = true) ||
            url.contains("/authserver/login", ignoreCase = true)
}

private fun isBookingOrigin(raw: String): Boolean = runCatching {
    val url = Url(raw)
    url.protocol.name == "http" && url.host == BOOKING_HOST && url.port == 80 &&
        url.user == null && url.password == null &&
        url.segments.none { it == "." || it == ".." || '/' in it || '\\' in it }
}.getOrDefault(false)

internal fun isBookingTicketUrl(raw: String): Boolean =
    isBookingOrigin(raw) && Url(raw).run {
        encodedPath == "/wechat/bookingPortal/portal.html" && !parameters["ticket"].isNullOrBlank()
    }
