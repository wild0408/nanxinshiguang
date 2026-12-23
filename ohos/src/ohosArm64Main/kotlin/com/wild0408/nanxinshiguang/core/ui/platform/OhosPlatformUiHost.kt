package com.wild0408.nanxinshiguang.core.ui.platform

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
        supportsCameraQrScanner = false, // 后续通过 Scan Kit 接入
        supportsAlipayAppPay = false,
        supportsInAppApkUpdate = false,
        supportsSystemShare = true,
    )

    override fun openUrl(url: String) {
        bridgeProvider()?.openUrl(url)
    }

    override fun copyText(label: String, text: String, sensitive: Boolean) {
        bridgeProvider()?.copyText(label, text)
    }

    override fun readClipboardText(): String? = bridgeProvider()?.readClipboardText()

    override fun showToast(message: String) {
        bridgeProvider()?.showToast(message)
    }

    override fun performHaptic(type: PlatformHaptic) {
        bridgeProvider()?.performHaptic(type.name)
    }
}
