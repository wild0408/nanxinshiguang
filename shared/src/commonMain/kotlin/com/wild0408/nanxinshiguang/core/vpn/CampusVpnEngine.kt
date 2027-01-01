package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.core.vpn.tunnel.KotlinVpnTunnel
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.resolvedAccountId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class CampusVpnRoute(
    val proxyPort: Int,
    val engineId: Long,
)

/**
 * 共享端校园 VPN 运行时：持有隧道网关、校园网探测器与认证客户端。
 *
 * 仅在 [isSharedVpnPlatformEnabled] 为 true 的平台（iOS、HarmonyOS）实际建立隧道；
 * 其他平台 [resolveRoute] 直接返回 null，保持直连零回归。
 */
class CampusVpnEngine(
    portalSessionProvider: () -> KtorPortalSession,
    private val repository: PortalCredentialRepository,
    val detector: SharedCampusNetworkDetector = DefaultSharedCampusNetworkDetector(),
) : CampusVpnRouteProvider {
    private val authClient = VpnAuthClient(
        session = portalSessionProvider(),
        repository = repository,
    )
    private val tunnel = KotlinVpnTunnel(authClient)

    val gateway: CampusVpnGateway = CampusVpnGateway(tunnel).also { created ->
        tunnel.onTargetConnected = created::targetConnected
        tunnel.onTunnelDead = { engineId -> created.invalidate(engineId) }
    }

    val stateFlow: StateFlow<CampusVpnGateway.State> get() = gateway.stateFlow

    private val scope = CoroutineScope(SupervisorJob() + platformIoDispatcher)
    private var networkJob: Job? = null

    private var activeAccountId: String? = null

    init {
        setPlatformNetworkChangeListener {
            onNetworkChanged()
        }
        setPlatformAppForegroundListener {
            onAppForeground()
        }
    }

    /** 网络路由变化时立即失效旧隧道与探测缓存，短暂等待新网络稳定后自动重连 VPN。 */
    private fun onNetworkChanged() {
        detector.invalidateCache()
        authClient.invalidateCache()
        networkJob?.cancel()
        networkJob = scope.launch {
            gateway.reset()
            delay(NETWORK_CHANGE_DEBOUNCE_MS)
            syncVpnForCurrentNetwork("network changed")
        }
    }

    /**
     * 回到前台时补一次网络检查：
     * - 已有就绪隧道保持复用，避免无谓重连；
     * - 未就绪时重新探测并尝试建立隧道（覆盖后台期间网络切换但未收到回调的场景）。
     */
    private fun onAppForeground() {
        detector.invalidateCache()
        authClient.invalidateCache()
        if (networkJob?.isActive == true) return
        networkJob = scope.launch {
            syncVpnForCurrentNetwork("app foreground")
        }
    }

    /** 应用启动并加载完本地凭据后调用：若已绑定且确认处于校外，立即提前建立隧道。 */
    fun onAppReady() {
        networkJob?.cancel()
        networkJob = scope.launch {
            val bound = repository.state.value as? PortalBindingState.Bound ?: return@launch
            val accountId = bound.bundle.resolvedAccountId()
            if (activeAccountId != null && activeAccountId != accountId) {
                gateway.reset()
                authClient.invalidateCache()
            }
            activeAccountId = accountId
            syncVpnForCurrentNetwork("app ready")
        }
    }

    private suspend fun probeFreshNetworkState(): VpnNetworkState = try {
        withTimeoutOrNull(PROBE_TIMEOUT_MS) { detector.refresh() } ?: VpnNetworkState.Unknown
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        AppLog.w(TAG, "campus probe failed: ${e::class.simpleName}: ${e.message}")
        VpnNetworkState.Unknown
    }

    private suspend fun syncVpnForCurrentNetwork(reason: String) {
        if (!isSharedVpnPlatformEnabled) return
        if (repository.state.value !is PortalBindingState.Bound) return
        val detected = probeFreshNetworkState()
        if (detected == VpnNetworkState.OnCampus) {
            if (gateway.currentState() !is CampusVpnGateway.State.Disconnected) {
                gateway.reset()
            }
            AppLog.i(TAG, "$reason -> on campus, keep VPN disconnected")
            return
        }
        if (detected != VpnNetworkState.OffCampus) {
            AppLog.i(TAG, "$reason -> probe unknown, skip pre-connect")
            return
        }
        var attempt = 0
        while (attempt < SYNC_MAX_ATTEMPTS) {
            attempt++
            try {
                val session = gateway.ensureReady()
                AppLog.i(TAG, "$reason -> VPN ready proxyPort=${session.proxyPort} attempt=$attempt")
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                AppLog.w(
                    TAG,
                    "$reason -> VPN connect failed attempt=$attempt/$SYNC_MAX_ATTEMPTS: " +
                        "${e::class.simpleName}: ${e.message}",
                )
                if (attempt >= SYNC_MAX_ATTEMPTS) return
                if (repository.state.value !is PortalBindingState.Bound) return
                authClient.invalidateCache()
                delay(SYNC_RETRY_DELAYS_MS[attempt - 1])
            }
        }
    }

    override suspend fun resolveRoute(url: String): CampusVpnRoute? {
        if (!isSharedVpnPlatformEnabled) return null
        val host = CampusVpnRoutePolicy.hostOfUrl(url)
        if (!CampusVpnRoutePolicy.needsTunnel(host)) return null
        return resolveTunnelWhenOffCampus(allowWhenUnknown = false)
    }

    override suspend fun resolveFallbackTunnelRoute(url: String): CampusVpnRoute? {
        if (!isSharedVpnPlatformEnabled) return null
        val host = CampusVpnRoutePolicy.hostOfUrl(url)
        if (!CampusVpnRoutePolicy.needsTunnel(host) &&
            !CampusVpnRoutePolicy.supportsTunnelFallback(host)
        ) return null
        return resolveTunnelWhenOffCampus(allowWhenUnknown = true)
    }

    private suspend fun resolveTunnelWhenOffCampus(allowWhenUnknown: Boolean): CampusVpnRoute? {
        if (!gateway.isAvailable || repository.state.value !is PortalBindingState.Bound) return null
        val detected = try {
            withTimeoutOrNull(ROUTE_PROBE_TIMEOUT_MS) { detector.detect() } ?: VpnNetworkState.Unknown
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            VpnNetworkState.Unknown
        }
        if (detected == VpnNetworkState.OnCampus) return null
        if (detected != VpnNetworkState.OffCampus && !allowWhenUnknown) return null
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

    override suspend fun recoverRoute(url: String, failedEngineId: Long): CampusVpnRoute? {
        val active = gateway.currentState() as? CampusVpnGateway.State.Ready
        if (active?.session?.engineId == failedEngineId && !tunnel.isHealthy(active.session)) {
            gateway.invalidate(failedEngineId)
        }
        detector.invalidateCache()
        delay(ROUTE_RECOVERY_DELAY_MS)
        return resolveFallbackTunnelRoute(url)
    }

    override fun invalidateNetworkCache() {
        detector.invalidateCache()
    }

    suspend fun invalidate(engineId: Long) {
        gateway.invalidate(engineId)
    }

    suspend fun reset() {
        networkJob?.cancel()
        activeAccountId = null
        authClient.invalidateCache()
        gateway.reset()
    }

    fun close() {
        setPlatformNetworkChangeListener(null)
        setPlatformAppForegroundListener(null)
        networkJob?.cancel()
        tunnel.close()
        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            try {
                gateway.close()
            } finally {
                scope.cancel()
            }
        }
    }

    private companion object {
        const val TAG = "CampusVpnEngine"
        const val NETWORK_CHANGE_DEBOUNCE_MS = 450L
        const val PROBE_TIMEOUT_MS = 5_000L
        const val ROUTE_PROBE_TIMEOUT_MS = 5_000L
        const val ROUTE_RECOVERY_DELAY_MS = 300L
        const val SYNC_MAX_ATTEMPTS = 3
        val SYNC_RETRY_DELAYS_MS = longArrayOf(2_100L, 4_100L)
    }
}
