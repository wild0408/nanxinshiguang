package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.MultiplatformPortalService
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.concurrent.Volatile
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * 共享端校园 VPN 控制器凭据客户端：
 * 复用统一门户会话完成控制器 CAS 登录，读取 clientInfo Cookie 换取规则与隧道令牌。
 */
class VpnAuthClient(
    private val session: KtorPortalSession,
    private val repository: PortalCredentialRepository,
    private val directClient: HttpClient = HttpClientFactory.createDirectClient(
        connectTimeoutMs = 10_000L,
        requestTimeoutMs = 20_000L,
        socketTimeoutMs = 10_000L,
        followRedirects = false,
    ),
) {
    private data class CachedRules(
        val accountId: String,
        val rules: VpnRules,
        val cachedAt: Long,
    )

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedRules: CachedRules? = null

    fun currentOwner(): String? = (repository.state.value as? PortalBindingState.Bound)?.bundle?.userId

    suspend fun obtain(forceRefresh: Boolean = false): VpnRules {
        val bundle = awaitBundle() ?: throw VpnAuthException.NotBound()
        if (!forceRefresh) {
            val hit = cachedRules
            if (hit != null &&
                hit.accountId == bundle.userId &&
                currentTimeMillis() - hit.cachedAt < RULES_CACHE_TTL_MS
            ) {
                AppLog.d(TAG, "rules cache hit endpoint=${hit.rules.credentials.host}:${hit.rules.credentials.port}")
                return hit.rules
            }
        } else {
            cachedRules = null
        }

        readRules(bundle.studentId)?.copy(owner = bundle.userId)?.let { rules ->
            cacheRules(bundle.userId, rules)
            return rules
        }

        var login = session.ensureLoggedIn(MultiplatformPortalService.VPN_CONTROLLER)
        if (login is KtorPortalLoginOutcome.NetworkError) {
            AppLog.w(TAG, "vpn controller CAS login transient network error (${login.message}), retrying once")
            login = session.ensureLoggedIn(MultiplatformPortalService.VPN_CONTROLLER)
        }
        when (login) {
            is KtorPortalLoginOutcome.Success -> Unit
            is KtorPortalLoginOutcome.CredentialInvalid -> throw VpnAuthException.LoginFailed(login.message)
            is KtorPortalLoginOutcome.NetworkError -> throw VpnAuthException.LoginFailed(login.message)
            is KtorPortalLoginOutcome.Error -> throw VpnAuthException.LoginFailed(login.message)
            is KtorPortalLoginOutcome.MultiFactorRequired -> throw VpnAuthException.LoginFailed(
                "新设备登录需要短信验证，请先在门户账号页完成一次验证",
            )
        }

        val rules = readRules(bundle.studentId)?.copy(owner = bundle.userId)
            ?: throw VpnAuthException.RulesRejected("登录成功但未拿到 controller 会话或 tunnel token")
        cacheRules(bundle.userId, rules)
        return rules
    }

    fun invalidateCache() {
        cachedRules = null
    }

    private suspend fun cacheRules(accountId: String, rules: VpnRules) {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if ((repository.state.value as? PortalBindingState.Bound)?.bundle?.userId != accountId) {
            throw VpnAuthException.IdentityMismatch()
        }
        cachedRules = CachedRules(accountId = accountId, rules = rules, cachedAt = currentTimeMillis())
    }

    private suspend fun awaitBundle(): com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle? {
        val immediate = repository.state.value
        if (immediate is PortalBindingState.Bound) return immediate.bundle
        if (immediate !is PortalBindingState.Loading) return null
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

    @OptIn(ExperimentalEncodingApi::class)
    private suspend fun readRules(expectedStudentId: String?): VpnRules? {
        val info = session.cookieValue(CLIENT_INFO_COOKIE, CONTROLLER_HOST).takeIf { it.isNotEmpty() } ?: return null
        val decoded = decodeClientInfo(info) ?: return null
        val uid = decoded["userId"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (!UID_PATTERN.matches(uid)) return null
        val username = decoded["username"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (expectedStudentId != null && username.isNotEmpty() && username != expectedStudentId) {
            throw VpnAuthException.IdentityMismatch()
        }

        val url = "$CONTROLLER/enlink/api/client/user/terminal/rules/$uid"
        val (status, body) = httpGet(url)
        if (status != 200) return null
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        if (root["code"]?.jsonPrimitive?.contentOrNull != "200") return null
        val data = root["data"] as? JsonObject ?: return null
        val token = data["token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (token.isEmpty()) return null

        val endpoints = parseVpnEndpoints(data["server"]?.jsonPrimitive?.contentOrNull.orEmpty()).distinct()
        val endpoint = endpoints.firstOrNull()
            ?: throw VpnAuthException.RulesRejected("控制器未返回可用网关")
        val spaRaw = data["spa_status"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val spaStatus = spaRaw == "true" || spaRaw == "1"
        val spaPort = data["spa_port"]?.jsonPrimitive?.contentOrNull
            ?.toIntOrNull()
            ?.takeIf { it in 1..65535 }
            ?: DEFAULT_SPA_PORT
        val domainFilters = (data["filter_rules"] as? JsonObject)
            ?.get("in_domain_filter") as? JsonArray
        val filters = domainFilters?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()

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
            inDomainFilters = filters,
        )
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun decodeClientInfo(raw: String): JsonObject? = runCatching {
        val normalized = raw.trim()
            .replace('-', '+')
            .replace('_', '/')
            .let { it.padEnd((it.length + 3) / 4 * 4, '=') }
        val text = Base64.decode(normalized).decodeToString()
        json.parseToJsonElement(text) as? JsonObject
    }.getOrNull()

    private suspend fun httpGet(url: String): Pair<Int, String> = withContext(platformIo) {
        val response = directClient.get(url) {
            header(HttpHeaders.UserAgent, USER_AGENT)
            header(HttpHeaders.Accept, "application/json, text/plain, */*")
            session.cookieHeaderForUrl(url)?.let { header(HttpHeaders.Cookie, it) }
        }
        response.status.value to response.bodyAsText()
    }

    private companion object {
        const val TAG = "VpnAuthClient"
        const val CONTROLLER = "https://client.vpn.nuist.edu.cn"
        const val CONTROLLER_HOST = "client.vpn.nuist.edu.cn"
        const val CLIENT_INFO_COOKIE = "clientInfo"
        const val DEFAULT_SPA_PORT = 62201
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android) NanxinShiguang"
        val UID_PATTERN = Regex("^[a-fA-F0-9]{32}$")
        const val BINDING_WAIT_MS = 3_000L
        const val RULES_CACHE_TTL_MS = 5 * 60_000L
        val platformIo = com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
    }
}
