package com.wild0408.nanxinshiguang.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Android 校园网探测器。
 *
 * 判定策略（按可靠性从高到低）：
 * 1. 处于 Wi-Fi 且本机 IPv4 私网地址落在校园内网段 → [CampusNetworkState.OnCampus]；
 * 2. 未联网 → [CampusNetworkState.Unknown]（此时建隧道也没有意义，交由上层报网络错误）；
 * 3. 其余情况 → [CampusNetworkState.OffCampus]。
 *
 * 这里刻意**不使用 SSID**：Android 10+ 读取 SSID 需要定位权限，
 * 对一个「可选加速」功能来说权限代价过高。内网网段判定已足够。
 */
class AndroidCampusNetworkDetector(
    private val context: Context,
) : CampusNetworkDetector {

    override suspend fun detect(): CampusNetworkState = withContext(Dispatchers.IO) {
        if (!hasNetwork()) return@withContext CampusNetworkState.Unknown
        if (onCampusSubnet()) CampusNetworkState.OnCampus else CampusNetworkState.OffCampus
    }

    private fun hasNetwork(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun onCampusSubnet(): Boolean = runCatching {
        NetworkInterface.getNetworkInterfaces().toList().any { iface ->
            if (!iface.isUp) return@any false
            iface.inetAddresses.toList().any { address ->
                address is Inet4Address && !address.isLoopbackAddress &&
                    CAMPUS_SUBNETS.any { (prefix, mask) -> inSubnet(address.address, prefix, mask) }
            }
        }
    }.getOrDefault(false)

    private fun inSubnet(address: ByteArray, prefix: IntArray, maskBits: Int): Boolean {
        if (address.size != 4 ) return false
        val ip = ((address[0].toInt() and 0xFF) shl 24) or
            ((address[1].toInt() and 0xFF) shl 16) or
            ((address[2].toInt() and 0xFF) shl 8) or
            (address[3].toInt() and 0xFF)
        val net = (prefix[0] shl 24) or (prefix[1] shl 16) or (prefix[2] shl 8) or prefix[3]
        val mask = if (maskBits == 0) 0 else (-1 shl (32 - maskBits))
        return (ip and mask) == (net and mask)
    }

    private companion object {
        /**
         * 校园内网段。仅在探测到这些网段时才认为「已在校内」。
         *
         * 202.195.224.0/19 覆盖实测下发的 202.195.225.220 网关所在段；
         * 10.0.0.0/8、172.16.0.0/12、192.168.0.0/16 是校内常见的私网分配，
         * 但因其同时可能出现在家庭网络，**不单独据此判定在校内**，
         * 需配合上层「已登录校园门户」等信号使用。
         */
        val CAMPUS_SUBNETS = listOf(
            intArrayOf(202, 195, 224, 0) to 19,
        )
    }
}
