package com.wild0408.nanxinshiguang.core.ui.platform

import kotlinx.cinterop.ExperimentalForeignApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.wild0408.nanxinshiguang.core.ui.qr.renderQrImageBitmap
import platform.Foundation.NSDate
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.popoverPresentationController
import platform.UIKit.UIDocumentPickerMode
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/**
 * iOS 相机扫码桥接点：Swift 侧通过 `MainViewControllerKt.installIosQrScannerHostBridge`
 * 注入发起扫码的闭包，扫码结束后调用 `MainViewControllerKt.deliverIosQrScanResult` 投递结果。
 */
object IosQrScannerHostBridge {
    /**
     * 由 iOS 宿主 Swift 侧（AVFoundation 扫码控制器）通过
     * `MainViewControllerKt.installIosQrScannerHostBridge` 注入。
     * 无法发起（已有扫码进行中、无相机、权限拒绝或未找到可展示的控制器）时，
     * Swift 侧必须调用 `deliverIosQrScanResult(result = null)` 结束本次请求。
     */
    var startScanDelegate: (() -> Unit)? = null

    /** 当前等待中的扫码结果回调（一次性）。Swift 扫码结束后通过 `deliverIosQrScanResult` 投递。 */
    var pendingResultCallback: ((String?) -> Unit)? = null
}

/**
 * iOS 应用内附件预览桥接点：Swift 侧通过 `MainViewControllerKt.installIosFilePreviewBridge`
 * 注入使用 QuickLook 预览本地文件的闭包（文件名、临时文件绝对路径、MIME 类型）。
 */
object IosFilePreviewHostBridge {
    var presentDelegate: ((fileName: String, path: String, mimeType: String) -> Unit)? = null
}

/**
 * iOS CoreLocation 定位桥接点：Swift 侧通过 `MainViewControllerKt.installIosLocationHostBridge`
 * 注入开始/停止定位闭包，并通过 `deliverIosLocationUpdate` / `deliverIosLocationError` 回传结果。
 */
object IosLocationHostBridge {
    var startDelegate: (() -> Unit)? = null
    var stopDelegate: (() -> Unit)? = null
    var pendingLocationCallback: ((Double, Double, Int?) -> Unit)? = null
    var pendingErrorCallback: ((String) -> Unit)? = null
}

/**
 * iOS 宿主平台能力桥接（UIKit / Foundation）：
 * 将共享 UI 层的链接打开、剪贴板、系统分享与 Taptic Engine 触觉反馈桥接到苹果原生 API。
 */
class IosPlatformUiHost(
    private val rootViewControllerProvider: () -> UIViewController? = { null },
    private val onToast: (String) -> Unit = {},
) : PlatformUiHost {

    /**
     * UIDocumentPickerViewController.delegate 为弱引用，必须在宿主侧强引用委托直到回调触发；
     * 同时非空也代表当前已有一次文件选择流程在进行中。
     */
    private var activeDocumentPickerDelegate: IosDocumentPickerDelegate? = null

    /** 强引用正在展示的 UIActivityViewController 直到 completionWithItemsHandler 触发。 */
    private var activeSaveActivityController: UIActivityViewController? = null

    override val capabilities: PlatformCapabilities = PlatformCapabilities(
        supportsSmsExpressSync = false,
        supportsNotificationExpressListener = false,
        supportsHomeScreenWidgets = false, // 后续通过 WidgetKit Extension 接入
        supportsQuickSettingsTiles = false,
        supportsCameraQrScanner = true,
        supportsAlipayAppPay = false,
        supportsInAppApkUpdate = false,
        supportsSystemShare = true,
        supportsKeyFileTransfer = true,
        supportsImageSave = true,
        supportsInAppFilePreview = true,
        supportsLocalNotifications = true,
    )

    override val bottomBarBottomInsetTrim = 14.dp

    override fun openUrl(url: String) {
        val nsUrl = NSURL.URLWithString(url) ?: return
        UIApplication.sharedApplication.openURL(
            url = nsUrl,
            options = emptyMap<Any?, Any>(),
            completionHandler = null,
        )
    }

    override fun copyText(label: String, text: String, sensitive: Boolean) {
        UIPasteboard.generalPasteboard.string = text
        onToast("已复制：$label")
    }

    override fun readClipboardText(): String? = UIPasteboard.generalPasteboard.string

    override fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? =
        renderQrImageBitmap(content, sizePx)

    @OptIn(ExperimentalForeignApi::class)
    override fun pickFileBytes(onResult: (ByteArray?) -> Unit): Boolean {
        // 已有选择器进行中或尚未挂载到窗口时不发起，返回 false 且不回调。
        if (activeDocumentPickerDelegate != null) return false
        val presenter = rootViewControllerProvider()?.topMostPresentedViewController() ?: return false

        val delegate = IosDocumentPickerDelegate { url ->
            // 文档选择器回调在主线程；先释放强引用，再读取文件并切回主线程回调业务。
            activeDocumentPickerDelegate = null
            val bytes = url?.let { readBytesFromPickedUrl(it) }
            dispatchOnMain { onResult(bytes) }
        }
        activeDocumentPickerDelegate = delegate
        // iOS 14 起 UIKit 推荐使用 forOpeningContentTypes + UTType，但构造器参数与
        // platform.UniformTypeIdentifiers.UTTypeJSON/UTTypePlainText 的 Kotlin/Native 导出符号
        // 需在 macOS 实编译确认；此处采用旧的 documentTypes 初始化器（iOS 16 仍完全可用，仅弃用警告）
        // 配合 Import 模式：系统会把用户选中的文件复制到 App 沙箱临时目录后再回调。
        // 注：当前在 Windows 开发，该 UIKit 调用未在本地编译/真机验证，需在 macOS/Xcode 复核。
        val picker = UIDocumentPickerViewController(
            documentTypes = listOf("public.json", "public.text", "public.data"),
            inMode = UIDocumentPickerMode.UIDocumentPickerModeImport,
        )
        picker.delegate = delegate
        presenter.presentViewController(picker, animated = true, completion = null)
        return true
    }

    override fun scanQrCode(onResult: (String?) -> Unit): Boolean {
        val startScan = IosQrScannerHostBridge.startScanDelegate ?: return false
        if (IosQrScannerHostBridge.pendingResultCallback != null) return false
        IosQrScannerHostBridge.pendingResultCallback = onResult
        startScan()
        return true
    }

    override fun startLocationUpdates(
        onLocation: (lng: Double, lat: Double, accuracyMeters: Int?) -> Unit,
        onError: (String) -> Unit,
    ): Boolean {
        val start = IosLocationHostBridge.startDelegate ?: return false
        IosLocationHostBridge.pendingLocationCallback = onLocation
        IosLocationHostBridge.pendingErrorCallback = onError
        start()
        return true
    }

    override fun stopLocationUpdates() {
        IosLocationHostBridge.pendingLocationCallback = null
        IosLocationHostBridge.pendingErrorCallback = null
        IosLocationHostBridge.stopDelegate?.invoke()
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun saveFileBytes(
        suggestedFileName: String,
        bytes: ByteArray,
        onResult: (Boolean) -> Unit,
    ): Boolean {
        if (activeSaveActivityController != null) return false
        val presenter = rootViewControllerProvider()?.topMostPresentedViewController() ?: return false

        val safeFileName = sanitizeExportFileName(suggestedFileName)
        val tempPath = writeTempExportFile(safeFileName, bytes) ?: return false
        val tempUrl = NSURL.fileURLWithPath(tempPath)

        // 复用与 shareText 相同的系统分享面板：用户可选择“存储到文件”或分享出去。
        // 注：当前在 Windows 开发，该 UIKit 调用未在本地编译/真机验证，需在 macOS/Xcode 复核。
        val activityController = UIActivityViewController(
            activityItems = listOf(tempUrl),
            applicationActivities = null,
        )

        // iPad 上 UIActivityViewController 以 popover 展示；缺少有效 sourceView/sourceRect
        // 会触发 NSGenericException 崩溃，因此拿不到锚点视图时直接失败并清理临时文件。
        val popover = activityController.popoverPresentationController
        if (popover != null) {
            val sourceView = presenter.view
            if (sourceView == null) {
                deleteTempFile(tempPath)
                return false
            }
            popover.sourceView = sourceView
            popover.sourceRect = sourceView.bounds
        }

        var finished = false
        activityController.completionWithItemsHandler = { _, completed, _, error ->
            if (!finished) {
                finished = true
                activeSaveActivityController = null
                deleteTempFile(tempPath)
                val ok = completed && error == null
                dispatchOnMain { onResult(ok) }
            }
        }
        activeSaveActivityController = activityController
        presenter.presentViewController(activityController, animated = true, completion = null)
        return true
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun previewFileBytes(
        suggestedFileName: String,
        bytes: ByteArray,
        mimeType: String?,
        onResult: (Boolean) -> Unit,
    ): Boolean {
        val present = IosFilePreviewHostBridge.presentDelegate ?: return false
        if (rootViewControllerProvider()?.topMostPresentedViewController() == null) return false
        val safeFileName = sanitizeExportFileName(suggestedFileName)
        val tempPath = writeTempExportFile(safeFileName, bytes) ?: return false
        present(safeFileName, tempPath, mimeType.orEmpty())
        onResult(true)
        return true
    }

    override fun checkNotificationPermission(onResult: (PlatformNotificationPermission) -> Unit) {
        UNUserNotificationCenter.currentNotificationCenter()
            .getNotificationSettingsWithCompletionHandler { settings ->
                val permission = when (settings?.authorizationStatus) {
                    UNAuthorizationStatusAuthorized,
                    UNAuthorizationStatusProvisional,
                    UNAuthorizationStatusEphemeral,
                    -> PlatformNotificationPermission.GRANTED
                    UNAuthorizationStatusDenied -> PlatformNotificationPermission.DENIED
                    UNAuthorizationStatusNotDetermined -> PlatformNotificationPermission.NOT_DETERMINED
                    else -> PlatformNotificationPermission.DENIED
                }
                dispatchOnMain { onResult(permission) }
            }
    }

    override fun requestNotificationPermission(onResult: (Boolean) -> Unit) {
        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        UNUserNotificationCenter.currentNotificationCenter()
            .requestAuthorizationWithOptions(options) { granted, _ ->
                dispatchOnMain { onResult(granted) }
            }
    }

    override fun openNotificationSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        dispatchOnMain {
            UIApplication.sharedApplication.openURL(
                url = url,
                options = emptyMap<Any?, Any>(),
                completionHandler = null,
            )
        }
    }

    override fun sendLocalNotification(title: String, body: String): Boolean {
        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(body)
            setSound(UNNotificationSound.defaultSound())
        }
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = "nanxin_local_${NSUUID().UUIDString}",
            content = content,
            trigger = null,
        )
        UNUserNotificationCenter.currentNotificationCenter()
            .addNotificationRequest(request, withCompletionHandler = null)
        return true
    }

    override fun scheduleCourseReminders(reminders: List<ScheduledCourseReminder>) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.getPendingNotificationRequestsWithCompletionHandler { pending ->
            val oldIds = pending.orEmpty()
                .mapNotNull { (it as? UNNotificationRequest)?.identifier }
                .filter { it.startsWith("nanxin_course_") }
            if (oldIds.isNotEmpty()) {
                center.removePendingNotificationRequestsWithIdentifiers(oldIds)
            }
            val nowSec = NSDate().timeIntervalSince1970
            reminders.take(60).forEach { item ->
                val delaySec = (item.triggerEpochMillis / 1000.0) - nowSec
                if (delaySec >= 1.0) {
                    val content = UNMutableNotificationContent().apply {
                        setTitle(item.title)
                        setBody(item.body)
                        setSound(UNNotificationSound.defaultSound())
                    }
                    val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
                        timeInterval = delaySec,
                        repeats = false,
                    )
                    val req = UNNotificationRequest.requestWithIdentifier(
                        identifier = item.id,
                        content = content,
                        trigger = trigger,
                    )
                    center.addNotificationRequest(req, withCompletionHandler = null)
                }
            }
        }
    }

    override fun cancelCourseReminders() {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.getPendingNotificationRequestsWithCompletionHandler { pending ->
            val oldIds = pending.orEmpty()
                .mapNotNull { (it as? UNNotificationRequest)?.identifier }
                .filter { it.startsWith("nanxin_course_") }
            if (oldIds.isNotEmpty()) {
                center.removePendingNotificationRequestsWithIdentifiers(oldIds)
            }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun shareText(text: String, title: String?) {
        val vc = rootViewControllerProvider() ?: return
        val activityController = UIActivityViewController(
            activityItems = listOf(text),
            applicationActivities = null,
        )
        // iPad 上 UIActivityViewController 默认以 popover 形式展示；若未提供 sourceView/sourceRect
        // （或 barButtonItem），UIKit 会抛出 NSGenericException 导致崩溃（iPhone 上该控制器为 nil，可安全忽略）。
        // 注：当前在 Windows 环境开发，该 UIKit 调用未在本地实际编译/真机验证，需在 macOS/Xcode 复核。
        activityController.popoverPresentationController?.let { popover ->
            vc.view?.let { sourceView ->
                popover.sourceView = sourceView
                popover.sourceRect = sourceView.bounds
            }
        }
        vc.presentViewController(activityController, animated = true, completion = null)
    }

    override fun showToast(message: String) {
        onToast(message)
    }

    override fun performHaptic(type: PlatformHaptic) {
        when (type) {
            PlatformHaptic.LIGHT_TAP -> {
                UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight).impactOccurred()
            }
            PlatformHaptic.CONFIRM -> {
                UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium).impactOccurred()
            }
            PlatformHaptic.LONG_PRESS -> {
                UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy).impactOccurred()
            }
            PlatformHaptic.WARNING -> {
                UINotificationFeedbackGenerator()
                    .notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeWarning)
            }
        }
    }
}
