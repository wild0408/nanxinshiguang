package com.wild0408.nanxinshiguang.core.qr

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.wild0408.nanxinshiguang.core.ui.qr.QrBitmapRenderer
import com.wild0408.nanxinshiguang.core.ui.qr.QrRgbaImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 使用工程已有 ZXing core 对共享 QR 编码器与跨平台像素渲染器进行端到端解码验证。
 * 注意：这里只依赖 :ui-shared 中不涉及 Android/Compose 类型的纯像素渲染 API，
 * 因此可直接在 JVM 单元测试中运行。
 */
class QrCodeEncoderZxingTest {

    private fun render(
        content: String,
        level: QrErrorCorrectionLevel = QrErrorCorrectionLevel.M,
        sizePx: Int = 560,
    ): QrRgbaImage {
        val image = assertNotNull(
            QrBitmapRenderer.renderPixels(content, sizePx, level),
            "renderPixels returned null for content.length=${content.length}, level=$level, sizePx=$sizePx",
        )
        assertEquals(sizePx, image.width)
        assertEquals(sizePx, image.height)
        assertEquals(sizePx * sizePx, image.pixels.size)
        return image
    }

    private fun decode(image: QrRgbaImage): String {
        val source = RGBLuminanceSource(image.width, image.height, image.pixels)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        val result = QRCodeReader().decode(binaryBitmap)
        return result.text
    }

    private fun assertRoundTrip(
        content: String,
        level: QrErrorCorrectionLevel = QrErrorCorrectionLevel.M,
        sizePx: Int = 560,
        message: String = "",
    ) {
        val decoded = decode(render(content, level, sizePx))
        assertEquals(content, decoded, message.ifEmpty { "round-trip failed for level=$level sizePx=$sizePx" })
    }

    @Test
    fun decodesRepresentativePayloadsAcrossAllErrorCorrectionLevels() {
        val longUrl = "https://ehall.nju.edu.cn/portal/site/booking/confirm?venue=仙林校区体育馆&date=2026-05-01&slot=18:00-19:00&token=" +
            "a1b2c3d4e5f6g7h8".repeat(5)
        assertTrue(longUrl.toByteArray(Charsets.UTF_8).size in 170..230, "long URL should be about 180-220 UTF-8 bytes")

        val payloads = listOf(
            "HELLO-WORLD-2026",
            "https://nanxin.example.edu.cn/s/booking?date=2026-05-01&room=A101&token=" + "0123456789abcdef".repeat(7),
            "南新时光二维码测试：请于 2026 年 5 月 1 日到仙林校区报到，预约成功。",
            "第一行：课程提醒\n第二行：高等数学 @ 教一 101\r\nTHIRD LINE\n第四行：结束",
            longUrl,
        )
        for (level in QrErrorCorrectionLevel.entries) {
            for (payload in payloads) {
                assertRoundTrip(payload, level, message = "failed payload=${payload.take(30)} level=$level")
            }
        }
    }

    @Test
    fun decodesEveryQrVersionAtFullByteCapacityForAllLevels() {
        for (level in QrErrorCorrectionLevel.entries) {
            for (version in 1..40) {
                val maxBytes = QrCodeEncoder.maxPayloadByteLength(version, level)
                val payload = "A".repeat(maxBytes)
                val matrix = assertNotNull(
                    QrCodeEncoder.encode(payload, level),
                    "encode failed at max capacity v$version $level",
                )
                assertEquals(version, matrix.version, "version mismatch at max capacity ($level)")
                assertEquals(version * 4 + 17, matrix.size)

                val image = render(payload, level, sizePx = 560)
                assertEquals(
                    payload,
                    decode(image),
                    "ZXing decode failed at v$version $level (${maxBytes} bytes)",
                )
            }
        }
    }

    @Test
    fun decodesAtVariousRenderSizesIncludingCallerSizes480And560() {
        val content = "南新时光-480px-二维码-QR-\n" + "https://example.edu.cn/" + "x".repeat(60)
        for (sizePx in listOf(290, 300, 320, 480, 560, 720)) {
            assertRoundTrip(content, QrErrorCorrectionLevel.M, sizePx, "sizePx=$sizePx")
        }
    }

    @Test
    fun decodesChineseSingleLineAndEmojiPayload() {
        assertRoundTrip("南新时光", QrErrorCorrectionLevel.M)
        assertRoundTrip("二维码：中文、标点！？《》", QrErrorCorrectionLevel.Q)
        assertRoundTrip("emoji 😀🚀 测试", QrErrorCorrectionLevel.M)
    }

    @Test
    fun rendererRejectsInvalidInputsWithoutCrashing() {
        assertNull(QrBitmapRenderer.renderPixels("", 560))
        assertNull(QrBitmapRenderer.renderPixels("   \n\t", 560))
        assertNull(QrBitmapRenderer.renderPixels("A".repeat(3000), 560))
        assertNull(QrBitmapRenderer.renderPixels("HELLO", 0))
        assertNull(QrBitmapRenderer.renderPixels("HELLO", -10))
        // 版本 1 矩阵 21 模块 + 8 模块 quiet zone = 29 模块，画布过小无法整数缩放容纳时返回 null。
        assertNull(QrBitmapRenderer.layout("HELLO", 28))
        val minimum = assertNotNull(QrBitmapRenderer.renderPixels("HELLO", 29))
        assertEquals(29, minimum.width)
        assertEquals(29, minimum.height)
        assertNull(QrBitmapRenderer.layout("A".repeat(3000), 560))
    }

    @Test
    fun renderedPixelsHaveExpectedDimensionsIntegerScaleAndFourModuleQuietZone() {
        for (sizePx in listOf(290, 300, 480, 560)) {
            val content = "size=$sizePx 南新时光"
            val layout = assertNotNull(QrBitmapRenderer.layout(content, sizePx, QrErrorCorrectionLevel.M))
            val image = render(content, QrErrorCorrectionLevel.M, sizePx)
            val matrix = layout.matrix
            val totalModules = matrix.size + 8
            val expectedScale = sizePx / totalModules
            assertEquals(expectedScale, layout.moduleScalePx, "scale for sizePx=$sizePx")
            assertTrue(layout.moduleScalePx >= 1)
            val qrPixelSize = totalModules * layout.moduleScalePx
            assertEquals((sizePx - qrPixelSize) / 2, layout.offsetPx)

            // 画布四边 quiet zone（至少 4 模块）必须为纯白。
            val quietPx = layout.offsetPx + layout.quietZoneModules * layout.moduleScalePx
            for (y in 0 until sizePx) {
                for (x in 0 until sizePx) {
                    val inQuietBorder = x < quietPx || y < quietPx || x >= sizePx - quietPx || y >= sizePx - quietPx
                    if (inQuietBorder) {
                        assertEquals(
                            QrBitmapRenderer.COLOR_WHITE,
                            image.pixels[y * sizePx + x],
                            "quiet zone pixel not white at ($x,$y), sizePx=$sizePx",
                        )
                    }
                }
            }

            // 每个模块中心采样像素颜色应与矩阵一致。
            for (my in 0 until matrix.size) {
                val py = layout.moduleTop(my) + layout.moduleScalePx / 2
                for (mx in 0 until matrix.size) {
                    val px = layout.moduleLeft(mx) + layout.moduleScalePx / 2
                    val expected = if (matrix.isDark(mx, my)) {
                        QrBitmapRenderer.COLOR_BLACK
                    } else {
                        QrBitmapRenderer.COLOR_WHITE
                    }
                    assertEquals(expected, image.pixels[py * sizePx + px], "module ($mx,$my) pixel mismatch, sizePx=$sizePx")
                }
            }

            // 图像只包含不透明黑/白两种颜色。
            assertTrue(image.pixels.all { it == QrBitmapRenderer.COLOR_BLACK || it == QrBitmapRenderer.COLOR_WHITE })
            assertEquals(content, decode(image))
        }
    }
}
