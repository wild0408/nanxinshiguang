package com.wild0408.nanxinshiguang.data.booking

import android.util.Log
import com.wild0408.nanxinshiguang.data.portal.PortalLoginResult
import com.wild0408.nanxinshiguang.data.portal.PortalService
import com.wild0408.nanxinshiguang.data.portal.PortalSession
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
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
import org.koin.core.annotation.Single
import java.io.IOException
import java.net.URI

private const val LOG_TAG = "CampusBookingClient"
private const val BOOKING_HOST = "meeting.nuist.edu.cn"
private const val BOOKING_ORIGIN = "http://meeting.nuist.edu.cn"
private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

/**
 * 校园场馆预约 HTTP 客户端（基于 Ktor CIO）。
 *
 * 关键约束：
 * 1. `meeting.nuist.edu.cn` 仅支持明文 HTTP；使用 Ktor CIO 原生 Socket 引擎通信，
 *    避免修改全局 `network_security_config.xml` 影响 TLS。
 * 2. 禁止访问站点根目录 `/`；CAS 换票严格固定入口 `/wechat/bookingPortal/portal.html`。
 * 3. 会话态由同源 Session Cookie 维持；遇到 302 跳回 CAS 或 401/403 时自动清 Cookie 重换票一次。
 */
@Single
class CampusBookingClient(
    private val portalSession: PortalSession,
) {
    private val http = HttpClient(CIO) {
        followRedirects = false
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
            requestTimeoutMillis = 25_000
        }
    }

    private val authMutex = Mutex()
    private val cookieLock = Any()
    private val cookies = linkedMapOf<String, String>()

    @Volatile
    private var sessionReady: Boolean = false

    fun clearSession() {
        synchronized(cookieLock) {
            cookies.clear()
        }
        sessionReady = false
    }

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
    ): BookingResult<T> = withContext(Dispatchers.IO) {
        val url = "${CampusBookingCatalog.API_BASE_URL}/$path"
        var attempt = 0
        while (attempt < 2) {
            val authFailure = ensureSession(force = attempt > 0)
            if (authFailure != null) return@withContext authFailure

            try {
                val response = sendRaw(method = method, url = url, body = body)
                harvestCookies(response)
                val status = response.status.value
                val location = response.headers[HttpHeaders.Location].orEmpty()
                val text = response.bodyAsText()

                val isSessionExpired = status == 401 || status == 403 ||
                    (status in 300..399 && isAuthRedirect(location)) ||
                    text.trimStart().startsWith("<")

                if (isSessionExpired) {
                    Log.d(LOG_TAG, "booking session expired on $path (status=$status), re-authenticating")
                    clearSession()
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
            } catch (e: IOException) {
                Log.w(LOG_TAG, "booking request io error on $path: ${e.message}")
                return@withContext BookingResult.NetworkError("无法连接场馆预约服务，请检查网络后重试")
            } catch (e: Exception) {
                Log.e(LOG_TAG, "booking request error on $path", e)
                return@withContext BookingResult.Error(e.message ?: "场馆预约请求失败")
            }
        }
        BookingResult.NotLoggedIn("统一门户会话已失效，请重新登录")
    }

    private suspend fun ensureSession(force: Boolean): BookingResult<Nothing>? {
        if (!force && sessionReady && hasCookies()) return null
        return authMutex.withLock {
            if (!force && sessionReady && hasCookies()) return@withLock null
            if (force) clearSession()

            val loginResult = if (force) {
                portalSession.verifyCredential(PortalService.BOOKING)
            } else {
                portalSession.ensureLoggedIn(PortalService.BOOKING)
            }
            when (loginResult) {
                is PortalLoginResult.CredentialInvalid ->
                    return@withLock BookingResult.NotLoggedIn(loginResult.message)
                is PortalLoginResult.MultiFactorRequired ->
                    return@withLock BookingResult.NotLoggedIn("新设备登录需要短信验证，请先前往门户账号页验证")
                is PortalLoginResult.NetworkError ->
                    return@withLock BookingResult.NetworkError(loginResult.message)
                is PortalLoginResult.LoginError ->
                    return@withLock BookingResult.Error(loginResult.message)
                is PortalLoginResult.Success -> {
                    val ticketUrl = loginResult.landingUrl
                    val redeemed = redeemTicket(ticketUrl)
                    if (redeemed != null) {
                        // 如果带缓存的 CASTGC 换票失败且尚未强制重登，强制刷新一次 CAS 会话再换票
                        if (!force) {
                            clearSession()
                            val retryLogin = portalSession.verifyCredential(PortalService.BOOKING)
                            if (retryLogin is PortalLoginResult.Success) {
                                val retryRedeem = redeemTicket(retryLogin.landingUrl)
                                if (retryRedeem == null) return@withLock null
                                return@withLock retryRedeem
                            }
                        }
                        return@withLock redeemed
                    }
                    null
                }
            }
        }
    }

    /**
     * 消费 CAS ticket 并建立 `meeting.nuist.edu.cn` 会话 Cookie。
     * 严格禁止跳转到根目录 `/`。
     */
    private suspend fun redeemTicket(initialUrl: String): BookingResult<Nothing>? {
        var currentUrl = initialUrl
        if (!isAllowedBookingUrl(currentUrl)) {
            Log.w(LOG_TAG, "unexpected ticket url host/path, aborting redeem")
            return BookingResult.Error("门户认证返回了意外的预约地址")
        }
        try {
            repeat(8) {
                val response = sendRaw(method = "GET", url = currentUrl, body = null)
                harvestCookies(response)
                val status = response.status.value
                if (status !in 300..399) {
                    if (status in 200..299 && hasCookies()) {
                        sessionReady = true
                        return null
                    }
                    return BookingResult.Error("预约会话建立失败（HTTP $status）")
                }
                val location = response.headers[HttpHeaders.Location]
                    ?: return BookingResult.Error("预约换票重定向缺少目标地址")
                val nextUrl = URI(currentUrl).resolve(location).toString()
                if (isAuthRedirect(nextUrl)) {
                    Log.d(LOG_TAG, "ticket redeem redirected back to authserver")
                    return BookingResult.NotLoggedIn("统一认证会话已过期")
                }
                if (isRootPath(nextUrl)) {
                    // 严禁访问根目录：此时通常已完成 ticket 验签并下发 Cookie，直接结束跳转
                    if (hasCookies()) {
                        sessionReady = true
                        return null
                    }
                    return BookingResult.Error("预约门户入口异常重定向")
                }
                if (!isAllowedBookingUrl(nextUrl)) {
                    if (hasCookies()) {
                        sessionReady = true
                        return null
                    }
                    return BookingResult.Error("预约门户返回了未知重定向地址")
                }
                currentUrl = nextUrl
            }
            return if (hasCookies()) {
                sessionReady = true
                null
            } else {
                BookingResult.Error("预约会话跳转次数过多")
            }
        } catch (e: IOException) {
            Log.w(LOG_TAG, "redeem ticket io error: ${e.message}")
            return BookingResult.NetworkError("无法连接场馆预约服务，请检查网络后重试")
        } catch (e: Exception) {
            Log.e(LOG_TAG, "redeem ticket error", e)
            return BookingResult.Error(e.message ?: "预约登录换票失败")
        }
    }

    private suspend fun sendRaw(
        method: String,
        url: String,
        body: JsonObject?,
    ): HttpResponse {
        val cookieHeader = buildCookieHeader()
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

    private fun harvestCookies(response: HttpResponse) {
        val setCookies = response.headers.getAll(HttpHeaders.SetCookie).orEmpty()
        if (setCookies.isEmpty()) return
        synchronized(cookieLock) {
            setCookies.forEach { raw ->
                val pair = raw.substringBefore(';').split('=', limit = 2)
                if (pair.size == 2) {
                    val key = pair[0].trim()
                    val value = pair[1].trim()
                    if (key.isNotEmpty()) {
                        if (value.isEmpty() || value.equals("deleted", ignoreCase = true)) {
                            cookies.remove(key)
                        } else {
                            cookies[key] = value
                        }
                    }
                }
            }
        }
    }

    private fun hasCookies(): Boolean = synchronized(cookieLock) { cookies.isNotEmpty() }

    private fun buildCookieHeader(): String = synchronized(cookieLock) {
        cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun isAuthRedirect(url: String): Boolean =
        url.contains("authserver.nuist.edu.cn", ignoreCase = true) ||
            url.contains("/authserver/login", ignoreCase = true)

    private fun isRootPath(url: String): Boolean = runCatching {
        val path = URI(url).path.orEmpty()
        path.isEmpty() || path == "/"
    }.getOrDefault(false)

    private fun isAllowedBookingUrl(url: String): Boolean = runCatching {
        val uri = URI(url)
        uri.host.equals(BOOKING_HOST, ignoreCase = true) && !isRootPath(url)
    }.getOrDefault(false)
}
