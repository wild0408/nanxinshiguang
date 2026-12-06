package com.wild0408.nanxinshiguang.core.network.tunnel

/**
 * Enlink 隧道帧编解码。
 *
 * 本文件**只依据协议事实**独立编写：字段偏移、字节序、TLV 布局均来自对
 * 网关实际流量的观察与协议文档，不包含任何第三方源码。
 *
 * 帧结构总览：
 * - 发送方向头：12 字节，`[0]=1`、`[1]=类型`、`[2..4]=总长(大端)`
 * - 接收方向头： 8 字节，`[0]=1`、`[1]=类型`、`[2..4]=总长(大端)`
 * - 握手：12 字节请求头 + TLV 序列 + `0xFF` 终止符
 * - 数据：12 字节头 + 原始 IPv4 包
 * - 心跳：16 字节，尾部为计数器（小端 u32）
 */
internal object TunnelFrame {

    /** 单帧最大长度。 */
    const val MAX_FRAME = 65535

    /** 隧道 MTU。 */
    const val MTU = 1500

    // ---- 帧类型（发送头第 2 字节） ----
    private const val TYPE_HANDSHAKE = 1
    private const val TYPE_DATA = 4

    // ---- 接收头第 2 字节的合法取值 ----
    private val RECEIVABLE_TYPES = setOf(2, 4, 8)

    /** 数据帧发送头尾部固定标记。 */
    private const val DATA_MARKER = 0x29

    /** TLV 终止符。 */
    private const val TLV_END = 0xFF

    /** TLV：隧道内虚拟 IPv4。 */
    private const val TLV_VIRTUAL_IP = 0x0B

    /** TLV：隧道 DNS IPv4（文本形式）。 */
    private const val TLV_DNS = 0x24

    /** 握手成功后网关下发的信息。 */
    data class HandshakeInfo(
        val virtualIp: String,
        val dns: String,
    )

    class FrameException(message: String) : Exception(message)

    /**
     * 构造握手帧。
     *
     * 布局：`[1,1,len_h,len_l,0,0,0,0,1,0,0,0]` + `TLV(1,user)` + `TLV(2,token)` + `0xFF`
     */
    fun encodeHandshake(user: String, token: String): ByteArray {
        require(user.isNotEmpty() && token.isNotEmpty()) { "握手字段不能为空" }
        require(user.toByteArray().size <= 255) { "user 过长" }
        require(token.toByteArray().size <= 255) { "token 过长" }

        val userBytes = user.toByteArray(Charsets.UTF_8)
        val tokenBytes = token.toByteArray(Charsets.UTF_8)

        val body = ByteArray(3 + userBytes.size + 3 + tokenBytes.size + 1)
        var index = 0
        // TLV(user)
        body[index++] = 1
        body[index++] = 0
        body[index++] = userBytes.size.toByte()
        userBytes.copyInto(body, index)
        index += userBytes.size
        // TLV(token)
        body[index++] = 2
        body[index++] = 0
        body[index++] = tokenBytes.size.toByte()
        tokenBytes.copyInto(body, index)
        index += tokenBytes.size
        // 终止符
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

    /**
     * 解析握手响应。
     *
     * @param header 已读到的 12 字节头
     * @param body 已读到的正文（长度 = 总长 - 12）
     */
    fun decodeHandshake(header: ByteArray, body: ByteArray): HandshakeInfo {
        if (header.size < 12) throw FrameException("握手响应头不足 12 字节")
        if (header[0].toInt() != 1 || header[1].toInt() != 2) {
            throw FrameException("握手响应头魔术位不合法")
        }
        val total = readU16(header, 2)
        if (total !in 12..MAX_FRAME) throw FrameException("握手响应长度不合法")
        val code = readU16(header, 10)
        if (header[8].toInt() != 1 || code != 0) {
            throw FrameException("VPN 握手被拒绝（%04X）".format(code))
        }
        return parseHandshakeTlv(body)
    }

    /** 解析握手响应 TLV，取出虚拟 IP 与 DNS。 */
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
                    dns = String(body, offset, size, Charsets.UTF_8).trimEnd('\u0000').trim()
                }
            }
            offset += size
        }
        return HandshakeInfo(
            virtualIp = virtualIp ?: throw FrameException("网关未下发虚拟 IPv4"),
            dns = dns ?: throw FrameException("网关未下发 DNS"),
        )
    }

    /**
     * 构造数据帧：12 字节头 + IPv4 包。
     *
     * 调用方必须保证 [packet] 是合法 IPv4（首字节高 4 位为 4）。
     */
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

    /** 构造心跳帧（16 字节，计数器小端）。 */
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

    /**
     * 流式解码器：处理 TLS 分片与多帧粘包。
     *
     * 只返回 IPv4 数据包（接收头 `type=4`）；控制帧与 IPv6 帧计入完成数但不注入。
     */
    class Decoder {
        private var buffer = ByteArray(0)

        /** 已完整解析的帧数，可用于活性判断。 */
        var completedFrames: Long = 0
            private set

        /** 喂入字节，返回本次可交付的 IPv4 包。 */
        fun push(bytes: ByteArray): List<ByteArray> {
            if (buffer.size + bytes.size > MAX_FRAME * 2) {
                throw FrameException("接收缓冲超限")
            }
            buffer += bytes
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
        (((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF))
}
