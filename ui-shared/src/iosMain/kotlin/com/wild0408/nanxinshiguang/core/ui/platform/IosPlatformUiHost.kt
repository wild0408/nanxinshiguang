package com.wild0408.nanxinshiguang.core.ui.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController

/**
 * iOS 宿主平台能力桥接（UIKit / Foundation）：
 * 将共享 UI 层的链接打开、剪贴板、系统分享与 Taptic Engine 触觉反馈桥接到苹果原生 API。
 */
class IosPlatformUiHost(
    private val rootViewControllerProvider: () -> UIViewController? = { null },
    private val onToast: (String) -> Unit = {},
) : PlatformUiHost {

    override val capabilities: PlatformCapabilities = PlatformCapabilities(
        supportsSmsExpressSync = false,
        supportsNotificationExpressListener = false,
        supportsHomeScreenWidgets = false, // 后续通过 WidgetKit Extension 接入
        supportsQuickSettingsTiles = false,
        supportsCameraQrScanner = false, // 后续通过 AVFoundation 接入
        supportsAlipayAppPay = false,
        supportsInAppApkUpdate = false,
        supportsSystemShare = true,
    )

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
