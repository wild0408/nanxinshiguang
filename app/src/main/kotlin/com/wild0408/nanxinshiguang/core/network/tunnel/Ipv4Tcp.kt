package com.wild0408.nanxinshiguang.core.network.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.security.SecureRandom
import kotlin.random.Random

/**
 * 最小 IPv4/TCP 报文构造器。
 *
 * 只实现隧道探测与后续最小 TCP 栈需要的部分：校验和、SYN、ACK、RST、PSH。
 * 这是**协议基础构件**，不涉及任何第三方实现细节。
 */
internal object Ipv4Tcp {

    const val PROTO_TCP = 6

    /** 构造一个 IPv4 + TCP 包。 */
    fun buildPacket(
        srcIp: String,
        dstIp: String,
        srcPort: Int,
        dstPort: Int,
        seq: Long,
        ack: Long,
        flags: Int,
        payload: ByteArray = ByteArray(0),
        window: Int = 65535,
    ): ByteArray {
        val tcpHeader = ByteArray(20)
        tcpHeader[0] = (srcPort shr 8).toByte()
        tcpHeader[1] = srcPort.toByte()
        tcpHeader[2] = (dstPort shr 8).toByte()
        tcpHeader[3] = dstPort.toByte()
        writeU32(tcpHeader, 4, seq)
        writeU32(tcpHeader, 8, ack)
        tcpHeader[12] = ((5 shl 4) and 0xF0).toByte() // dataOffset=5
        tcpHeader[13] = flags.toByte()
        tcpHeader[14] = (window shr 8).toByte()
        tcpHeader[15] = window.toByte()

        val srcBytes = InetAddress.getByName(srcIp).address
        val dstBytes = InetAddress.getByName(dstIp).address

        // TCP 校验和需要伪首部
        val pseudo = ByteArrayOutputStream()
        pseudo.write(srcBytes)
        pseudo.write(dstBytes)
        pseudo.write(0)
        pseudo.write(PROTO_TCP)
        val tcpLen = tcpHeader.size + payload.size
        pseudo.write((tcpLen shr 8) and 0xFF)
        pseudo.write(tcpLen and 0xFF)
        pseudo.write(tcpHeader)
        pseudo.write(payload)
        val csum = checksum(pseudo.toByteArray())
        tcpHeader[16] = (csum shr 8).toByte()
        tcpHeader[17] = csum.toByte()

        val totalLen = 20 + tcpLen
        val header = ByteArray(20)
        header[0] = 0x45
        header[2] = (totalLen shr 8).toByte()
        header[3] = totalLen.toByte()
        header[8] = 64 // TTL
        header[9] = PROTO_TCP.toByte()
        srcBytes.copyInto(header, 12)
        dstBytes.copyInto(header, 16)
        val ipCsum = checksum(header)
        header[10] = (ipCsum shr 8).toByte()
        header[11] = ipCsum.toByte()

        return header + tcpHeader + payload
    }

    /** 解析 IPv4+TCP 头，便于探测时校验响应。 */
    data class ParsedTcp(
        val srcIp: String,
        val dstIp: String,
        val srcPort: Int,
        val dstPort: Int,
        val seq: Long,
        val ack: Long,
        val flags: Int,
        val payload: ByteArray,
        /** 对端通告窗口。 */
        val window: Int? = null,
    ) {
        val isSyn: Boolean get() = flags and 0x02 != 0
        val isAck: Boolean get() = flags and 0x10 != 0
        val isFin: Boolean get() = flags and 0x01 != 0
        val isRst: Boolean get() = flags and 0x04 != 0
        val isPsh: Boolean get() = flags and 0x08 != 0
    }

    fun parse(packet: ByteArray): ParsedTcp? {
        if (packet.size < 40) return null
        if ((packet[0].toInt() and 0xF0) shr 4 != 4) return null
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || packet.size < ihl + 20) return null
        if ((packet[9].toInt() and 0xFF) != PROTO_TCP) return null
        val srcIp = ipString(packet, 12)
        val dstIp = ipString(packet, 16)
        val tcp = ihl
        val srcPort = readU16(packet, tcp)
        val dstPort = readU16(packet, tcp + 2)
        val seq = readU32(packet, tcp + 4)
        val ack = readU32(packet, tcp + 8)
        val dataOffset = (packet[tcp + 12].toInt() and 0xF0) shr 4
        if (dataOffset < 5) return null
        val headerLen = dataOffset * 4
        val flags = packet[tcp + 13].toInt() and 0xFF
        val totalLen = readU16(packet, 2)
        val payloadStart = tcp + headerLen
        val payloadEnd = minOf(packet.size, totalLen)
        val payload = if (payloadEnd > payloadStart) {
            packet.copyOfRange(payloadStart, payloadEnd)
        } else {
            ByteArray(0)
        }
        val window = readU16(packet, tcp + 14)
        return ParsedTcp(srcIp, dstIp, srcPort, dstPort, seq, ack, flags, payload, window)
    }

    private fun ipString(packet: ByteArray, offset: Int): String =
        "${packet[offset].toInt() and 0xFF}.${packet[offset + 1].toInt() and 0xFF}." +
            "${packet[offset + 2].toInt() and 0xFF}.${packet[offset + 3].toInt() and 0xFF}"

    private fun readU16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

    private fun readU32(bytes: ByteArray, offset: Int): Long =
        ((bytes[offset].toLong() and 0xFF) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 8) or
            (bytes[offset + 3].toLong() and 0xFF)

    private fun writeU32(bytes: ByteArray, offset: Int, value: Long) {
        bytes[offset] = (value shr 24).toByte()
        bytes[offset + 1] = (value shr 16).toByte()
        bytes[offset + 2] = (value shr 8).toByte()
        bytes[offset + 3] = value.toByte()
    }

    /** 标准 RFC 1071 反码和校验。 */
    fun checksum(data: ByteArray): Int {
        var sum = 0
        var i = 0
        while (i + 1 < data.size) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < data.size) sum += (data[i].toInt() and 0xFF) shl 8
        while (sum shr 16 != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv() and 0xFFFF
    }
}

/**
 * 隧道 SYN 探测：验证协议理解是否正确。
 *
 * 这是 3b 路线的**关键闸门**：
 * - 收到 SYN-ACK → 帧格式、虚拟 IP、源地址约定全部正确，可以放心写 TCP 栈；
 * - 收不到或收到 RST → 先修正协议理解，不要盲目实现 TCP。
 */
internal class TunnelSynProbe(private val connection: TunnelConnection) {

    /**
     * 向 [host]:[port] 发起一次 SYN，等待 SYN-ACK。
     *
     * @return 对端的 SYN-ACK 解析结果，`null` 表示超时未收到
     */
    fun probe(host: String, port: Int, timeoutMs: Long = 6_000): Ipv4Tcp.ParsedTcp? {
        val dstIp = resolve(host) ?: run {
            AppLog.w(TAG, "probe 无法解析目标：$host")
            return null
        }
        val localIp = connection.info.virtualIp
        val localPort = Random.nextInt(40000, 60000)
        val seq = SecureRandom().nextLong() and 0xFFFFFFFFL

        val syn = Ipv4Tcp.buildPacket(
            srcIp = localIp,
            dstIp = dstIp,
            srcPort = localPort,
            dstPort = port,
            seq = seq,
            ack = 0,
            flags = 0x02,
        )
        AppLog.i(TAG, "probe SYN $localIp:$localPort -> $dstIp:$port seq=$seq")
        connection.sendPacket(syn)

        val decoder = TunnelFrame.Decoder()
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val packets = connection.readPackets(decoder) ?: run {
                AppLog.w(TAG, "probe 隧道读取结束")
                return null
            }
            for (packet in packets) {
                val tcp = Ipv4Tcp.parse(packet) ?: continue
                if (tcp.dstPort != localPort) continue
                if (tcp.isRst) {
                    AppLog.w(TAG, "probe 收到 RST from ${tcp.srcIp}:${tcp.srcPort}")
                    return tcp
                }
                if (tcp.isSyn && tcp.isAck) {
                    AppLog.i(
                        TAG,
                        "probe ✅ SYN-ACK from ${tcp.srcIp}:${tcp.srcPort} " +
                            "seq=${tcp.seq} ack=${tcp.ack}",
                    )
                    return tcp
                }
            }
        }
        AppLog.w(TAG, "probe 超时未收到响应")
        return null
    }

    private fun resolve(host: String): String? = runCatching {
        InetAddress.getAllByName(host)
            .filterIsInstance<Inet4Address>()
            .firstOrNull()
            ?.hostAddress
    }.getOrNull()

    private companion object {
        const val TAG = "TunnelSynProbe"
    }
}
