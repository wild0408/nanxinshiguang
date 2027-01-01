package com.wild0408.nanxinshiguang.core.network.tunnel

import com.wild0408.nanxinshiguang.core.network.VpnAuthClient
import com.wild0408.nanxinshiguang.core.network.VpnSession
import com.wild0408.nanxinshiguang.core.network.VpnTunnel
import com.wild0408.nanxinshiguang.core.vpn.tunnel.KotlinVpnTunnel as SharedTunnel

/** Android 保留原生门户认证，隧道建立、回滚和释放复用共享实现。 */
class KotlinVpnTunnel(authClient: VpnAuthClient) : VpnTunnel {
    private val delegate = SharedTunnel(authClient::obtain, authClient::currentOwner)

    override val isAvailable: Boolean get() = delegate.isAvailable

    var onTargetConnected: ((Long) -> Unit)?
        get() = delegate.onTargetConnected
        set(value) { delegate.onTargetConnected = value }

    var onTunnelDead: (suspend (Long) -> Unit)?
        get() = delegate.onTunnelDead
        set(value) { delegate.onTunnelDead = value }

    override suspend fun establish(): VpnSession = delegate.establish()
    override fun isHealthy(session: VpnSession): Boolean = delegate.isHealthy(session)
    override suspend fun release(session: VpnSession) = delegate.release(session)
}
