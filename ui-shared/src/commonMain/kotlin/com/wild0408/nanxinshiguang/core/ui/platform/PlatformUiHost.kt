package com.wild0408.nanxinshiguang.core.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp

/**
 * 跨平台位图解码（替代 UI 层分散的 `android.graphics.BitmapFactory` + `asImageBitmap()`）。
 * Android 走 `BitmapFactory`，桌面 / iOS / 鸿蒙（Skiko）走 `org.jetbrains.skia.Image`。
 */
expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?

/** 平台触觉反馈类型（与具体 OS 震动常量解耦）。 */
enum class PlatformHaptic {
    LIGHT_TAP,
    CONFIRM,
    LONG_PRESS,
    WARNING,
}

/**
 * 声明当前宿主平台支持哪些 OS 专属能力，供共享页面自动隐藏或降级不可用入口。
 */
@Immutable
data class PlatformCapabilities(
    val supportsSmsExpressSync: Boolean = false,
    val supportsNotificationExpressListener: Boolean = false,
    val supportsHomeScreenWidgets: Boolean = false,
    val supportsQuickSettingsTiles: Boolean = false,
    val supportsCameraQrScanner: Boolean = false,
    val supportsAlipayAppPay: Boolean = false,
    val supportsInAppApkUpdate: Boolean = false,
    val supportsSystemShare: Boolean = false,
)

/**
 * 宿主 UI 能力桥接端口：由各端（Android / Desktop / iOS / HarmonyOS）在根 Composable 注入。
 * 未注入时自动回落到安全的空实现，便于预览与单元测试。
 */
interface PlatformUiHost {
    val capabilities: PlatformCapabilities get() = PlatformCapabilities()
    fun openUrl(url: String) = Unit
    fun copyText(label: String, text: String, sensitive: Boolean = false) = Unit
    fun readClipboardText(): String? = null
    fun shareText(text: String, title: String? = null) = Unit
    fun showToast(message: String) = Unit
    fun performHaptic(type: PlatformHaptic) = Unit
    fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? = null
}

object NoOpPlatformUiHost : PlatformUiHost

val LocalPlatformUiHost = staticCompositionLocalOf<PlatformUiHost> { NoOpPlatformUiHost }

/**
 * 跨平台窗口尺寸快照（替代 `LocalConfiguration.current.screenWidthDp` 等 Android 专属调用）。
 */
@Immutable
data class PlatformWindowMetrics(
    val widthDp: Int,
    val heightDp: Int,
    val isInMultiWindowMode: Boolean = false,
) {
    val isExpanded: Boolean get() = widthDp >= 840
    val isMedium: Boolean get() = widthDp in 600 until 840
    val isCompact: Boolean get() = widthDp < 600
}

@Composable
expect fun rememberPlatformWindowMetrics(): PlatformWindowMetrics

/** 统一的顶部系统栏避让高度（Android 取 statusBars ∪ captionBar，桌面/iOS 取 safeDrawing 或 0.dp）。 */
@Composable
expect fun rememberPlatformTopSystemBarInset(): Dp
