package com.wild0408.nanxinshiguang.core.network

import android.util.Base64
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.vpn.parseVpnEndpoints
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalService
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import com.wild0408.nanxinshiguang.core.vpn.VpnCredentials
import com.wild0408.nanxinshiguang.core.vpn.VpnRules
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** VPN 凭据链路的可分类失败，便于 UI 给出不同引导。 */
sealed class VpnAuthException(message: String) : IOException(message) {
    /** 未绑定统一门户，无法签名断言。 */
    class NotBound : VpnAuthException("使用校园 VPN 前请先绑定统一门户")

    /** 控制器 CAS 登录未完成（网络或凭据问题）。 */
    class LoginFailed(detail: String) : VpnAuthException("校园 VPN 登录未完成：$detail")

    /** 控制器未下发 clientInfo，通常表示会话未被接受。 */
    class SessionRejected : VpnAuthException("校园 VPN 会话未被控制器接受，请稍后重试")

    /** 控制器身份与本地凭据不一致（换号或解绑后残留）。 */
    class IdentityMismatch : VpnAuthException("校园 VPN 身份与本机凭据不一致，请重新绑定门户")

    /** 控制器返回了非 200 或缺少 token。 */
    class RulesRejected(detail: String) : VpnAuthException("校园 VPN 未返回有效隧道凭据：$detail")
}

/**
 * 校园 VPN 凭据客户端。
 *
 * 职责边界：
 * - 复用现有 [PortalSession] 走控制器 CAS 登录（**控制器是独立 CAS service**，
 *   不能用普通站点 Cookie 顶替，实测验证见项目笔记）；
 * - 从会话 Cookie 读取 [CLIENT_INFO_COOKIE]，解出 `userId` 作为控制器 `uid`；
 * - 请求 `rules/{uid}` 换 `token` 与网关地址；
 * - 解析 `spa_status / spa_port`，本账号实测为 false，要求 SPA 时提示使用官方客户端。
 *
 * 注意：控制器接口本身必须**直连**，因为它正是建立隧道的引导出口。
 */
class VpnAuthClient(
    private val session: PortalSession,
    private val repository: PortalCredentialRepository,
    private val cookieReader: () -> Map<String, String>,
) {

    private data class CachedRules(
        val accountId: String,
        val rules: VpnRules,
        val cachedAt: Long,
    )

    @Volatile
    private var cachedRules: CachedRules? = null

    /**
     * 获取隧道凭据。
     *
     * @param forceRefresh 为 true 时忽略短期内存缓存，强制重新向控制器拉取 rules
     */
    fun currentOwner(): String? = (repository.state.value as? PortalBindingState.Bound)?.bundle?.userId

    suspend fun obtain(forceRefresh: Boolean = false): VpnRules = withContext(Dispatchers.IO) {
        val bundle = awaitBundle()
            ?: throw VpnAuthException.NotBound()

        if (!forceRefresh) {
            val hit = cachedRules
            if (hit != null &&
                hit.accountId == bundle.userId &&
                System.currentTimeMillis() - hit.cachedAt < RULES_CACHE_TTL_MS
            ) {
                AppLog.d(TAG, "rules cache hit endpoint=${hit.rules.credentials.host}:${hit.rules.credentials.port}")
                return@withContext hit.rules
            }
        } else {
            cachedRules = null
        }

        // 1. 已有控制器会话时先直接取 rules，省掉一次完整 CAS 登录。
        readRules(bundle.studentId)?.copy(owner = bundle.userId)?.let { rules ->
            cacheRules(bundle.userId, rules)
            return@withContext rules
        }

        // 2. 会话不可用，走一次控制器 CAS 登录；遇到瞬时网络抖动（如 TLS 握手断开）自动重试 1 次。
        var login = session.ensureLoggedIn(PortalService.VPN_CONTROLLER)
        if (login is PortalLoginResult.NetworkError) {
            AppLog.w(TAG, "vpn controller CAS login transient network error (${login.message}), retrying once")
            login = session.ensureLoggedIn(PortalService.VPN_CONTROLLER)
        }
        when (login) {
            is PortalLoginResult.Success -> Unit
            is PortalLoginResult.CredentialInvalid -> throw VpnAuthException.LoginFailed(login.message)
            is PortalLoginResult.NetworkError -> throw VpnAuthException.LoginFailed(login.message)
            is PortalLoginResult.LoginError -> throw VpnAuthException.LoginFailed(login.message)
            is PortalLoginResult.MultiFactorRequired -> throw VpnAuthException.LoginFailed(
                "新设备登录需要短信验证，请先在门户账号页完成一次验证",
            )
        }

        // 3. 重新读取并解析。
        val rules = readRules(bundle.studentId)?.copy(owner = bundle.userId)
            ?: throw VpnAuthException.RulesRejected("登录成功但未拿到 controller 会话或 tunnel token")
        cacheRules(bundle.userId, rules)
        rules
    }

    /** 清除内存中的短期凭据缓存（握手被拒或解绑账号时使用）。 */
    fun invalidateCache() {
        cachedRules = null
    }

    private suspend fun cacheRules(accountId: String, rules: VpnRules) {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if ((repository.state.value as? PortalBindingState.Bound)?.bundle?.userId != accountId) {
            throw VpnAuthException.IdentityMismatch()
        }
        cachedRules = CachedRules(
            accountId = accountId,
            rules = rules,
            cachedAt = System.currentTimeMillis(),
        )
    }

    /**
     * 等待凭据仓库加载完成后再取 bundle。
     *
     * 应用刚启动时仓库处于 [PortalBindingState.Loading]，此刻直接读会误判为
     * 「未绑定」而拒绝建隧道（实测复现：首屏请求全部回退直连）。
     * 因此这里最多等待 [BINDING_WAIT_MS]，让启动瞬间的请求也能正常走隧道。
     */
    private suspend fun awaitBundle(): com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle? {
        val immediate = repository.state.value
        if (immediate is PortalBindingState.Bound) return immediate.bundle
        if (immediate !is PortalBindingState.Loading) return null

        // 进程由桌面小组件/后台广播冷启动时，MainActivity 尚未创建，无人调用过 repository.load()；
        // 若只干等 state 会卡满 3 秒超时并误判为未绑定。此处主动触发一次加载即可立即拿到凭据。
        runCatching { repository.load() }
        val loaded = repository.state.value
        if (loaded is PortalBindingState.Bound) return loaded.bundle
        if (loaded !is PortalBindingState.Loading) return null

        return withTimeoutOrNull(BINDING_WAIT_MS) {
            repository.state
                .first { it !is PortalBindingState.Loading }
                .let { (it as? PortalBindingState.Bound)?.bundle }
        }
    }

    /**
     * 读取并解析 rules；任一环节不满足都返回 `null`，由调用方决定是否重登。
     *
     * @param expectedStudentId 本地凭据中的学号，用于校验控制器身份
     */
    private suspend fun readRules(expectedStudentId: String?): VpnRules? {
        val info = cookieReader()[CLIENT_INFO_COOKIE]
        if (info == null) {
            AppLog.w(TAG, "readRules: missing $CLIENT_INFO_COOKIE cookie")
            return null
        }
        val decoded = decodeClientInfo(info)
        if (decoded == null) {
            AppLog.w(TAG, "readRules: failed to decode $CLIENT_INFO_COOKIE")
            return null
        }
        val uid = decoded.optString("userId")
        if (!UID_PATTERN.matches(uid)) {
            AppLog.w(TAG, "readRules: invalid userId format (len=${uid.length})")
            return null
        }
        val username = decoded.optString("username")
        if (expectedStudentId != null && username.isNotEmpty() && username != expectedStudentId) {
            throw VpnAuthException.IdentityMismatch()
        }

        val url = "$CONTROLLER/enlink/api/client/user/terminal/rules/$uid"
        val (status, body) = httpGet(url)
        if (status != 200) {
            AppLog.w(TAG, "readRules: HTTP $status from rules endpoint (bodyLen=${body.length})")
            return null
        }
        val json = runCatching { JSONObject(body) }.getOrNull()
        if (json == null) {
            AppLog.w(TAG, "readRules: non-JSON response (len=${body.length})")
            return null
        }
        val code = json.optString("code")
        if (code != "200") {
            AppLog.w(TAG, "readRules: controller rejected code=$code msg=${json.optString("msg").ifBlank { json.optString("message") }}")
            return null
        }
        val data = json.optJSONObject("data")
        if (data == null) {
            AppLog.w(TAG, "readRules: missing data object in response")
            return null
        }
        val token = data.optString("token")
        if (token.isEmpty()) {
            AppLog.w(TAG, "readRules: empty tunnel token in data (keys=${data.keys().asSequence().joinToString(",")})")
            return null
        }

        val endpoints = parseEndpoints(data.optString("server")).distinct()
        val endpoint = endpoints.firstOrNull()
            ?: throw VpnAuthException.RulesRejected("控制器未返回可用网关")

        val spaStatus = data.optString("spa_status").let { it == "true" || it == "1" }
        val spaPort = data.optString("spa_port").toIntOrNull()?.takeIf { it in 1..65535 } ?: DEFAULT_SPA_PORT

        val domainFilters = data.optJSONObject("filter_rules")
            ?.optJSONArray("in_domain_filter")
            ?.let { array -> (0 until array.length()).map { array.optString(it) } }
            .orEmpty()

        AppLog.i(TAG, "rules ok endpoint=${endpoint.first}:${endpoint.second} spa=$spaStatus")
        return VpnRules(
            credentials = VpnCredentials(
                host = endpoint.first,
                port = endpoint.second,
                user = username,
                token = token,
            ),
            endpoints = endpoints,
            requiresSpa = spaStatus,
            spaPort = spaPort,
            inDomainFilters = domainFilters,
        )
    }

    /**
     * 解析控制器下发的网关地址。
     *
     * 实测格式为 `host:port||ip:port||port`：前段是域名，中段是 IP，
     * 尾段只有一个端口号，表示沿用上一段的 host。这里取第一个带 host 的项。
     */
    private fun parseEndpoints(raw: String): List<Pair<String, Int>> = parseVpnEndpoints(raw)

    private fun decodeClientInfo(raw: String): JSONObject? = runCatching {
        // android.util.Base64 没有 URL-safe 的 normalize，需自行归一化。
        val normalized = raw.trim()
            .replace('-', '+')
            .replace('_', '/')
            .let { it.padEnd((it.length + 3) / 4 * 4, '=') }
        JSONObject(Base64.decode(normalized, Base64.DEFAULT).decodeToString())
    }.getOrNull()

    private suspend fun httpGet(url: String): Pair<Int, String> = suspendCancellableCoroutine { cont ->
        val conn = URL(url).openConnection() as HttpURLConnection
        cont.invokeOnCancellation { runCatching { conn.disconnect() } }
        Dispatchers.IO.dispatch(cont.context, Runnable {
            if (!cont.isActive) return@Runnable
            try {
                cont.resume(readResponse(conn))
            } catch (e: Exception) {
                if (cont.isActive) cont.resumeWithException(e)
            }
        })
    }

    private fun readResponse(conn: HttpURLConnection): Pair<Int, String> {
        return try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json, text/plain, */*")
            val cookie = cookieReader().entries.joinToString("; ") { "${it.key}=${it.value}" }
            if (cookie.isNotEmpty()) conn.setRequestProperty("Cookie", cookie)
            val status = conn.responseCode
            val stream = if (status >= 400) conn.errorStream else conn.inputStream
            status to stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val TAG = "VpnAuthClient"
        const val CONTROLLER = "https://client.vpn.nuist.edu.cn"
        const val CLIENT_INFO_COOKIE = "clientInfo"
        const val DEFAULT_SPA_PORT = 62201
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 10_000
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android) NanxinShiguang"
        val UID_PATTERN = Regex("^[a-fA-F0-9]{32}$")

        /** 启动瞬间等待凭据加载完成的上限。 */
        const val BINDING_WAIT_MS = 3_000L

        /** 隧道凭据（token + server）内存缓存有效期：后台断连重建时可省去一次 rules 请求。 */
        const val RULES_CACHE_TTL_MS = 5 * 60_000L
    }
}
