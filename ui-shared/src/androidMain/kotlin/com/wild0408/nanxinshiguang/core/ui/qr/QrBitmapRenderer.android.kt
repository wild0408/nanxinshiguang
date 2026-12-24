package com.wild0408.nanxinshiguang.core.ui.qr

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.wild0408.nanxinshiguang.core.qr.QrErrorCorrectionLevel
import java.io.ByteArrayOutputStream

/**
 * Android actual：复用共享像素渲染结果，通过 `Bitmap.setPixels` + `asImageBitmap()` 构造 Compose 位图，
 * 不依赖 ZXing 或任何第三方二维码库。
 */
actual fun renderQrImageBitmap(
    content: String,
    sizePx: Int,
    level: QrErrorCorrectionLevel,
): ImageBitmap? = runCatching<ImageBitmap?> {
    val rendered = QrBitmapRenderer.renderPixels(content, sizePx, level) ?: return@runCatching null
    val bitmap = Bitmap.createBitmap(rendered.width, rendered.height, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(rendered.pixels, 0, rendered.width, 0, 0, rendered.width, rendered.height)
    bitmap.asImageBitmap()
}.getOrNull()

actual fun renderQrPngBytes(
    content: String,
    sizePx: Int,
    level: QrErrorCorrectionLevel,
): ByteArray? = runCatching<ByteArray?> {
    val rendered = QrBitmapRenderer.renderPixels(content, sizePx, level) ?: return@runCatching null
    val bitmap = Bitmap.createBitmap(rendered.width, rendered.height, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(rendered.pixels, 0, rendered.width, 0, 0, rendered.width, rendered.height)
    val out = ByteArrayOutputStream()
    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) return@runCatching null
    out.toByteArray()
}.getOrNull()
