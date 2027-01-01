package com.wild0408.nanxinshiguang.core.ui.platform

import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.qr.renderQrImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ArkTS 侧 `OhosPlatformBridge.ets` 通过 N-API 注入的回调契约。
 */
interface OhosNativeUiBridge {
    fun openUrl(url: String)
    fun copyText(label: String, text: String)
    fun readClipboardText(): String?
    fun showToast(message: String)
    fun performHaptic(kind: String)
}

/**
 * 鸿蒙原生宿主 [PlatformUiHost] 实现：将共享 UI 层的系统操作转发给 ArkTS `OhosPlatformBridge`。
 */
class OhosPlatformUiHost(
    private val bridgeProvider: () -> OhosNativeUiBridge?,
) : PlatformUiHost {

    private val reminderScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val reminderJobs = mutableListOf<Job>()

    override val capabilities: PlatformCapabilities = PlatformCapabilities(
        supportsSmsExpressSync = false,
        supportsNotificationExpressListener = false,
        supportsHomeScreenWidgets = false, // 后续通过 ArkTS FormExtensionAbility 服务卡片接入
        supportsQuickSettingsTiles = false,
        supportsCameraQrScanner = true,
        supportsAlipayAppPay = false,
        supportsInAppApkUpdate = false,
        supportsKeyFileTransfer = true,
        supportsImageSave = true,
        supportsSystemShare = true,
        supportsInAppFilePreview = true,
        supportsLocalNotifications = true,
        supportsInboundSharedText = true,
        supportsCardMorphTransition = false,
    )

    override fun openUrl(url: String) {
        val bridge = bridgeProvider()
        if (bridge != null) bridge.openUrl(url) else OhosNativeBridge.openUrl(url)
    }

    override fun copyText(label: String, text: String, sensitive: Boolean) {
        val bridge = bridgeProvider()
        if (bridge != null) bridge.copyText(label, text) else OhosNativeBridge.copyText(label, text)
    }

    override fun readClipboardText(): String? = bridgeProvider()?.readClipboardText()

    override fun shareText(text: String, title: String?) {
        OhosNativeBridge.shareText(text, title)
    }

    override fun showToast(message: String) {
        val bridge = bridgeProvider()
        if (bridge != null) bridge.showToast(message) else OhosNativeBridge.showToast(message)
    }

    override fun performHaptic(type: PlatformHaptic) {
        val bridge = bridgeProvider()
        if (bridge != null) bridge.performHaptic(type.name) else OhosNativeBridge.performHaptic(type.name)
    }

    override fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? =
        renderQrImageBitmap(content, sizePx)

    override fun pickFileBytes(onResult: (ByteArray?) -> Unit): Boolean =
        OhosFileBridge.start(null, null, onResult)

    override fun saveFileBytes(suggestedFileName: String, bytes: ByteArray, onResult: (Boolean) -> Unit): Boolean {
        val name = sanitizeFileName(suggestedFileName, fallback = "export")
        return OhosFileBridge.start(name, bytes) { onResult(it != null) }
    }

    override fun previewFileBytes(
        suggestedFileName: String,
        bytes: ByteArray,
        mimeType: String?,
        onResult: (Boolean) -> Unit,
    ): Boolean {
        val name = sanitizeFileName(suggestedFileName, fallback = "preview")
        return OhosPreviewBridge.start(name, mimeType, bytes, onResult)
    }

    override fun startLocationUpdates(
        onLocation: (lng: Double, lat: Double, accuracyMeters: Int?) -> Unit,
        onError: (String) -> Unit,
    ): Boolean = OhosLocationBridge.start(onLocation, onError)

    override fun stopLocationUpdates() {
        OhosLocationBridge.stop()
    }

    override fun scanQrCode(onResult: (String?) -> Unit): Boolean =
        OhosQrScanBridge.begin(onResult)

    override fun checkNotificationPermission(onResult: (PlatformNotificationPermission) -> Unit) {
        OhosNotificationBridge.checkPermission { granted ->
            onResult(
                if (granted) PlatformNotificationPermission.GRANTED
                else PlatformNotificationPermission.NOT_DETERMINED,
            )
        }
    }

    override fun requestNotificationPermission(onResult: (Boolean) -> Unit) {
        OhosNotificationBridge.requestPermission(onResult)
    }

    override fun openNotificationSettings() {
        OhosNativeBridge.openNotificationSettings()
    }

    override fun sendLocalNotification(title: String, body: String): Boolean =
        OhosNativeBridge.sendLocalNotification(title, body)

    override fun scheduleCourseReminders(reminders: List<ScheduledCourseReminder>) {
        cancelCourseReminders()
        val now = currentTimeMillis()
        reminders.forEach { item ->
            val delayMs = item.triggerEpochMillis - now
            if (delayMs > 0L) {
                reminderJobs += reminderScope.launch {
                    delay(delayMs)
                    sendLocalNotification(item.title, item.body)
                }
            }
        }
    }

    override fun cancelCourseReminders() {
        reminderJobs.forEach { it.cancel() }
        reminderJobs.clear()
    }

    fun close() {
        cancelCourseReminders()
        reminderScope.cancel()
    }

    override fun registerInboundSharedTextListener(onText: (String) -> Unit): () -> Unit =
        OhosSharedTextBridge.register(onText)

    private fun sanitizeFileName(raw: String, fallback: String): String =
        raw.substringAfterLast('/').substringAfterLast('\\')
            .filterNot { it.isISOControl() }
            .trim()
            .trim('.')
            .ifBlank { fallback }
}
