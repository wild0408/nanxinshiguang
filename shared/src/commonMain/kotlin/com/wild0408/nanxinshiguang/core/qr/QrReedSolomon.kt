package com.wild0408.nanxinshiguang.core.qr

/**
 * QR Code 专用的 GF(256) Reed-Solomon 纠错编码（本原多项式 0x11D，生成多项式根从 alpha^0 开始）。
 */
internal object QrReedSolomon {
    private const val PRIMITIVE_POLYNOMIAL = 0x11D
    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor PRIMITIVE_POLYNOMIAL
        }
        for (i in 255 until 512) EXP[i] = EXP[i - 255]
    }

    fun multiply(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

    /**
     * 生成次数为 [degree] 的生成多项式，系数按从高次到低次排列，长度为 degree + 1 且首项为 1。
     */
    fun generatorPolynomial(degree: Int): IntArray {
        require(degree >= 0) { "degree 不能为负数：$degree" }
        var result = intArrayOf(1)
        var root = 1
        repeat(degree) {
            val next = IntArray(result.size + 1)
            for (i in result.indices) {
                next[i] = next[i] xor result[i]
                next[i + 1] = next[i + 1] xor multiply(result[i], root)
            }
            result = next
            root = multiply(root, 2) // alpha = 2
        }
        return result
    }

    /** 计算数据码字多项式乘以 x^degree 后对生成多项式的余数（即 EC 码字）。 */
    fun remainder(data: ByteArray, degree: Int): ByteArray {
        if (degree == 0) return ByteArray(0)
        val generator = generatorPolynomial(degree)
        val rem = IntArray(degree)

        fun processByte(value: Int) {
            val factor = rem[0]
            for (i in 0 until degree - 1) {
                rem[i] = rem[i + 1] xor multiply(factor, generator[i + 1])
            }
            rem[degree - 1] = value xor multiply(factor, generator[degree])
        }

        // 先处理信息多项式 M(x)，再补 degree 个 0 字节，得到 M(x) * x^degree mod G(x)。
        for (byte in data) processByte(byte.toInt() and 0xFF)
        repeat(degree) { processByte(0) }
        return ByteArray(degree) { rem[it].toByte() }
    }

    /**
     * 将数据码字按 [blocks] 描述拆分为多个 RS 块、逐块计算 EC 码字并交织为最终码字序列。
     */
    fun addErrorCorrection(
        dataCodewords: ByteArray,
        blocks: QrEcBlockInfo,
    ): ByteArray {
        val totalBlocks = blocks.totalBlocks
        require(dataCodewords.size == blocks.totalDataCodewords) {
            "数据码字数量不匹配：expected=${blocks.totalDataCodewords}, actual=${dataCodewords.size}"
        }
        val dataBlocks = Array(totalBlocks) { index ->
            val count = if (index < blocks.group1BlockCount) {
                blocks.group1DataCodewords
            } else {
                blocks.group2DataCodewords
            }
            ByteArray(count)
        }
        var offset = 0
        for (block in dataBlocks) {
            dataCodewords.copyInto(block, destinationOffset = 0, startIndex = offset, endIndex = offset + block.size)
            offset += block.size
        }

        val ecPerBlock = blocks.ecCodewordsPerBlock
        val ecBlocks = Array(totalBlocks) { index -> remainder(dataBlocks[index], ecPerBlock) }

        val output = ByteArray(blocks.totalCodewords)
        var outIndex = 0
        val maxDataLength = maxOf(blocks.group1DataCodewords, blocks.group2DataCodewords)
        for (i in 0 until maxDataLength) {
            for (block in dataBlocks) {
                if (i < block.size) output[outIndex++] = block[i]
            }
        }
        for (i in 0 until ecPerBlock) {
            for (ecBlock in ecBlocks) {
                output[outIndex++] = ecBlock[i]
            }
        }
        check(outIndex == blocks.totalCodewords) {
            "码字交织长度异常：expected=${blocks.totalCodewords}, actual=$outIndex"
        }
        return output
    }
}
