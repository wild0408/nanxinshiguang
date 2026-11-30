package com.wild0408.nanxinshiguang.data.network

import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * 网段兜底判定。
 *
 * 仅在「公告详情页探测失败」时使用，作用是**避免误判成校外**：
 * 探测超时通常意味着网络异常，而不是确实在校外。
 *
 * 已知校园出口/网段：
 * - `202.195.224.0/19`（实测公告站 202.195.228.229、图书馆 202.195.229.61、
 *   VPN 网关 202.195.225.220 均在此段）
 */
internal object SubnetCampusMatcher {

    fun onCampusSubnet(): Boolean = runCatching {
        NetworkInterface.getNetworkInterfaces().toList().any { iface ->
            if (!iface.isUp) return@any false
            iface.inetAddresses.toList().any { address ->
                address is Inet4Address && !address.isLoopbackAddress &&
                    CAMPUS_SUBNETS.any { (prefix, mask) -> inSubnet(address.address, prefix, mask) }
            }
        }
    }.getOrDefault(false)

    private fun inSubnet(address: ByteArray, prefix: IntArray, maskBits: Int): Boolean {
        if (address.size != 4) return false
        val ip = ((address[0].toInt() and 0xFF) shl 24) or
            ((address[1].toInt() and 0xFF) shl 16) or
            ((address[2].toInt() and 0xFF) shl 8) or
            (address[3].toInt() and 0xFF)
        val net = (prefix[0] shl 24) or (prefix[1] shl 16) or (prefix[2] shl 8) or prefix[3]
        val mask = if (maskBits == 0) 0 else (-1 shl (32 - maskBits))
        return (ip and mask) == (net and mask)
    }

    private val CAMPUS_SUBNETS = listOf(
        intArrayOf(202, 195, 224, 0) to 19,
    )
}
