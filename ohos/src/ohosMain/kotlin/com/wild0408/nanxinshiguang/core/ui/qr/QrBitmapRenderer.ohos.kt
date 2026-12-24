package com.wild0408.nanxinshiguang.core.ui.qr

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.wild0408.nanxinshiguang.core.qr.QrErrorCorrectionLevel
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

/**
 * 鸿蒙原生（ohosArm64）actual：与 `ui-shared/src/skikoMain` 的桌面 / iOS 实现保持同一策略，
 * 复用 Compose-OHOS / ovCompose 内置的 Skiko（`org.jetbrains.skia.Image.makeRaster`）生成位图。
 *
 * 说明与未实编风险：
 * - 本仓库主 Gradle 工程未 include `ohos/`（独立工程需替换 `REPLACE_WITH_*` 工具链版本），
 *   因此该文件当前无法在主仓构建中实际编译验证，仅与已验证的 skikoMain 版本保持逐行同构；
 * - 若所接入的 Compose-OHOS / ovCompose 版本缺少 `Image.makeRaster(ImageInfo, ByteArray, Int)` /
 *   `ColorAlphaType.PREMUL` 等 API，可改为：
 *   1) 使用 `org.jetbrains.skia.Surface.makeRasterN32Premul(size, size)` + `Canvas.clear/drawRect` 按模块绘制后
 *      `makeImageSnapshot().toComposeImageBitmap()`；或
 *   2) 通过 N-API 将 RGBA 像素交给 ArkTS `@ohos.multimedia.image` 创建 PixelMap 后再包装为 ImageBitmap。
 * - 本文件严格不引入任何 `android.*` / `java.*` / `javax.*` 依赖。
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
    image.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG, 100)?.bytes
}.getOrNull()
