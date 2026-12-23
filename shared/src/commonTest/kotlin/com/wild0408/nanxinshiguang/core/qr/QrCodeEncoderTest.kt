package com.wild0408.nanxinshiguang.core.qr

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrCodeEncoderTest {

    @Test
    fun encodesShortAsciiAsVersion1WithoutQuietZone() {
        val matrix = assertNotNull(QrCodeEncoder.encode("HELLO", QrErrorCorrectionLevel.M))
        assertEquals(1, matrix.version)
        assertEquals(21, matrix.size)
        assertTrue(matrix.maskPattern in 0..7)
        assertEquals(21 * 21, matrix.copyModules().size)
        assertEquals(21, matrix.toAsciiRows().size)
        assertTrue(matrix.toAsciiRows().all { it.length == 21 })
    }

    @Test
    fun drawsFinderPatternsSeparatorsAndTimingPatterns() {
        val matrix = assertNotNull(QrCodeEncoder.encode("structure-check", QrErrorCorrectionLevel.M))
        val size = matrix.size

        // 三个 7x7 定位图案 + 分隔符检查。
        fun assertFinder(originX: Int, originY: Int) {
            for (dy in 0 until 7) {
                for (dx in 0 until 7) {
                    val expectedDark = maxOf(kotlin.math.abs(dx - 3), kotlin.math.abs(dy - 3)) != 2
                    assertEquals(
                        expectedDark,
                        matrix.isDark(originX + dx, originY + dy),
                        "finder ($originX,$originY) offset ($dx,$dy)",
                    )
                }
            }
        }
        assertFinder(0, 0)
        assertFinder(size - 7, 0)
        assertFinder(0, size - 7)

        // 分隔符（白色）位于定位图案外圈与数据区之间。
        for (i in 0 until 8) {
            assertEquals(false, matrix.isDark(7, i), "top-left separator vertical ($i)")
            assertEquals(false, matrix.isDark(i, 7), "top-left separator horizontal ($i)")
            assertEquals(false, matrix.isDark(size - 8, i), "top-right separator ($i)")
            assertEquals(false, matrix.isDark(i, size - 8), "bottom-left separator ($i)")
        }

        // 时序图案：row 6 / col 6 在 x/y 为偶数处为黑。
        for (i in 8 until size - 8) {
            val expectedDark = i % 2 == 0
            assertEquals(expectedDark, matrix.isDark(i, 6), "horizontal timing ($i,6)")
            assertEquals(expectedDark, matrix.isDark(6, i), "vertical timing (6,$i)")
        }

        // 固定暗模块位于 (8, size - 8)。
        assertEquals(true, matrix.isDark(8, size - 8))
    }

    @Test
    fun drawsAlignmentPatternsFromVersion2Onwards() {
        // 20 字节 ASCII 在等级 M 下需要版本 2（版本 1 最多 14 字节）。
        val v2 = assertNotNull(QrCodeEncoder.encode("A".repeat(20), QrErrorCorrectionLevel.M))
        assertEquals(2, v2.version)
        assertEquals(25, v2.size)
        // 版本 2 对齐图案中心为 (18, 18)：中心黑、环白、外圈黑。
        for (dy in -2..2) {
            for (dx in -2..2) {
                val distance = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                assertEquals(
                    distance != 1,
                    v2.isDark(18 + dx, 18 + dy),
                    "v2 alignment at (${18 + dx},${18 + dy})",
                )
            }
        }

        // 版本 7 含多个对齐图案，且需要写入版本信息。
        val v7 = assertNotNull(
            QrCodeEncoder.encode(
                "B".repeat(QrCodeEncoder.maxPayloadByteLength(7, QrErrorCorrectionLevel.M)),
                QrErrorCorrectionLevel.M,
            ),
        )
        assertEquals(7, v7.version)
        assertEquals(45, v7.size)
        // 版本 7 对齐中心 [6, 22, 38]，其中 (22, 22) 一定被绘制。
        for (dy in -2..2) {
            for (dx in -2..2) {
                val distance = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                assertEquals(distance != 1, v7.isDark(22 + dx, 22 + dy))
            }
        }
        // 版本信息（18 位 BCH(18,6)）位于右上角 3x6 与左下角 6x3 区域，两处镜像一致。
        var rem = 7
        for (i in 0 until 12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        val versionBits = (7 shl 12) or rem
        for (i in 0 until 18) {
            val expected = ((versionBits ushr i) and 1) != 0
            val a = v7.size - 11 + i % 3
            val b = i / 3
            assertEquals(expected, v7.isDark(a, b), "version info top-right bit $i")
            assertEquals(expected, v7.isDark(b, a), "version info bottom-left bit $i")
        }
    }

    @Test
    fun autoSelectsVersionByCapacityForAllLevels() {
        val levels = QrErrorCorrectionLevel.entries
        for (level in levels) {
            for (version in 1..39) {
                val maxBytes = QrCodeEncoder.maxPayloadByteLength(version, level)
                assertTrue(maxBytes > 0, "capacity should be positive for v$version $level")
                val atCapacity = assertNotNull(
                    QrCodeEncoder.encode("A".repeat(maxBytes), level),
                    "encode at capacity v$version $level",
                )
                assertEquals(version, atCapacity.version, "max payload should pick version $version ($level)")
                assertEquals(version * 4 + 17, atCapacity.size)

                val nextVersion = assertNotNull(
                    QrCodeEncoder.encode("A".repeat(maxBytes + 1), level),
                    "encode over capacity v$version $level",
                )
                assertEquals(version + 1, nextVersion.version, "overflow should pick version ${version + 1} ($level)")
            }
        }
    }

    @Test
    fun supportsMaximumVersion40CapacityAndRejectsOverflow() {
        val maxBytes = QrCodeEncoder.maxPayloadByteLength(40, QrErrorCorrectionLevel.L)
        assertEquals(2953, maxBytes)
        val matrix = assertNotNull(
            QrCodeEncoder.encode("A".repeat(maxBytes), QrErrorCorrectionLevel.L),
        )
        assertEquals(40, matrix.version)
        assertEquals(177, matrix.size)

        assertNull(QrCodeEncoder.encode("A".repeat(maxBytes + 1), QrErrorCorrectionLevel.L))
        // 中文每字 3 字节：984 字 = 2952 字节可编码，985 字 = 2955 字节超限。
        assertNotNull(QrCodeEncoder.encode("中".repeat(984), QrErrorCorrectionLevel.L))
        assertNull(QrCodeEncoder.encode("中".repeat(985), QrErrorCorrectionLevel.L))
        // 明显超长输入应快速返回 null。
        assertNull(QrCodeEncoder.encode("A".repeat(100_000)))
    }

    @Test
    fun handlesBlankControlAndMalformedTextInputsWithoutCrashing() {
        assertNull(QrCodeEncoder.encode(""))
        assertNull(QrCodeEncoder.encode("   "))
        assertNull(QrCodeEncoder.encode("\n\t\r"))

        // 控制字符（含换行、回车、制表、NUL、ESC）按 UTF-8 字节正常编码。
        val withControl = "line1\nline2\r\n\t\u0000\u001B end"
        val matrix = assertNotNull(QrCodeEncoder.encode(withControl))
        assertEquals(2, matrix.version) // 20 字节，超过版本 1-M 的 14 字节容量

        // 孤立代理项由 Kotlin UTF-8 编码替换为合法码点，不应抛异常。
        val loneSurrogate = assertNotNull(QrCodeEncoder.encode("abc\uD800def"))
        assertEquals(1, loneSurrogate.version)
    }

    @Test
    fun errorCorrectionLevelsAffectVersionAsExpected() {
        val content = "https://ehall.example.edu.cn/booking?room=A101&token=" + "x".repeat(90)
        val l = assertNotNull(QrCodeEncoder.encode(content, QrErrorCorrectionLevel.L))
        val m = assertNotNull(QrCodeEncoder.encode(content, QrErrorCorrectionLevel.M))
        val q = assertNotNull(QrCodeEncoder.encode(content, QrErrorCorrectionLevel.Q))
        val h = assertNotNull(QrCodeEncoder.encode(content, QrErrorCorrectionLevel.H))
        assertTrue(l.version <= m.version, "L should not need a larger version than M")
        assertTrue(m.version <= q.version, "M should not need a larger version than Q")
        assertTrue(q.version <= h.version, "Q should not need a larger version than H")
        assertTrue(h.version > l.version, "long payload should require a larger version under H")
        assertEquals(QrErrorCorrectionLevel.L, l.errorCorrectionLevel)
        assertEquals(QrErrorCorrectionLevel.M, m.errorCorrectionLevel)
        assertEquals(QrErrorCorrectionLevel.Q, q.errorCorrectionLevel)
        assertEquals(QrErrorCorrectionLevel.H, h.errorCorrectionLevel)
    }

    @Test
    fun encodingIsDeterministic() {
        val first = assertNotNull(QrCodeEncoder.encode("deterministic-payload-二维码"))
        val second = assertNotNull(QrCodeEncoder.encode("deterministic-payload-二维码"))
        assertEquals(first.version, second.version)
        assertEquals(first.maskPattern, second.maskPattern)
        assertEquals(first.toAsciiRows(), second.toAsciiRows())
    }

    @Test
    fun matrixOutOfBoundsQueriesAreSafe() {
        val matrix = assertNotNull(QrCodeEncoder.encode("bounds"))
        assertEquals(false, matrix.isDark(-1, 0))
        assertEquals(false, matrix.isDark(0, -1))
        assertEquals(false, matrix.isDark(matrix.size, 0))
        assertEquals(false, matrix.isDark(0, matrix.size))
    }
}
