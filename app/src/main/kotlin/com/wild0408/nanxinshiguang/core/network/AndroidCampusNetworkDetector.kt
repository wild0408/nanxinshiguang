package com.wild0408.nanxinshiguang.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    private val probeMutex = Mutex()

    @Volatile
    private var cached: CampusNetworkState = CampusNetworkState.Unknown

    @Volatile
    private var cachedAt: Long = 0L

    @Volatile
    private var cacheGeneration: Long = 0L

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
            if (lastNetworkKey?.substringBefore(':') != network.networkHandle.toString()) return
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
        val prev = lastNetworkKey
        lastNetworkKey = key
        // onAvailable 后首次补齐网络能力，属于同一张网络。
        if (prev == "${network.networkHandle}:-1") return
        invalidateCache()
        _networkChangeVersion.value += 1L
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
        readValidCache()?.let { return@withContext it }
        probeMutex.withLock {
            readValidCache()?.let { return@withLock it }
            if (!hasNetwork()) {
                cached = CampusNetworkState.Unknown
                cachedAt = System.currentTimeMillis()
                return@withLock CampusNetworkState.Unknown
            }
            val startGen = cacheGeneration
            val probed = BulletinDetailCampusProbe.detect()
            val finishedAt = System.currentTimeMillis()
            // 探测期间若发生网络切换，不覆盖已被回调清空的缓存
            if (cacheGeneration == startGen) {
                cached = probed
                cachedAt = finishedAt
            }
            probed
        }
    }

    private fun readValidCache(): CampusNetworkState? {
        val hit = cached
        if (cachedAt <= 0L) return null
        val ttl = if (hit == CampusNetworkState.Unknown) UNKNOWN_CACHE_TTL_MS else CACHE_TTL_MS
        return if (System.currentTimeMillis() - cachedAt < ttl) hit else null
    }

    override suspend fun refresh(): CampusNetworkState {
        invalidateCache()
        return detect()
    }

    /** 网络环境变化时调用，下次探测重新执行。 */
    fun invalidateCache() {
        cacheGeneration++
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
        /** 明确结果缓存 5 分钟；网络切换由回调立即失效，无需每分钟重探。 */
        const val CACHE_TTL_MS = 5 * 60_000L

        /** 探测失败/未知状态仅短缓存 15 秒，便于快速恢复。 */
        const val UNKNOWN_CACHE_TTL_MS = 15_000L
    }
}
