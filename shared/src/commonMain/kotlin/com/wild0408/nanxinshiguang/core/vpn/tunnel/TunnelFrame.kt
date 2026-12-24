package com.wild0408.nanxinshiguang.core.vpn.tunnel

/**
 * Enlink 隧道帧编解码（跨平台共享实现）。
 */
internal object TunnelFrame {
    const val MAX_FRAME = 65535
    const val MTU = 1500

    private const val TYPE_HANDSHAKE = 1
    private const val TYPE_DATA = 4
    private val RECEIVABLE_TYPES = setOf(2, 4, 8)
    private const val DATA_MARKER = 0x29
    private const val TLV_END = 0xFF
    private const val TLV_VIRTUAL_IP = 0x0B
    private const val TLV_DNS = 0x24

    data class HandshakeInfo(
        val virtualIp: String,
        val dns: String,
    )

    class FrameException(message: String) : Exception(message)

    fun encodeHandshake(user: String, token: String): ByteArray {
        require(user.isNotEmpty() && token.isNotEmpty()) { "握手字段不能为空" }
        val userBytes = user.toByteArray(Charsets.UTF_8)
        val tokenBytes = token.toByteArray(Charsets.UTF_8)
        require(userBytes.size <= 255) { "user 过长" }
        require(tokenBytes.size <= 255) { "token 过长" }

        val body = ByteArray(3 + userBytes.size + 3 + tokenBytes.size + 1)
        var index = 0
        body[index++] = 1
        body[index++] = 0
        body[index++] = userBytes.size.toByte()
        userBytes.copyInto(body, index)
        index += userBytes.size
        body[index++] = 2
        body[index++] = 0
        body[index++] = tokenBytes.size.toByte()
        tokenBytes.copyInto(body, index)
        index += tokenBytes.size
        body[index] = TLV_END.toByte()

        val total = 12 + body.size
        val frame = ByteArray(total)
        frame[0] = 1
        frame[1] = TYPE_HANDSHAKE.toByte()
        frame[2] = (total shr 8).toByte()
        frame[3] = total.toByte()
        frame[8] = 1
        body.copyInto(frame, 12)
        return frame
    }

    fun decodeHandshake(header: ByteArray, body: ByteArray): HandshakeInfo {
        if (header.size < 12) throw FrameException("握手响应头不足 12 字节")
        if (header[0].toInt() != 1 || header[1].toInt() != 2) {
            throw FrameException("握手响应头魔术位不合法")
        }
        val total = readU16(header, 2)
        if (total !in 12..MAX_FRAME) throw FrameException("握手响应长度不合法")
        val code = readU16(header, 10)
        if (header[8].toInt() != 1 || code != 0) {
            throw FrameException("VPN 握手被拒绝（${code.toString(16).uppercase().padStart(4, '0')}）")
        }
        return parseHandshakeTlv(body)
    }

    fun parseHandshakeTlv(body: ByteArray): HandshakeInfo {
        var virtualIp: String? = null
        var dns: String? = null
        var offset = 0
        while (offset < body.size) {
            val kind = body[offset].toInt() and 0xFF
            if (kind == TLV_END) break
            if (offset + 3 > body.size) throw FrameException("TLV 头被截断")
            val size = readU16(body, offset + 1)
            offset += 3
            if (offset + size > body.size) throw FrameException("TLV 值被截断")
            when (kind) {
                TLV_VIRTUAL_IP -> {
                    if (size != 4) throw FrameException("虚拟地址长度不合法")
                    val ip = "${body[offset].toInt() and 0xFF}." +
                        "${body[offset + 1].toInt() and 0xFF}." +
                        "${body[offset + 2].toInt() and 0xFF}." +
                        "${body[offset + 3].toInt() and 0xFF}"
                    if (ip == "0.0.0.0" || ip.startsWith("127.")) {
                        throw FrameException("虚拟地址不可用：$ip")
                    }
                    virtualIp = ip
                }
                TLV_DNS -> {
                    dns = body.copyOfRange(offset, offset + size)
                        .decodeToString()
                        .trimEnd('\u0000')
                        .trim()
                }
            }
            offset += size
        }
        return HandshakeInfo(
            virtualIp = virtualIp ?: throw FrameException("网关未下发虚拟 IPv4"),
            dns = dns ?: throw FrameException("网关未下发 DNS"),
        )
    }

    fun encodeData(packet: ByteArray): ByteArray {
        require(packet.size >= 20) { "IPv4 包过短" }
        require((packet[0].toInt() and 0xF0) shr 4 == 4) { "仅支持 IPv4" }
        val total = packet.size + 12
        require(total <= MAX_FRAME) { "数据帧超长" }
        val frame = ByteArray(total)
        frame[0] = 1
        frame[1] = TYPE_DATA.toByte()
        frame[2] = (total shr 8).toByte()
        frame[3] = total.toByte()
        frame[11] = DATA_MARKER.toByte()
        packet.copyInto(frame, 12)
        return frame
    }

    fun encodeHeartbeat(counter: Int): ByteArray {
        val frame = ByteArray(16)
        frame[0] = 1
        frame[1] = 1
        frame[3] = 16
        frame[8] = 3
        frame[12] = counter.toByte()
        frame[13] = (counter shr 8).toByte()
        frame[14] = (counter shr 16).toByte()
        frame[15] = (counter shr 24).toByte()
        return frame
    }

    class Decoder {
        private var buffer = ByteArray(0)

        var completedFrames: Long = 0
            private set

        fun push(bytes: ByteArray): List<ByteArray> {
            if (buffer.size + bytes.size > MAX_FRAME * 2) {
                throw FrameException("接收缓冲超限")
            }
            val combined = ByteArray(buffer.size + bytes.size)
            buffer.copyInto(combined, 0)
            bytes.copyInto(combined, buffer.size)
            buffer = combined
            val packets = mutableListOf<ByteArray>()
            var offset = 0
            while (buffer.size - offset >= 8) {
                val type = buffer[offset + 1].toInt() and 0xFF
                val length = readU16(buffer, offset + 2)
                if (buffer[offset].toInt() != 1 || length < 8 || type !in RECEIVABLE_TYPES) {
                    throw FrameException("数据帧头不合法")
                }
                if (buffer.size - offset < length) break
                if (type == TYPE_DATA) {
                    val start = offset + 8
                    val packet = buffer.copyOfRange(start, offset + length)
                    if (packet.size < 20 || ((packet[0].toInt() and 0xF0) shr 4) != 4) {
                        throw FrameException("收到损坏的 IPv4 包")
                    }
                    packets += packet
                }
                completedFrames++
                offset += length
            }
            if (offset > 0) buffer = buffer.copyOfRange(offset, buffer.size)
            return packets
        }
    }

    private fun readU16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)
}
