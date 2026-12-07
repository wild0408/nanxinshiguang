package com.wild0408.nanxinshiguang.feature.sevenma.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * 纯 Kotlin 标准 MessagePack 编解码器（零第三方依赖），
 * 用于 7MA WebSocket `fzwss` 二进制协议的消息体序列化与反序列化。
 */
internal object SevenMaMsgPack {

    fun encode(value: Any?): ByteArray {
        val out = ByteArrayOutputStream(128)
        writeValue(out, value)
        return out.toByteArray()
    }

    fun decodeToJsonElement(bytes: ByteArray): JsonElement {
        if (bytes.isEmpty()) return JsonNull
        return Reader(bytes).readElement()
    }

    // ───────────────────────────── Encoder ─────────────────────────────

    private fun writeValue(out: ByteArrayOutputStream, value: Any?) {
        when (value) {
            null -> out.write(0xC0)
            is Boolean -> out.write(if (value) 0xC3 else 0xC2)
            is Byte -> writeLong(out, value.toLong())
            is Short -> writeLong(out, value.toLong())
            is Int -> writeLong(out, value.toLong())
            is Long -> writeLong(out, value)
            is Float -> writeDouble(out, value.toDouble())
            is Double -> writeDouble(out, value)
            is String -> writeString(out, value)
            is ByteArray -> writeBinary(out, value)
            is List<*> -> writeArray(out, value)
            is Array<*> -> writeArray(out, value.asList())
            is Map<*, *> -> writeMap(out, value)
            else -> writeString(out, value.toString())
        }
    }

    private fun writeLong(out: ByteArrayOutputStream, v: Long) {
        when {
            v in 0L..127L -> out.write(v.toInt())
            v in -32L..-1L -> out.write(v.toInt() and 0xFF)
            v in 128L..0xFFL -> {
                out.write(0xCC)
                out.write(v.toInt() and 0xFF)
            }
            v in 0x100L..0xFFFFL -> {
                out.write(0xCD)
                writeUInt16(out, v.toInt())
            }
            v in 0x10000L..0xFFFFFFFFL -> {
                out.write(0xCE)
                writeInt32(out, v.toInt())
            }
            v > 0xFFFFFFFFL -> {
                out.write(0xCF)
                writeInt64(out, v)
            }
            v in -128L..-33L -> {
                out.write(0xD0)
                out.write(v.toInt() and 0xFF)
            }
            v in -32768L..-129L -> {
                out.write(0xD1)
                writeUInt16(out, v.toInt())
            }
            v in Int.MIN_VALUE.toLong()..-32769L -> {
                out.write(0xD2)
                writeInt32(out, v.toInt())
            }
            else -> {
                out.write(0xD3)
                writeInt64(out, v)
            }
        }
    }

    private fun writeDouble(out: ByteArrayOutputStream, value: Double) {
        out.write(0xCB)
        writeInt64(out, java.lang.Double.doubleToRawLongBits(value))
    }

    private fun writeString(out: ByteArrayOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val len = bytes.size
        when {
            len <= 31 -> out.write(0xA0 or len)
            len <= 0xFF -> {
                out.write(0xD9)
                out.write(len)
            }
            len <= 0xFFFF -> {
                out.write(0xDA)
                writeUInt16(out, len)
            }
            else -> {
                out.write(0xDB)
                writeInt32(out, len)
            }
        }
        out.write(bytes)
    }

    private fun writeBinary(out: ByteArrayOutputStream, bytes: ByteArray) {
        val len = bytes.size
        when {
            len <= 0xFF -> {
                out.write(0xC4)
                out.write(len)
            }
            len <= 0xFFFF -> {
                out.write(0xC5)
                writeUInt16(out, len)
            }
            else -> {
                out.write(0xC6)
                writeInt32(out, len)
            }
        }
        out.write(bytes)
    }

    private fun writeArray(out: ByteArrayOutputStream, list: List<*>) {
        val len = list.size
        when {
            len <= 15 -> out.write(0x90 or len)
            len <= 0xFFFF -> {
                out.write(0xDC)
                writeUInt16(out, len)
            }
            else -> {
                out.write(0xDD)
                writeInt32(out, len)
            }
        }
        for (item in list) {
            writeValue(out, item)
        }
    }

    private fun writeMap(out: ByteArrayOutputStream, map: Map<*, *>) {
        val len = map.size
        when {
            len <= 15 -> out.write(0x80 or len)
            len <= 0xFFFF -> {
                out.write(0xDE)
                writeUInt16(out, len)
            }
            else -> {
                out.write(0xDF)
                writeInt32(out, len)
            }
        }
        for ((k, v) in map) {
            writeValue(out, k)
            writeValue(out, v)
        }
    }

    private fun writeUInt16(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeInt32(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeInt64(out: ByteArrayOutputStream, value: Long) {
        out.write(((value ushr 56) and 0xFFL).toInt())
        out.write(((value ushr 48) and 0xFFL).toInt())
        out.write(((value ushr 40) and 0xFFL).toInt())
        out.write(((value ushr 32) and 0xFFL).toInt())
        out.write(((value ushr 24) and 0xFFL).toInt())
        out.write(((value ushr 16) and 0xFFL).toInt())
        out.write(((value ushr 8) and 0xFFL).toInt())
        out.write((value and 0xFFL).toInt())
    }

    // ───────────────────────────── Decoder ─────────────────────────────

    private class Reader(private val data: ByteArray) {
        private var pos = 0

        fun readElement(): JsonElement {
            val tag = readUInt8()
            return when {
                tag <= 0x7F -> JsonPrimitive(tag)
                tag in 0x80..0x8F -> readMap(tag and 0x0F)
                tag in 0x90..0x9F -> readArray(tag and 0x0F)
                tag in 0xA0..0xBF -> readString(tag and 0x1F)
                tag >= 0xE0 -> JsonPrimitive(tag.toByte().toInt())
                else -> when (tag) {
                    0xC0 -> JsonNull
                    0xC2 -> JsonPrimitive(false)
                    0xC3 -> JsonPrimitive(true)
                    0xC4 -> readBin(readUInt8())
                    0xC5 -> readBin(readUInt16())
                    0xC6 -> readBin(readUInt32Checked())
                    0xC7 -> skipExt(readUInt8())
                    0xC8 -> skipExt(readUInt16())
                    0xC9 -> skipExt(readUInt32Checked())
                    0xCA -> JsonPrimitive(Float.fromBits(readInt32()))
                    0xCB -> JsonPrimitive(Double.fromBits(readInt64()))
                    0xCC -> JsonPrimitive(readUInt8())
                    0xCD -> JsonPrimitive(readUInt16())
                    0xCE -> JsonPrimitive(readInt32().toLong() and 0xFFFFFFFFL)
                    0xCF -> {
                        val raw = readInt64()
                        if (raw >= 0L) JsonPrimitive(raw) else JsonPrimitive(raw.toULong().toString())
                    }
                    0xD0 -> JsonPrimitive(readSignedByte().toInt())
                    0xD1 -> JsonPrimitive(readInt16())
                    0xD2 -> JsonPrimitive(readInt32())
                    0xD3 -> JsonPrimitive(readInt64())
                    0xD4 -> skipExt(1)
                    0xD5 -> skipExt(2)
                    0xD6 -> skipExt(4)
                    0xD7 -> skipExt(8)
                    0xD8 -> skipExt(16)
                    0xD9 -> readString(readUInt8())
                    0xDA -> readString(readUInt16())
                    0xDB -> readString(readUInt32Checked())
                    0xDC -> readArray(readUInt16())
                    0xDD -> readArray(readUInt32Checked())
                    0xDE -> readMap(readUInt16())
                    0xDF -> readMap(readUInt32Checked())
                    else -> throw IllegalArgumentException("Unsupported MessagePack tag: 0x${tag.toString(16)}")
                }
            }
        }

        private fun readMap(size: Int): JsonObject {
            val map = LinkedHashMap<String, JsonElement>(size)
            repeat(size) {
                val keyEl = readElement()
                val key = (keyEl as? JsonPrimitive)?.content ?: keyEl.toString()
                map[key] = readElement()
            }
            return JsonObject(map)
        }

        private fun readArray(size: Int): JsonArray {
            val list = ArrayList<JsonElement>(size)
            repeat(size) {
                list.add(readElement())
            }
            return JsonArray(list)
        }

        private fun readString(length: Int): JsonPrimitive {
            ensureAvailable(length)
            val str = String(data, pos, length, Charsets.UTF_8)
            pos += length
            return JsonPrimitive(str)
        }

        private fun readBin(length: Int): JsonPrimitive {
            ensureAvailable(length)
            val slice = data.copyOfRange(pos, pos + length)
            pos += length
            return JsonPrimitive(Base64.getEncoder().encodeToString(slice))
        }

        private fun skipExt(length: Int): JsonNull {
            // 1 byte ext type + length payload bytes
            ensureAvailable(1 + length)
            pos += 1 + length
            return JsonNull
        }

        private fun readSignedByte(): Byte {
            ensureAvailable(1)
            return data[pos++]
        }

        private fun readUInt8(): Int = readSignedByte().toInt() and 0xFF

        private fun readUInt16(): Int {
            ensureAvailable(2)
            val hi = data[pos++].toInt() and 0xFF
            val lo = data[pos++].toInt() and 0xFF
            return (hi shl 8) or lo
        }

        private fun readInt16(): Int = readUInt16().toShort().toInt()

        private fun readInt32(): Int {
            ensureAvailable(4)
            val b0 = data[pos++].toInt() and 0xFF
            val b1 = data[pos++].toInt() and 0xFF
            val b2 = data[pos++].toInt() and 0xFF
            val b3 = data[pos++].toInt() and 0xFF
            return (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }

        private fun readUInt32Checked(): Int {
            val v = readInt32()
            require(v >= 0) { "MessagePack length exceeds Int.MAX_VALUE" }
            return v
        }

        private fun readInt64(): Long {
            ensureAvailable(8)
            var result = 0L
            repeat(8) {
                result = (result shl 8) or (data[pos++].toLong() and 0xFFL)
            }
            return result
        }

        private fun ensureAvailable(count: Int) {
            if (count < 0 || pos + count > data.size) {
                throw IllegalArgumentException(
                    "Unexpected EOF in MessagePack payload: need $count bytes at $pos (total ${data.size})",
                )
            }
        }
    }
}
