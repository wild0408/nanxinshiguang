package com.wild0408.nanxinshiguang.core.ui.qr

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.wild0408.nanxinshiguang.core.qr.QrErrorCorrectionLevel
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

/**
 * JVM 桌面与 iOS 共用的 Skiko actual：将共享 ARGB 像素转换为 RGBA_8888 字节后，
 * 使用 `org.jetbrains.skia.Image.makeRaster` 构造图像，并转换为 Compose `ImageBitmap`。
 */
actual fun renderQrImageBitmap(
    content: String,
    sizePx: Int,
    level: QrErrorCorrectionLevel,
): ImageBitmap? = runCatching<ImageBitmap?> {
    val rendered = QrBitmapRenderer.renderPixels(content, sizePx, level) ?: return@runCatching null
    val width = rendered.width
    val height = rendered.height
    val argb = rendered.pixels
    val rgba = ByteArray(width * height * 4)
    for (i in argb.indices) {
        val color = argb[i]
        val offset = i * 4
        rgba[offset] = ((color ushr 16) and 0xFF).toByte()
        rgba[offset + 1] = ((color ushr 8) and 0xFF).toByte()
        rgba[offset + 2] = (color and 0xFF).toByte()
        rgba[offset + 3] = ((color ushr 24) and 0xFF).toByte()
    }
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
    val image = Image.makeRaster(info, rgba, width * 4)
    image.toComposeImageBitmap()
}.getOrNull()

actual fun renderQrPngBytes(
    content: String,
    sizePx: Int,
    level: QrErrorCorrectionLevel,
): ByteArray? = runCatching<ByteArray?> {
    val rendered = QrBitmapRenderer.renderPixels(content, sizePx, level) ?: return@runCatching null
    val width = rendered.width
    val height = rendered.height
    val argb = rendered.pixels
    val rgba = ByteArray(width * height * 4)
    for (i in argb.indices) {
        val color = argb[i]
        val offset = i * 4
        rgba[offset] = ((color ushr 16) and 0xFF).toByte()
        rgba[offset + 1] = ((color ushr 8) and 0xFF).toByte()
        rgba[offset + 2] = (color and 0xFF).toByte()
        rgba[offset + 3] = ((color ushr 24) and 0xFF).toByte()
    }
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
    val image = Image.makeRaster(info, rgba, width * 4)
    image.encodeToData(EncodedImageFormat.PNG, 100)?.bytes
}.getOrNull()
