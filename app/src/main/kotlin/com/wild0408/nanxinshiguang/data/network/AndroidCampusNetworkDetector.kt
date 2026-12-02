package com.wild0408.nanxinshiguang.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * 校园网探测器：判定当前是否可以直接访问校内资源。
 *
 * 判据：**公告详情页是否被重定向到认证页**（校外会跳 auth.htm）。
 * 这与业务真实体验完全一致——它回答的正是「我能不能拿到校内内容」。
 *
 * 三个关键设计：
 * 1. **监听默认出网路由切换**：优先使用 `registerDefaultNetworkCallback`，
 *    仅在默认网络句柄或传输类型（Wi-Fi / 蜂窝 / VPN）实际变化时失效缓存并递增版本号，
 *    避免 Wi-Fi 信号强度波动刷屏触发无效重探。
 * 2. **向外暴露 [networkChangeVersion]**：UI 可订阅网络变化事件并按需防抖重探，
 *    实时切换「校内直连 / 校外通道」展示。
 * 3. **探测失败不臆断为校内**：断网或超时一律返回 [CampusNetworkState.Unknown]，交由上层处理。
 */
class AndroidCampusNetworkDetector(
    private val context: Context,
) : CampusNetworkDetector {

    @Volatile
    private var cached: CampusNetworkState = CampusNetworkState.Unknown

    @Volatile
    private var cachedAt: Long = 0L

    @Volatile
    private var lastNetworkKey: String? = null

    private val _networkChangeVersion = MutableStateFlow(0L)
    override val networkChangeVersion: StateFlow<Long> = _networkChangeVersion.asStateFlow()

    /** 记录注册时使用的回调，便于注销。 */
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            notifyNetworkChanged(network, null)
        }

        override fun onLost(network: Network) {
            lastNetworkKey = null
            invalidateCache()
            _networkChangeVersion.value += 1L
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
        ) {
            notifyNetworkChanged(network, networkCapabilities)
        }
    }

    private fun notifyNetworkChanged(network: Network, caps: NetworkCapabilities?) {
        val transportMask = if (caps != null) {
            var mask = 0
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) mask = mask or 1
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) mask = mask or 2
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) mask = mask or 4
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) mask = mask or 8
            mask
        } else {
            -1
        }
        val key = "${network.networkHandle}:$transportMask"
        if (key == lastNetworkKey) return
        // 首次拿到有效网络且此前为 null 时，若尚未探测过也递增一次确保 UI 刷新
        val prev = lastNetworkKey
        lastNetworkKey = key
        invalidateCache()
        if (prev != null || cached == CampusNetworkState.Unknown) {
            _networkChangeVersion.value += 1L
        }
    }

    @Volatile
    private var observing = false

    /** 开始监听默认网络变化；重复调用安全。 */
    fun startObserving() {
        if (observing) return
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return
        runCatching {
            manager.registerDefaultNetworkCallback(networkCallback)
            observing = true
        }.onFailure {
            runCatching {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                manager.registerNetworkCallback(request, networkCallback)
                observing = true
            }
        }
    }

    /** 停止监听（页面销毁时调用，避免泄漏）。 */
    fun stopObserving() {
        if (!observing) return
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return
        runCatching { manager.unregisterNetworkCallback(networkCallback) }
        observing = false
    }

    override suspend fun detect(): CampusNetworkState = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val hit = cached
        if (hit != CampusNetworkState.Unknown && now - cachedAt < CACHE_TTL_MS) {
            return@withContext hit
        }
        if (!hasNetwork()) {
            cached = CampusNetworkState.Unknown
            cachedAt = now
            return@withContext CampusNetworkState.Unknown
        }
        val probed = BulletinDetailCampusProbe.detect()
        cached = probed
        cachedAt = now
        probed
    }

    override suspend fun refresh(): CampusNetworkState {
        invalidateCache()
        return detect()
    }

    /** 网络环境变化时调用，下次探测重新执行。 */
    fun invalidateCache() {
        cached = CampusNetworkState.Unknown
        cachedAt = 0L
    }

    private fun hasNetwork(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private companion object {
        /** 探测结果缓存时长；网络切换由回调立即失效，因此这里可以放宽。 */
        const val CACHE_TTL_MS = 60_000L
    }
}
