package com.wild0408.nanxinshiguang.core.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 当前所处的校园网络环境。
 *
 * 语义与参考实现的 `CampusNetworkState` 一致：
 * - [OnCampus] 已确认处于校内网络，直接连接即可；
 * - [OffCampus] 已确认处于校外，需要校园 VPN；
 * - [Unknown] 无法判定；出于可用性优先，按「校外」处理（需要 VPN）。
 */
enum class CampusNetworkState {
    Unknown,
    OnCampus,
    OffCampus,
}

/**
 * 校园网探测器。具体探测策略由调用方注入，默认实现返回 [CampusNetworkState.Unknown]。
 *
 * 之所以把探测策略留成可注入的函数，是因为「如何判定在校内」在不同学校、
 * 不同权限（是否允许读取 SSID）下差异很大，不适合固化在这个模块里。
 */
fun interface CampusNetworkDetector {
    suspend fun detect(): CampusNetworkState

    /** 默认出网路由变化版本号，每次网络切换时递增，供 UI 监听重探。 */
    val networkChangeVersion: StateFlow<Long>
        get() = DefaultNetworkChangeVersion

    /** 忽略缓存强制重新探测一次。 */
    suspend fun refresh(): CampusNetworkState = detect()
}

private val DefaultNetworkChangeVersion: StateFlow<Long> = MutableStateFlow(0L)

/** 默认探测器：一律返回 [CampusNetworkState.Unknown]。 */
object UnknownCampusNetworkDetector : CampusNetworkDetector {
    override suspend fun detect(): CampusNetworkState = CampusNetworkState.Unknown
}
