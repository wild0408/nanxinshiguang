package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.core.vpn.tunnel.KotlinVpnTunnel
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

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
    private val repository: PortalCredentialRepository,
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

    private val scope = CoroutineScope(SupervisorJob() + platformIoDispatcher)
    private var networkJob: Job? = null

    init {
        setPlatformNetworkChangeListener {
            onNetworkChanged()
        }
    }

    /** 网络路由变化时立即失效旧隧道与探测缓存，短暂等待新网络稳定后自动重连 VPN。 */
    private fun onNetworkChanged() {
        detector.invalidateCache()
        networkJob?.cancel()
        networkJob = scope.launch {
            runCatching { gateway.reset() }
            delay(NETWORK_CHANGE_DEBOUNCE_MS)
            syncVpnForCurrentNetwork()
        }
    }

    /** 应用启动并加载完本地凭据后调用：若已绑定且处于校外（含 Unknown），提前建立隧道。 */
    fun onAppReady() {
        networkJob?.cancel()
        networkJob = scope.launch {
            syncVpnForCurrentNetwork()
        }
    }

    private suspend fun syncVpnForCurrentNetwork() {
        if (!isSharedVpnPlatformEnabled) return
        if (repository.state.value !is PortalBindingState.Bound) return
        val detected = try {
            detector.refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AppLog.w(TAG, "campus probe failed: ${e::class.simpleName}: ${e.message}")
            VpnNetworkState.Unknown
        }
        if (detected == VpnNetworkState.OnCampus) {
            AppLog.i(TAG, "network changed -> on campus, keep VPN disconnected")
            return
        }
        try {
            val session = gateway.ensureReady(userInitiated = true)
            AppLog.i(TAG, "network changed -> VPN ready proxyPort=${session.proxyPort}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AppLog.w(TAG, "network changed -> VPN connect failed: ${e::class.simpleName}: ${e.message}")
        }
    }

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
        const val NETWORK_CHANGE_DEBOUNCE_MS = 450L
    }
}
