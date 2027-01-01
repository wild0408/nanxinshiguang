package com.wild0408.nanxinshiguang.core.vpn

/**
 * 共享端校园 VPN 会话：本地回环 HTTP CONNECT 代理 + 用于精确失效的引擎编号。
 */
data class VpnSession(
    val engineId: Long,
    val proxyPort: Int,
    val proxyToken: String = "",
)

/**
 * 跨平台隧道实现接口。
 */
interface VpnTunnel {
    val isAvailable: Boolean
    suspend fun establish(): VpnSession
    fun isHealthy(session: VpnSession): Boolean = true
    suspend fun release(session: VpnSession)
}

object UnavailableVpnTunnel : VpnTunnel {
    override val isAvailable: Boolean = false

    override suspend fun establish(): VpnSession =
        throw VpnSocketException("当前构建尚未接入校园 VPN 隧道内核")

    override suspend fun release(session: VpnSession) = Unit
}

class VpnSocketException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

data class VpnCredentials(
    val host: String,
    val port: Int,
    val user: String,
    val token: String,
)

data class VpnRules(
    val credentials: VpnCredentials,
    val requiresSpa: Boolean,
    val spaPort: Int,
    val inDomainFilters: List<String>,
    val owner: String? = null,
    val endpoints: List<Pair<String, Int>> = listOf(credentials.host to credentials.port),
)

sealed class VpnAuthException(message: String) : Exception(message) {
    class NotBound : VpnAuthException("使用校园 VPN 前请先绑定统一门户")
    class LoginFailed(detail: String) : VpnAuthException("校园 VPN 登录未完成：$detail")
    class SessionRejected : VpnAuthException("校园 VPN 会话未被控制器接受，请稍后重试")
    class IdentityMismatch : VpnAuthException("校园 VPN 身份与本机凭据不一致，请重新绑定门户")
    class RulesRejected(detail: String) : VpnAuthException("校园 VPN 未返回有效隧道凭据：$detail")
}
