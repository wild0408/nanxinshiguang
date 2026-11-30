package com.wild0408.nanxinshiguang.data.network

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
}

/** 默认探测器：一律返回 [CampusNetworkState.Unknown]。 */
object UnknownCampusNetworkDetector : CampusNetworkDetector {
    override suspend fun detect(): CampusNetworkState = CampusNetworkState.Unknown
}
