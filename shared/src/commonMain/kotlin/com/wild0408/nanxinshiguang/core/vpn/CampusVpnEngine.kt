package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.vpn.tunnel.KotlinVpnTunnel
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow

data class CampusVpnRoute(
    val proxyPort: Int,
    val engineId: Long,
)

/**
 * 共享端校园 VPN 运行时：持有隧道网关、校园网探测器与认证客户端。
 *
 * 仅在 [isSharedVpnPlatformEnabled] 为 true 的平台（iOS）实际建立隧道；
 * 其他平台 [resolveRoute] 直接返回 null，保持直连零回归。
 */
class CampusVpnEngine(
    portalSessionProvider: () -> KtorPortalSession,
    repository: PortalCredentialRepository,
    val detector: SharedCampusNetworkDetector = DefaultSharedCampusNetworkDetector(),
) {
    private val authClient = VpnAuthClient(
        session = portalSessionProvider(),
        repository = repository,
    )
    private val tunnel = KotlinVpnTunnel(authClient)

    val gateway: CampusVpnGateway = CampusVpnGateway(tunnel).also { created ->
        tunnel.onTunnelDead = { engineId -> created.invalidate(engineId) }
    }

    val stateFlow: StateFlow<CampusVpnGateway.State> get() = gateway.stateFlow

    suspend fun resolveRoute(url: String): CampusVpnRoute? {
        if (!isSharedVpnPlatformEnabled) return null
        val host = CampusVpnRoutePolicy.hostOfUrl(url)
        if (!CampusVpnRoutePolicy.needsTunnel(host)) return null
        if (!gateway.isAvailable) return null
        val onCampus = try {
            detector.detect() == VpnNetworkState.OnCampus
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
        if (onCampus) return null
        return try {
            val session = gateway.ensureReady()
            CampusVpnRoute(proxyPort = session.proxyPort, engineId = session.engineId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AppLog.w(TAG, "vpn not ready, fallback direct: ${e::class.simpleName}: ${e.message}")
            null
        }
    }

    suspend fun invalidate(engineId: Long) {
        gateway.invalidate(engineId)
    }

    suspend fun reset() {
        gateway.reset()
    }

    private companion object {
        const val TAG = "CampusVpnEngine"
    }
}
