package com.wild0408.nanxinshiguang.core.network

/**
 * 一次已建立的校园 VPN 隧道。
 *
 * 业务侧只关心「本地 HTTP 代理地址 + 认证凭据」，
 * 不应依赖底层究竟是原生内核、纯 Kotlin 实现还是外部进程。
 *
 * @param engineId 隧道标识，用于精确作废某一次失败请求所用的旧隧道
 * @param proxyPort 本地回环代理端口
 * @param proxyToken 代理认证令牌，只存在于内存
 */
data class VpnSession(
    val engineId: Long,
    val proxyPort: Int,
    val proxyToken: String,
)

/**
 * 隧道实现接口。
 *
 * 第 1 期只提供空实现（[UnavailableVpnTunnel]），保证上层选路逻辑、
 * 状态机与 HTTP 出口可以先行落地并通过编译与回归测试；
 * 第 3 期再替换为真实内核，调用方无需改动。
 */
interface VpnTunnel {
    /** 当前构建是否具备建立隧道的能力。 */
    val isAvailable: Boolean

    /** 建立隧道；失败应抛出异常，由网关统一记账与退避。 */
    suspend fun establish(): VpnSession

    /** 释放隧道；实现方必须容忍重复调用。 */
    suspend fun release(session: VpnSession)
}

/**
 * 占位实现：不具备隧道能力。
 *
 * 在真实内核接入前，所有业务请求都会走直连，
 * 因此校内、校外行为与改造前完全一致，不存在回归风险。
 */
object UnavailableVpnTunnel : VpnTunnel {
    override val isAvailable: Boolean = false

    override suspend fun establish(): VpnSession =
        throw UnsupportedOperationException("当前构建尚未接入校园 VPN 隧道内核")

    override suspend fun release(session: VpnSession) = Unit
}
