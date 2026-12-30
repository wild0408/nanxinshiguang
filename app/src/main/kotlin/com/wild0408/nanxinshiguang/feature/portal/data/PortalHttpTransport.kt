package com.wild0408.nanxinshiguang.feature.portal.data

import android.webkit.CookieManager
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.network.CampusHosts
import com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector
import com.wild0408.nanxinshiguang.core.network.CampusNetworkState
import com.wild0408.nanxinshiguang.core.network.CampusRequest
import com.wild0408.nanxinshiguang.core.network.CampusRoutePolicy
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

internal const val PORTAL_AUTH_SERVER = "https://authserver.nuist.edu.cn"
internal const val PORTAL_LOGIN_PATH = "/authserver/login"
internal const val PORTAL_ORIGIN = PORTAL_AUTH_SERVER
internal const val PORTAL_LOG_TAG = "PortalSession"
private const val PORTAL_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:155.0) Gecko/20100101 Firefox/155.0"

internal val portalJson = Json { ignoreUnknownKeys = true }

internal fun parsePortalJsonObject(body: String): JsonObject? =
    runCatching { portalJson.parseToJsonElement(body) as? JsonObject }.getOrNull()

internal fun portalJsonString(value: String): String = Json.encodeToString(value)

internal data class PortalHttpRequest(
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
        ) = PortalHttpRequest("GET", url, referer = referer, accept = accept)

        fun getJson(url: String) = PortalHttpRequest("GET", url, accept = "application/json")

        fun postJson(url: String, body: String, referer: String) = PortalHttpRequest(
            method = "POST",
            url = url,
            body = body,
            contentType = "application/json;charset=utf-8",
            referer = referer,
            origin = PORTAL_ORIGIN,
            accept = "application/json, text/javascript, */*; q=0.01",
            requestedWith = true,
        )

        fun postForm(
            url: String,
            form: Map<String, String?>,
            referer: String,
            origin: String = PORTAL_ORIGIN,
            accept: String = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        ) = PortalHttpRequest(
            method = "POST",
            url = url,
            body = form.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value.orEmpty())}" },
            contentType = "application/x-www-form-urlencoded; charset=UTF-8",
            referer = referer,
            origin = origin,
            accept = accept,
            requestedWith = true,
        )

        private fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
    }
}

internal data class PortalHttpResponse(
    val status: Int,
    val body: String,
    val headers: Map<String, String>,
    val url: String,
)

internal class PortalHttpTransport {

    /**
     * 校园 VPN 网关与探测器提供者：由 DI 注入。
     *
     * 用**提供者函数**而非直接实例，是为了打破循环依赖：
     * `VpnAuthClient` 依赖 `PortalSession`，而网关又依赖 `VpnAuthClient`。
     * 未注入时行为与改造前完全一致（全直连）。
     */
    var campusVpnGatewayProvider: (() -> CampusVpnGateway?)? = null
    var campusNetworkDetectorProvider: (() -> CampusNetworkDetector?)? = null

    /** 正在建立隧道；期间的同域请求必须直连，避免自锁。 */
    private val establishingTunnel = AtomicBoolean(false)

    private val cookies = linkedMapOf<String, String>()

    fun cookieSnapshot(): Map<String, String> = cookies.toMap()

    fun cookie(name: String): String? = cookies[name]

    fun getCookie(name: String): String? =
        cookies.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    fun hasCookieIgnoreCase(name: String): Boolean =
        cookies.keys.any { it.equals(name, ignoreCase = true) }

    fun setCookie(name: String, value: String) {
        cookies[name] = value
    }

    fun removeCookie(name: String) {
        cookies.keys.removeAll { it.equals(name, ignoreCase = true) }
    }

    fun clearCookies(includeWebView: Boolean = false) {
        cookies.clear()
        if (includeWebView) CookieManager.getInstance().removeAllCookies(null)
    }

    fun importPersistentCookiesFromWebView() {
        val volatileNames = setOf("JSESSIONID", "CASTGC", "MOD_AUTH_CAS", "route")
        runCatching {
            val cm = CookieManager.getInstance()
            listOf(PORTAL_AUTH_SERVER, "$PORTAL_AUTH_SERVER$PORTAL_LOGIN_PATH").forEach { url ->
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

    fun syncCookiesToWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            // 清除旧路径下同名会话 Cookie，避免 WebView 同时携带多个 CASTGC/JSESSIONID 导致 CAS 登录循环。
            mapOf(
                "CASTGC" to listOf("/", "/authserver"),
                "JSESSIONID" to listOf("/", "/authserver", "/personalInfo"),
                "MOD_AUTH_CAS" to listOf("/", "/authserver"),
                "route" to listOf("/", "/authserver", "/personalInfo"),
            ).forEach { (name, paths) ->
                paths.forEach { path ->
                    cm.setCookie(PORTAL_ORIGIN, "$name=; Max-Age=0; Path=$path")
                }
            }
            cookies.forEach { (k, v) ->
                val path = if (k.equals("CASTGC", ignoreCase = true)) "/authserver" else "/"
                cm.setCookie(PORTAL_ORIGIN, "$k=$v; Path=$path")
            }
            cm.flush()
        }
    }

    suspend fun follow(
        initial: PortalHttpRequest,
        stopAtTicket: Boolean = false,
        stopAtIcardJwt: Boolean = false,
        stopAtVpnCookie: Boolean = false,
    ): PortalHttpResponse {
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
                AppLog.d(PORTAL_LOG_TAG, "captured vpn controller session cookie before SPA landing")
                return response.copy(url = nextUrl)
            }
            if ((stopAtTicket && containsTicket(nextUrl)) || (stopAtIcardJwt && containsIcardJwt(nextUrl))) {
                AppLog.d(PORTAL_LOG_TAG, "captured service ticket before final landing")
                return response.copy(url = nextUrl)
            }
            if (!visited.add(nextUrl)) {
                // 同一 URL 再次出现：继续跟随也不会改变结果，交给调用方判定登录态。
                AppLog.d(PORTAL_LOG_TAG, "redirect loop detected at ${nextUrl.substringBefore('?')}, stop following")
                return response.copy(url = nextUrl)
            }
            AppLog.d(PORTAL_LOG_TAG, "redirect location=" + nextUrl.substringBefore('?') + " queryKeys=" + queryKeys(nextUrl))
            response = request(PortalHttpRequest.get(nextUrl))
        }
        return response
    }

    suspend fun request(request: PortalHttpRequest): PortalHttpResponse {
        val host = runCatching { URL(request.url).host }.getOrNull().orEmpty().lowercase()
        val firstConn = openCampusAware(request.url, host = host, forceTunnel = false)
        return try {
            executeHttpRequest(firstConn, request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (!shouldFallbackToTunnel(host)) throw e
            AppLog.w(
                PORTAL_LOG_TAG,
                "direct request to $host failed (${e::class.simpleName}: ${e.message}), retrying via campus VPN tunnel",
            )
            val tunnelConn = openForcedTunnelOrNull(request.url) ?: throw e
            val resp = executeHttpRequest(tunnelConn, request)
            rememberTemporaryTunnelHost(host)
            resp
        }
    }

    private fun executeHttpRequest(
        connection: HttpURLConnection,
        request: PortalHttpRequest,
    ): PortalHttpResponse {
        connection.instanceFollowRedirects = false
        // 直连建链超时收敛至 8s，避免教务系统校外直连丢包时每次干等 30s 才切 VPN 兜底
        if (connection.connectTimeout <= 0 || connection.connectTimeout > DIRECT_CONNECT_TIMEOUT_MS) {
            connection.connectTimeout = DIRECT_CONNECT_TIMEOUT_MS
        }
        if (connection.readTimeout <= 0) connection.readTimeout = DEFAULT_READ_TIMEOUT_MS
        connection.requestMethod = request.method
        connection.setRequestProperty("User-Agent", PORTAL_USER_AGENT)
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
        val headers = connection.headerFields.entries
            .mapNotNull { (key, values) -> key?.lowercase()?.let { it to values.firstOrNull().orEmpty() } }
            .toMap()
        AppLog.d(PORTAL_LOG_TAG, "http ${request.method} ${request.url.substringBefore('?')} -> $status location=${headers["location"] != null}")
        return PortalHttpResponse(status, body, headers, connection.url.toString())
    }

    /**
     * 按域名决定是否走校园 VPN。
     *
     * - 白名单域名（如双创 `cxxf` / `cxcyjy`）校外默认走隧道；
     * - 普通校园业务域（如 `jwxt.nuist.edu.cn`）优先直连；若 10 分钟内曾因校外直连超时成功降级到隧道，
     *   在非校内状态下直接走隧道，避免后续请求反复踩连接超时。
     * - `authserver.nuist.edu.cn` 与 VPN 引导域始终强制直连，防止 CAS 登录与建隧道互相等待死锁。
     */
    private suspend fun openCampusAware(
        url: String,
        host: String,
        forceTunnel: Boolean,
    ): HttpURLConnection {
        val whitelisted = CampusRoutePolicy.needsTunnel(host)
        val tempTunneled = !whitelisted && isTemporaryTunnelHost(host)
        if (!forceTunnel && !whitelisted && !tempTunneled) {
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
            if (tempTunneled && !forceTunnel) {
                val onCampus = runCatching { detector.detect() == CampusNetworkState.OnCampus }.getOrDefault(false)
                if (onCampus) {
                    temporaryTunnelHosts.remove(host)
                    return URL(url).openConnection() as HttpURLConnection
                }
                return runCatching {
                    CampusRequest.openForcedTunnelConnection(url, gateway, timeoutMs = TUNNEL_TIMEOUT_MS)
                }.getOrElse {
                    URL(url).openConnection() as HttpURLConnection
                }
            }
            return CampusRequest.openConnection(
                url = url,
                gateway = gateway,
                detector = detector,
                timeoutMs = TUNNEL_TIMEOUT_MS,
            )
        } finally {
            establishingTunnel.set(false)
        }
    }

    private fun shouldFallbackToTunnel(host: String): Boolean {
        if (host.isBlank()) return false
        if (CampusRoutePolicy.needsTunnel(host)) return false
        if (!CampusHosts.isCampusHost(host)) return false
        if (CampusHosts.isVpnBootstrapHost(host)) return false
        if (host.equals("authserver.nuist.edu.cn", ignoreCase = true)) return false
        val gateway = campusVpnGatewayProvider?.invoke() ?: return false
        return gateway.isAvailable
    }

    private suspend fun openForcedTunnelOrNull(url: String): HttpURLConnection? {
        if (!establishingTunnel.compareAndSet(false, true)) return null
        return try {
            val gateway = campusVpnGatewayProvider?.invoke() ?: return null
            if (!gateway.isAvailable) return null
            CampusRequest.openForcedTunnelConnection(url, gateway, timeoutMs = TUNNEL_TIMEOUT_MS)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Throwable) {
            AppLog.w(PORTAL_LOG_TAG, "vpn tunnel fallback failed: ${e::class.simpleName}: ${e.message}")
            null
        } finally {
            establishingTunnel.set(false)
        }
    }

    private fun rememberTemporaryTunnelHost(host: String) {
        if (host.isNotBlank()) {
            temporaryTunnelHosts[host] = System.currentTimeMillis() + TEMP_TUNNEL_HOST_TTL_MS
        }
    }

    private fun isTemporaryTunnelHost(host: String): Boolean {
        val expiresAt = temporaryTunnelHosts[host] ?: return false
        if (System.currentTimeMillis() > expiresAt) {
            temporaryTunnelHosts.remove(host)
            return false
        }
        return true
    }

    private companion object {
        const val DIRECT_CONNECT_TIMEOUT_MS = 8_000
        const val DEFAULT_READ_TIMEOUT_MS = 25_000
        const val TUNNEL_TIMEOUT_MS = 25_000
        const val TEMP_TUNNEL_HOST_TTL_MS = 10 * 60 * 1000L
        val temporaryTunnelHosts = ConcurrentHashMap<String, Long>()
    }

    fun containsTicket(url: String): Boolean =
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
            AppLog.w(PORTAL_LOG_TAG, "rewrote leaked icard internal redirect -> https://icard.nuist.edu.cn$normalizedPath")
            rewritten
        }.getOrDefault(nextUrl)

    private fun queryKeys(url: String): String =
        runCatching {
            URI(url).rawQuery.orEmpty().split('&')
                .mapNotNull { it.substringBefore('=').takeIf(String::isNotBlank) }
                .joinToString(",")
                .ifBlank { "-" }
        }.getOrDefault("?")

    fun isLoginResponse(response: PortalHttpResponse): Boolean =
        response.status == 401 || response.status == 403 ||
            response.url.contains("/authserver/login", ignoreCase = true) ||
            response.body.contains("name=\"execution\"", ignoreCase = true) &&
            response.body.contains("authserver/login", ignoreCase = true)

    fun isLaborLoginResponse(response: PortalHttpResponse): Boolean =
        response.status == 401 || response.status == 403 ||
            response.url.contains("/AuthServer/Login", ignoreCase = true) ||
            response.url.contains("/UnifiedAuth", ignoreCase = true) ||
            response.body.contains("统一身份认证登录")
}
