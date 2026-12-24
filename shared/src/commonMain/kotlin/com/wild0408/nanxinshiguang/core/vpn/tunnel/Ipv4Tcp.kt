package com.wild0408.nanxinshiguang.core.vpn.tunnel

/**
 * 最小 IPv4/TCP 报文构造器（协议基础构件，跨平台纯 Kotlin 实现）。
 */
internal object Ipv4Tcp {
    const val PROTO_TCP = 6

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
        tcpHeader[12] = ((5 shl 4) and 0xF0).toByte()
        tcpHeader[13] = flags.toByte()
        tcpHeader[14] = (window shr 8).toByte()
        tcpHeader[15] = window.toByte()

        val srcBytes = parseIpv4Bytes(srcIp)
        val dstBytes = parseIpv4Bytes(dstIp)
        val tcpLen = tcpHeader.size + payload.size
        val pseudo = ByteArray(12 + tcpLen)
        srcBytes.copyInto(pseudo, 0)
        dstBytes.copyInto(pseudo, 4)
        pseudo[8] = 0
        pseudo[9] = PROTO_TCP.toByte()
        pseudo[10] = ((tcpLen shr 8) and 0xFF).toByte()
        pseudo[11] = (tcpLen and 0xFF).toByte()
        tcpHeader.copyInto(pseudo, 12)
        payload.copyInto(pseudo, 32)
        val csum = checksum(pseudo)
        tcpHeader[16] = (csum shr 8).toByte()
        tcpHeader[17] = csum.toByte()

        val totalLen = 20 + tcpLen
        val header = ByteArray(20)
        header[0] = 0x45
        header[2] = (totalLen shr 8).toByte()
        header[3] = totalLen.toByte()
        header[8] = 64
        header[9] = PROTO_TCP.toByte()
        srcBytes.copyInto(header, 12)
        dstBytes.copyInto(header, 16)
        val ipCsum = checksum(header)
        header[10] = (ipCsum shr 8).toByte()
        header[11] = ipCsum.toByte()

        val packet = ByteArray(20 + tcpLen)
        header.copyInto(packet, 0)
        tcpHeader.copyInto(packet, 20)
        payload.copyInto(packet, 40)
        return packet
    }

    data class ParsedTcp(
        val srcIp: String,
        val dstIp: String,
        val srcPort: Int,
        val dstPort: Int,
        val seq: Long,
        val ack: Long,
        val flags: Int,
        val payload: ByteArray,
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

    private fun parseIpv4Bytes(ip: String): ByteArray {
        val parts = ip.split('.')
        require(parts.size == 4) { "IPv4 地址非法：$ip" }
        return ByteArray(4) { index ->
            val value = parts[index].toIntOrNull()
            require(value != null && value in 0..255) { "IPv4 地址非法：$ip" }
            value.toByte()
        }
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
}
