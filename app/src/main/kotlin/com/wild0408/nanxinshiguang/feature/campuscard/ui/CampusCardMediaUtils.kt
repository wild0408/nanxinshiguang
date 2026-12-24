package com.wild0408.nanxinshiguang.feature.campuscard.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.compose.ui.graphics.asAndroidBitmap
import com.wild0408.nanxinshiguang.core.qr.QrErrorCorrectionLevel
import com.wild0408.nanxinshiguang.core.ui.qr.renderQrImageBitmap
import java.io.File
import java.io.FileOutputStream

/**
 * 校园一卡通二维码生成、安全键盘图片解码及相册保存工具。
 */
internal object CampusCardMediaUtils {

    fun generateQrBitmap(content: String, sizePx: Int = 560): Bitmap? =
        renderQrImageBitmap(content, sizePx, QrErrorCorrectionLevel.Q)?.asAndroidBitmap()

    fun decodeBase64Bitmap(raw: String): Bitmap? = runCatching {
        val pure = raw.substringAfter("base64,", raw)
        val bytes = Base64.decode(pure, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileName: String): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$fileName.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NanxinShiguang")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建相册图片")
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    error("二维码写入失败")
                }
            } ?: error("无法打开相册输出流")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "NanxinShiguang",
            ).apply { mkdirs() }
            val file = File(dir, "$fileName.png")
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    error("二维码写入失败")
                }
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                arrayOf("image/png"),
                null,
            )
        }
    }
}
