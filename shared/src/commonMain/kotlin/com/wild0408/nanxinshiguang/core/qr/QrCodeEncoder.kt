package com.wild0408.nanxinshiguang.core.qr

import kotlin.math.abs
import kotlin.math.max

/**
 * 纯 Kotlin（零 Android / JVM 依赖）的 QR Code Model 2 编码器。
 *
 * 支持能力：
 * - 字节模式（Byte mode，0100），内容按 UTF-8 编码为字节序列；
 * - 自动选择版本 1–40；
 * - 纠错等级 L / M / Q / H（默认 M）；
 * - 自动在 0–7 号掩码中选择 penalty 最小者；
 * - 完整生成定位图案、分隔符、时序图案、对齐图案、格式信息、版本信息、暗模块、
 *   GF(256) Reed-Solomon 纠错码字与交织序列。
 *
 * 边界约定：
 * - [encode] 对空白内容（[String.isBlank]）、非法内容或超出最大容量（版本 40-L 字节模式 2953 字节）
 *   返回 `null`，不会抛出异常；
 * - 换行符等控制字符属于合法 UTF-8 字节，会按字节模式原样编码；
 * - 返回的 [QrCodeMatrix] 不包含 quiet zone（四周留白由渲染层负责）。
 */
object QrCodeEncoder {
    const val MIN_VERSION: Int = 1
    const val MAX_VERSION: Int = 40

    /** 版本 40、纠错等级 L、字节模式下可容纳的最大 UTF-8 字节数。 */
    const val MAX_PAYLOAD_BYTES: Int = 2953

    private const val MODE_BYTE: Int = 0b0100

    /**
     * 将 [content] 编码为 QR Code 模块矩阵。
     *
     * @param content 待编码文本；按 UTF-8 字节进入字节模式。空白/超长内容返回 null。
     * @param level 纠错等级，默认 [QrErrorCorrectionLevel.M]。
     * @return 编码结果（不含 quiet zone），内容不合法或超出容量时返回 null。
     */
    fun encode(
        content: String,
        level: QrErrorCorrectionLevel = QrErrorCorrectionLevel.M,
    ): QrCodeMatrix? {
        if (content.isBlank()) return null
        // UTF-8 编码后每个 UTF-16 code unit 至少产生 1 字节，提前拒绝明显超长的输入，避免无谓分配。
        if (content.length > MAX_PAYLOAD_BYTES) return null

        val payload = content.encodeToByteArray()
        if (payload.isEmpty() || payload.size > MAX_PAYLOAD_BYTES) return null

        val version = selectVersion(payload.size, level) ?: return null
        val ecBlocks = QrTables.ecBlocks(version, level)
        val dataCodewordCount = ecBlocks.totalDataCodewords
        val dataCapacityBits = dataCodewordCount * 8
        val countBits = byteCountIndicatorBits(version)

        val bits = QrBitBuffer(dataCapacityBits)
        bits.appendBits(MODE_BYTE, 4)
        bits.appendBits(payload.size, countBits)
        for (byte in payload) {
            bits.appendBits(byte.toInt() and 0xFF, 8)
        }

        // 终止符最多 4 个 0 bit，随后补 0 到字节边界，再用 0xEC/0x11 交替填充。
        val terminatorBits = minOf(4, dataCapacityBits - bits.length)
        bits.appendBits(0, terminatorBits)
        val padToByteBoundary = (8 - bits.length % 8) % 8
        bits.appendBits(0, padToByteBoundary)
        var padIndex = 0
        while (bits.length < dataCapacityBits) {
            bits.appendBits(if (padIndex % 2 == 0) 0xEC else 0x11, 8)
            padIndex++
        }

        val dataCodewords = ByteArray(dataCodewordCount)
        for (i in dataCodewords.indices) {
            var value = 0
            val base = i * 8
            for (j in 0 until 8) {
                value = (value shl 1) or (if (bits.get(base + j)) 1 else 0)
            }
            dataCodewords[i] = value.toByte()
        }

        val allCodewords = QrReedSolomon.addErrorCorrection(dataCodewords, ecBlocks)
        return QrMatrixBuilder(version, level).build(allCodewords)
    }

    /**
     * 返回指定版本与纠错等级下，字节模式可容纳的最大 UTF-8 字节数（不含模式与字符计数指示符）。
     */
    fun maxPayloadByteLength(version: Int, level: QrErrorCorrectionLevel): Int {
        require(version in MIN_VERSION..MAX_VERSION) { "QR version 必须在 1..40 之间：$version" }
        val dataCapacityBits = QrTables.ecBlocks(version, level).totalDataCodewords * 8
        val availableBits = dataCapacityBits - 4 - byteCountIndicatorBits(version)
        return if (availableBits <= 0) 0 else availableBits / 8
    }

    private fun selectVersion(payloadSize: Int, level: QrErrorCorrectionLevel): Int? {
        for (version in MIN_VERSION..MAX_VERSION) {
            val countBits = byteCountIndicatorBits(version)
            if (countBits == 8 && payloadSize > 0xFF) continue
            if (countBits == 16 && payloadSize > 0xFFFF) continue
            val dataCapacityBits = QrTables.ecBlocks(version, level).totalDataCodewords * 8
            val neededBits = 4 + countBits + payloadSize * 8
            if (neededBits <= dataCapacityBits) return version
        }
        return null
    }

    private fun byteCountIndicatorBits(version: Int): Int = if (version <= 9) 8 else 16
}

/** 简易可增长位缓冲区，高位在前（MSB first）。 */
internal class QrBitBuffer(initialCapacityBits: Int) {
    private var data = BooleanArray(max(16, initialCapacityBits))

    var length: Int = 0
        private set

    fun appendBits(value: Int, bitCount: Int) {
        require(bitCount in 0..31) { "bitCount 必须在 0..31 之间：$bitCount" }
        ensureCapacity(length + bitCount)
        for (i in bitCount - 1 downTo 0) {
            data[length++] = ((value ushr i) and 1) != 0
        }
    }

    fun get(index: Int): Boolean {
        require(index in 0 until length) { "bit index 越界：$index (length=$length)" }
        return data[index]
    }

    private fun ensureCapacity(required: Int) {
        if (required <= data.size) return
        var newSize = data.size
        while (newSize < required) {
            newSize = if (newSize > Int.MAX_VALUE / 2) required else newSize * 2
        }
        data = data.copyOf(newSize)
    }
}

/**
 * QR 矩阵构建器：绘制功能图案、摆放码字、枚举 0–7 号掩码并按 ISO 18004 罚分规则选择最优掩码。
 */
internal class QrMatrixBuilder(
    private val version: Int,
    private val level: QrErrorCorrectionLevel,
) {
    private val size: Int = version * 4 + 17
    private val modules = BooleanArray(size * size)
    private val isFunction = BooleanArray(size * size)

    fun build(codewords: ByteArray): QrCodeMatrix {
        drawFunctionPatterns()
        drawCodewords(codewords)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules: BooleanArray? = null
        for (mask in 0 until 8) {
            val candidate = modules.copyOf()
            applyMask(candidate, mask)
            drawFormatBits(candidate, mask, markFunction = false)
            val penalty = penaltyScore(candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }
        return QrCodeMatrix(
            version = version,
            errorCorrectionLevel = level,
            maskPattern = bestMask,
            modules = bestModules ?: modules,
        )
    }

    private fun drawFunctionPatterns() {
        // 时序图案（row 6 / col 6），之后会被定位图案、对齐图案覆盖为正确值。
        for (i in 0 until size) {
            setFunctionModule(6, i, i % 2 == 0)
            setFunctionModule(i, 6, i % 2 == 0)
        }

        // 三个定位图案（含 1 模块宽分隔符）。
        drawFinderPattern(3, 3)
        drawFinderPattern(size - 4, 3)
        drawFinderPattern(3, size - 4)

        // 对齐图案（版本 1 无对齐图案；跳过与三个定位图案重叠的三个角）。
        val alignmentCenters = QrTables.alignmentPatternCenters(version)
        for (i in alignmentCenters.indices) {
            for (j in alignmentCenters.indices) {
                val isFinderCorner = (i == 0 && j == 0) ||
                    (i == 0 && j == alignmentCenters.size - 1) ||
                    (i == alignmentCenters.size - 1 && j == 0)
                if (!isFinderCorner) {
                    drawAlignmentPattern(alignmentCenters[i], alignmentCenters[j])
                }
            }
        }

        // 预留格式信息区域与固定暗模块（先以 mask=0 占位，最终选定掩码后会重绘）。
        drawFormatBits(modules, mask = 0, markFunction = true)
        drawVersionBits()
    }

    private fun setFunctionModule(x: Int, y: Int, dark: Boolean) {
        val index = y * size + x
        modules[index] = dark
        isFunction[index] = true
    }

    private fun drawFinderPattern(centerX: Int, centerY: Int) {
        for (dy in -4..4) {
            for (dx in -4..4) {
                val x = centerX + dx
                val y = centerY + dy
                if (x !in 0 until size || y !in 0 until size) continue
                val distance = max(abs(dx), abs(dy))
                // 距离 0/1/3 为黑，2 为内圈白，4 为分隔符白。
                setFunctionModule(x, y, distance != 2 && distance != 4)
            }
        }
    }

    private fun drawAlignmentPattern(centerX: Int, centerY: Int) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val distance = max(abs(dx), abs(dy))
                // 距离 0/2 为黑，1 为白。
                setFunctionModule(centerX + dx, centerY + dy, distance != 1)
            }
        }
    }

    private fun drawFormatBits(target: BooleanArray, mask: Int, markFunction: Boolean) {
        val data = (level.formatBits shl 3) or mask
        var rem = data
        for (i in 0 until 10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        fun place(x: Int, y: Int, bitIndex: Int) {
            val index = y * size + x
            target[index] = ((bits ushr bitIndex) and 1) != 0
            if (markFunction) isFunction[index] = true
        }

        // 第一份：左上角附近。
        for (i in 0..5) place(8, i, i)
        place(8, 7, 6)
        place(8, 8, 7)
        place(7, 8, 8)
        for (i in 9 until 15) place(14 - i, 8, i)

        // 第二份：右上角与左下角。
        for (i in 0 until 8) place(size - 1 - i, 8, i)
        for (i in 8 until 15) place(8, size - 15 + i, i)
        // 固定暗模块。
        val darkModuleIndex = (size - 8) * size + 8
        target[darkModuleIndex] = true
        if (markFunction) isFunction[darkModuleIndex] = true
    }

    private fun drawVersionBits() {
        if (version < 7) return
        var rem = version
        for (i in 0 until 12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + i % 3
            val b = i / 3
            setFunctionModule(a, b, dark)
            setFunctionModule(b, a, dark)
        }
    }

    private fun drawCodewords(codewords: ByteArray) {
        val totalBits = codewords.size * 8
        var bitIndex = 0
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5 // 跳过纵向时序图案所在列
            for (vertical in 0 until size) {
                for (j in 0 until 2) {
                    val x = right - j
                    val upward = ((right + 1) and 2) == 0
                    val y = if (upward) size - 1 - vertical else vertical
                    val index = y * size + x
                    if (!isFunction[index]) {
                        val dark = if (bitIndex < totalBits) {
                            val byte = codewords[bitIndex ushr 3].toInt() and 0xFF
                            ((byte ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            // 剩余位（remainder bits）在掩码前填 0。
                            false
                        }
                        modules[index] = dark
                        bitIndex++
                    }
                }
            }
            right -= 2
        }
    }

    private fun applyMask(target: BooleanArray, mask: Int) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val index = y * size + x
                if (isFunction[index]) continue
                if (maskCondition(mask, x, y)) target[index] = !target[index]
            }
        }
    }

    private fun maskCondition(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (x / 3 + y / 2) % 2 == 0
        5 -> (x * y) % 2 + (x * y) % 3 == 0
        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
        7 -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
        else -> false
    }

    private fun penaltyScore(target: BooleanArray): Int {
        var penalty = 0

        // 规则 1：行/列中连续同色模块长度 >= 5 的罚分。
        for (y in 0 until size) {
            val rowOffset = y * size
            var runColor = target[rowOffset]
            var runLength = 1
            for (x in 1 until size) {
                val color = target[rowOffset + x]
                if (color == runColor) {
                    runLength++
                    if (runLength == 5) penalty += 3 else if (runLength > 5) penalty += 1
                } else {
                    runColor = color
                    runLength = 1
                }
            }
        }
        for (x in 0 until size) {
            var runColor = target[x]
            var runLength = 1
            for (y in 1 until size) {
                val color = target[y * size + x]
                if (color == runColor) {
                    runLength++
                    if (runLength == 5) penalty += 3 else if (runLength > 5) penalty += 1
                } else {
                    runColor = color
                    runLength = 1
                }
            }
        }

        // 规则 2：2x2 同色块。
        for (y in 0 until size - 1) {
            val rowOffset = y * size
            val nextRowOffset = rowOffset + size
            for (x in 0 until size - 1) {
                val color = target[rowOffset + x]
                if (color == target[rowOffset + x + 1] &&
                    color == target[nextRowOffset + x] &&
                    color == target[nextRowOffset + x + 1]
                ) {
                    penalty += 3
                }
            }
        }

        // 规则 3：形似定位图案的 1:1:3:1:1 序列（1011101）且一侧有 4 个浅色模块。
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (isFinderLikeHorizontal(target, x, y)) penalty += 40
                if (isFinderLikeVertical(target, x, y)) penalty += 40
            }
        }

        // 规则 4：深色模块占比偏离 50% 的罚分（每偏离 5% 计 10 分）。
        var darkCount = 0
        for (module in target) if (module) darkCount++
        val total = size * size
        val fivePercentVariances = abs(darkCount * 2 - total) * 10 / total
        penalty += fivePercentVariances * 10

        return penalty
    }

    private fun isFinderLikeHorizontal(target: BooleanArray, x: Int, y: Int): Boolean {
        if (x + 6 >= size) return false
        val rowOffset = y * size
        if (!isFinderCore({ target[rowOffset + it] }, x)) return false
        val beforeWhite = (max(0, x - 4) until x).all { !target[rowOffset + it] }
        val afterWhite = (x + 7 until minOf(size, x + 11)).all { !target[rowOffset + it] }
        return beforeWhite || afterWhite
    }

    private fun isFinderLikeVertical(target: BooleanArray, x: Int, y: Int): Boolean {
        if (y + 6 >= size) return false
        if (!isFinderCore({ target[it * size + x] }, y)) return false
        val beforeWhite = (max(0, y - 4) until y).all { !target[it * size + x] }
        val afterWhite = (y + 7 until minOf(size, y + 11)).all { !target[it * size + x] }
        return beforeWhite || afterWhite
    }

    private inline fun isFinderCore(get: (Int) -> Boolean, start: Int): Boolean =
        get(start) &&
            !get(start + 1) &&
            get(start + 2) &&
            get(start + 3) &&
            get(start + 4) &&
            !get(start + 5) &&
            get(start + 6)
}
