package com.wild0408.nanxinshiguang.core.ui.platform

import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.ui.qr.renderQrImageBitmap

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

    override val capabilities: PlatformCapabilities = PlatformCapabilities(
        supportsSmsExpressSync = false,
        supportsNotificationExpressListener = false,
        supportsHomeScreenWidgets = false, // 后续通过 ArkTS FormExtensionAbility 服务卡片接入
        supportsQuickSettingsTiles = false,
        supportsCameraQrScanner = true,
        supportsAlipayAppPay = false,
        supportsInAppApkUpdate = false,
        // ArkTS `OhosPlatformBridge.ets` 目前仅实现了 openUrl/copy/readClipboard/showToast/haptic，
        // 尚未接入系统分享（Share Kit / systemShare），先保持 false 让共享层自动隐藏分享入口。
        supportsSystemShare = false,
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

    override fun scanQrCode(onResult: (String?) -> Unit): Boolean =
        OhosQrScanBridge.begin(onResult)
}
