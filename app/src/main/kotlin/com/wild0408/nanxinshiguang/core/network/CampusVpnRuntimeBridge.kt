package com.wild0408.nanxinshiguang.core.network

import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

/** 应用级网关，门户通过该桥延迟取用网关，避免构造期循环依赖。 */
@Single
class CampusVpnRuntimeBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val foreground = MutableStateFlow(false)

    @Volatile
    var gateway: CampusVpnGateway? = null
        private set

    fun setForeground(active: Boolean) {
        foreground.value = active
    }

    private data class Environment(val owner: String?, val network: Long, val active: Boolean)

    fun attachGateway(
        gateway: CampusVpnGateway,
        repository: PortalCredentialRepository,
        detector: CampusNetworkDetector,
        auth: VpnAuthClient,
    ) {
        this.gateway = gateway
        scope.launch {
            var last = Environment(
                (repository.state.value as? PortalBindingState.Bound)?.bundle?.userId,
                detector.networkChangeVersion.value,
                foreground.value,
            )
            combine(repository.state, detector.networkChangeVersion, foreground) { binding, network, active ->
                Environment((binding as? PortalBindingState.Bound)?.bundle?.userId, network, active)
            }.distinctUntilChanged().collectLatest { current ->
                val previous = last
                last = current
                val networkChanged = previous.network != current.network
                if (networkChanged || (previous.owner != null && previous.owner != current.owner)) {
                    withContext(NonCancellable) {
                        auth.invalidateCache()
                        gateway.reset()
                    }
                }
                if (!current.active || current.owner == null) return@collectLatest
                if (networkChanged) delay(450L)
                try {
                    val detected = if (!previous.active) detector.refresh() else detector.detect()
                    when (detected) {
                        CampusNetworkState.OnCampus -> gateway.reset()
                        CampusNetworkState.OffCampus -> gateway.ensureReady()
                        CampusNetworkState.Unknown -> Unit
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // 预连接失败由网关退避，后续业务可按需重试。
                }
            }
        }
    }
}
