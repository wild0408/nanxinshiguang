package com.wild0408.nanxinshiguang.core.network

typealias VpnSession = com.wild0408.nanxinshiguang.core.vpn.VpnSession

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

    fun isHealthy(session: VpnSession): Boolean = true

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
