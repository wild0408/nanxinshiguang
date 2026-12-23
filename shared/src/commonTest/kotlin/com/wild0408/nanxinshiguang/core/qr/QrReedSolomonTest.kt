package com.wild0408.nanxinshiguang.core.qr

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QrReedSolomonTest {

    @Test
    fun generatorPolynomialMatchesKnownSmallDegrees() {
        // degree 1: (x - alpha^0) = x + 1 -> [1, 1]
        assertEquals(listOf(1, 1), QrReedSolomon.generatorPolynomial(1).toList())
        // degree 2: (x + 1)(x + 2) = x^2 + 3x + 2 -> [1, 3, 2]
        assertEquals(listOf(1, 3, 2), QrReedSolomon.generatorPolynomial(2).toList())
        // degree 10 (version 1-L/M 使用) 首项恒为 1 且长度为 11。
        val gen10 = QrReedSolomon.generatorPolynomial(10)
        assertEquals(11, gen10.size)
        assertEquals(1, gen10[0])
    }

    @Test
    fun remainderProducesCodewordDivisibleByGeneratorRoots() {
        val data = ByteArray(40) { (it * 37 + 11).toByte() }
        val degree = 10
        val remainder = QrReedSolomon.remainder(data, degree)
        assertEquals(degree, remainder.size)
        val codeword = data + remainder

        // 校验码字在生成多项式的全部根 alpha^0 .. alpha^(degree-1) 处求值均为 0。
        var root = 1
        repeat(degree) {
            var value = 0
            for (byte in codeword) {
                value = QrReedSolomon.multiply(value, root) xor (byte.toInt() and 0xFF)
            }
            assertEquals(0, value, "codeword must evaluate to zero at alpha^$it")
            root = QrReedSolomon.multiply(root, 2)
        }
    }

    @Test
    fun blockInterleavingProducesExpectedLengthForSingleAndMultiBlockConfigs() {
        val singleBlock = QrTables.ecBlocks(1, QrErrorCorrectionLevel.M)
        assertEquals(26, singleBlock.totalCodewords)
        val singleData = ByteArray(singleBlock.totalDataCodewords) { it.toByte() }
        val single = QrReedSolomon.addErrorCorrection(singleData, singleBlock)
        assertEquals(26, single.size)
        assertEquals(singleData.toList(), single.copyOfRange(0, 16).toList())

        for (version in listOf(5, 10, 20, 40)) {
            for (level in QrErrorCorrectionLevel.entries) {
                val info = QrTables.ecBlocks(version, level)
                val data = ByteArray(info.totalDataCodewords) { (it * 13 + version).toByte() }
                val out = QrReedSolomon.addErrorCorrection(data, info)
                assertEquals(info.totalCodewords, out.size, "v$version $level")
                assertTrue(info.totalBlocks >= 1)
            }
        }
    }
}
