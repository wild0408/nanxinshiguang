package com.wild0408.nanxinshiguang.core.ui.qr

import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.qr.QrCodeEncoder
import com.wild0408.nanxinshiguang.core.qr.QrCodeMatrix
import com.wild0408.nanxinshiguang.core.qr.QrErrorCorrectionLevel

/** 二维码四周统一保留的 quiet zone 模块数（ISO/IEC 18004 推荐值）。 */
const val QR_QUIET_ZONE_MODULES: Int = 4

/**
 * 二维码渲染布局：像素画布尺寸、整数缩放倍数、居中偏移与模块矩阵。
 */
class QrRenderLayout internal constructor(
    val matrix: QrCodeMatrix,
    val sizePx: Int,
    val moduleScalePx: Int,
    val offsetPx: Int,
    val quietZoneModules: Int = QR_QUIET_ZONE_MODULES,
) {
    /** 模块（矩阵坐标）左上角对应的像素 X 坐标。 */
    fun moduleLeft(moduleX: Int): Int = offsetPx + (moduleX + quietZoneModules) * moduleScalePx

    /** 模块（矩阵坐标）左上角对应的像素 Y 坐标。 */
    fun moduleTop(moduleY: Int): Int = offsetPx + (moduleY + quietZoneModules) * moduleScalePx
}

/**
 * 与平台无关的 ARGB_8888 像素结果（`0xAARRGGBB`，行优先）。
 */
class QrRgbaImage internal constructor(
    val width: Int,
    val height: Int,
    val pixels: IntArray,
)

/**
 * 纯 Kotlin 的二维码像素渲染器：不依赖 Android / JVM / Skia，供各平台 actual 复用，
 * 也可在单元测试中直接验证像素输出。
 *
 * 语义约定：
 * - 白底黑码（不透明 ARGB）；
 * - 四周保留至少 [QR_QUIET_ZONE_MODULES] 个模块的 quiet zone；
 * - 模块使用整数像素缩放（`moduleScalePx >= 1`）以保证边缘清晰；
 * - 输出画布固定为 `sizePx x sizePx`，内容居中（剩余空白补白）；
 * - 空白内容、非法/超长内容、`sizePx <= 0` 或画布小于一个最小二维码（含 quiet zone）时返回 `null`。
 */
object QrBitmapRenderer {
    const val COLOR_WHITE: Int = 0xFFFFFFFF.toInt()
    const val COLOR_BLACK: Int = 0xFF000000.toInt()

    fun layout(
        content: String,
        sizePx: Int,
        level: QrErrorCorrectionLevel = QrErrorCorrectionLevel.M,
    ): QrRenderLayout? {
        if (content.isBlank() || sizePx <= 0) return null
        val matrix = runCatching { QrCodeEncoder.encode(content, level) }.getOrNull() ?: return null
        val totalModules = matrix.size + QR_QUIET_ZONE_MODULES * 2
        if (sizePx < totalModules) return null
        val scale = sizePx / totalModules
        val qrPixelSize = totalModules * scale
        val offset = (sizePx - qrPixelSize) / 2
        return QrRenderLayout(
            matrix = matrix,
            sizePx = sizePx,
            moduleScalePx = scale,
            offsetPx = offset,
        )
    }

    fun renderPixels(
        content: String,
        sizePx: Int,
        level: QrErrorCorrectionLevel = QrErrorCorrectionLevel.M,
    ): QrRgbaImage? {
        val layout = layout(content, sizePx, level) ?: return null
        val pixels = IntArray(sizePx * sizePx) { COLOR_WHITE }
        val matrix = layout.matrix
        val scale = layout.moduleScalePx
        for (moduleY in 0 until matrix.size) {
            val top = layout.moduleTop(moduleY)
            for (moduleX in 0 until matrix.size) {
                if (!matrix.isDark(moduleX, moduleY)) continue
                val left = layout.moduleLeft(moduleX)
                for (py in top until top + scale) {
                    val rowOffset = py * sizePx
                    for (px in left until left + scale) {
                        pixels[rowOffset + px] = COLOR_BLACK
                    }
                }
            }
        }
        return QrRgbaImage(sizePx, sizePx, pixels)
    }
}

/**
 * 跨平台渲染入口：将 [content] 生成白底黑码、四周 4 模块 quiet zone、整数缩放的 Compose [ImageBitmap]。
 *
 * - Android 平台 actual 使用 `android.graphics.Bitmap` + `asImageBitmap()`；
 * - JVM 桌面 / iOS / 鸿蒙 actual 使用 `org.jetbrains.skia`（`Image.makeRaster` + `toComposeImageBitmap()`）；
 * - 任何非法输入或平台异常都会返回 `null`，不会导致调用方崩溃。
 */
expect fun renderQrImageBitmap(
    content: String,
    sizePx: Int,
    level: QrErrorCorrectionLevel = QrErrorCorrectionLevel.M,
): ImageBitmap?

/**
 * 跨平台生成二维码 PNG 字节（用于保存二维码图片到文件/相册）。
 */
expect fun renderQrPngBytes(
    content: String,
    sizePx: Int,
    level: QrErrorCorrectionLevel = QrErrorCorrectionLevel.M,
): ByteArray?
