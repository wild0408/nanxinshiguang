package com.wild0408.nanxinshiguang.core.ui.platform

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.wild0408.nanxinshiguang.core.platform.oem.SystemShareAndClipboard
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager

/**
 * Android 宿主 UI 能力实现：桥接剪贴板、系统外链/分享、提示条与 ZXing 二维码渲染。
 */
class AndroidPlatformUiHost(
    private val context: Context,
) : PlatformUiHost {

    override val capabilities: PlatformCapabilities = PlatformCapabilities(
        supportsSmsExpressSync = true,
        supportsNotificationExpressListener = true,
        supportsHomeScreenWidgets = true,
        supportsQuickSettingsTiles = true,
        supportsCameraQrScanner = true,
        supportsAlipayAppPay = true,
        supportsInAppApkUpdate = true,
        supportsSystemShare = true,
    )

    override fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    override fun copyText(label: String, text: String, sensitive: Boolean) {
        SystemShareAndClipboard.copyText(
            context = context,
            label = label,
            text = text,
            sensitive = sensitive,
        )
    }

    override fun readClipboardText(): String? = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
    }.getOrNull()

    override fun shareText(text: String, title: String?) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    override fun showToast(message: String) {
        ToastManager.show(message)
    }

    override fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? = runCatching {
        if (content.isBlank() || sizePx <= 0) return null
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1,
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx) { index ->
            val x = index % sizePx
            val y = index / sizePx
            if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        bmp.asImageBitmap()
    }.getOrNull()
}
