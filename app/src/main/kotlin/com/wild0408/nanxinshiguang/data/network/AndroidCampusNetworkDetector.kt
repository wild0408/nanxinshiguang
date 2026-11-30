package com.wild0408.nanxinshiguang.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 校园网探测器：判定当前是否可以直接访问校内资源。
 *
 * 判据：**公告详情页是否被重定向到认证页**（校外会跳 auth.htm）。
 * 这与业务真实体验完全一致——它回答的正是「我能不能拿到校内内容」。
 *
 * 两个关键设计：
 * 1. **网络变化立即失效缓存**：注册 `NetworkCallback`，一旦切换网络就把缓存清空。
 *    否则从校内切到校外后、缓存未过期时仍会按「校内」直连，表现为访问失败。
 * 2. **探测失败不臆断为校内**：以前用网段兜底把超时判成 `OnCampus`，
 *    结果断网或校园网关不可达时既不直连成功、也不去建隧道。
 *    现在探测失败一律返回 [CampusNetworkState.Unknown]，交由上层尝试隧道。
 */
class AndroidCampusNetworkDetector(
    private val context: Context,
) : CampusNetworkDetector {

    @Volatile
    private var cached: CampusNetworkState = CampusNetworkState.Unknown

    @Volatile
    private var cachedAt: Long = 0L

    /** 记录注册时使用的回调，便于注销。 */
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = invalidateCache()
        override fun onLost(network: Network) = invalidateCache()
        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
        ) = invalidateCache()
    }

    @Volatile
    private var observing = false

    /** 开始监听网络变化；重复调用安全。 */
    fun startObserving() {
        if (observing) return
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            manager.registerNetworkCallback(request, networkCallback)
            observing = true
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
        // 有网络才能真正探测；完全无网时直接返回 Unknown，由上层决定是否建隧道。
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
