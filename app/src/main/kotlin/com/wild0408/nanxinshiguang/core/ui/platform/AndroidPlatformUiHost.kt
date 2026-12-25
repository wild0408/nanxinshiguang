package com.wild0408.nanxinshiguang.core.ui.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.ui.qr.renderQrImageBitmap
import com.wild0408.nanxinshiguang.core.platform.oem.SystemShareAndClipboard
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryStatus

/**
 * Android 宿主 UI 能力实现：桥接剪贴板、系统外链/分享、提示条与 共享二维码渲染。
 */
class AndroidPlatformUiHost(
    private val context: Context,
    private val documents: AndroidDocuments,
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
        supportsKeyFileTransfer = true,
        supportsImageSave = true,
        supportsLocalNotifications = true,
    )

    override fun pickFileBytes(onResult: (ByteArray?) -> Unit) = documents.pick(onResult)

    override fun saveFileBytes(suggestedFileName: String, bytes: ByteArray, onResult: (Boolean) -> Unit) =
        documents.save(suggestedFileName, bytes, onResult)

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

    override fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? =
        renderQrImageBitmap(content, sizePx)

    override fun checkNotificationPermission(onResult: (PlatformNotificationPermission) -> Unit) {
        val status = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.COURSE_REMINDER,
        )
        val perm = when (status) {
            NotificationDeliveryStatus.READY -> PlatformNotificationPermission.GRANTED
            NotificationDeliveryStatus.MISSING_PERMISSION -> PlatformNotificationPermission.NOT_DETERMINED
            NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED,
            NotificationDeliveryStatus.CHANNEL_DISABLED,
            -> PlatformNotificationPermission.DENIED
        }
        onResult(perm)
    }

    override fun openNotificationSettings() {
        NotificationDeliveryGuard.openAppNotificationSettings(context)
    }
}
