package com.wild0408.nanxinshiguang.core.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/** 跨平台通知权限状态。 */
enum class PlatformNotificationPermission {
    GRANTED,
    DENIED,
    NOT_DETERMINED,
    UNSUPPORTED,
}

/** 跨平台本地课程/考试提醒计划项。 */
@Immutable
data class ScheduledCourseReminder(
    val id: String,
    val title: String,
    val body: String,
    val triggerEpochMillis: Long,
)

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
    /** 是否支持通过系统文件选择器/存储面板导入导出统一门户加密密钥文件。 */
    val supportsKeyFileTransfer: Boolean = false,
    /** 是否支持把图片交给系统保存/分享面板。 */
    val supportsImageSave: Boolean = false,
    /** 是否支持应用内预览本地附件（PDF / Office 等）。 */
    val supportsInAppFilePreview: Boolean = false,
    /** 是否支持系统级本地通知与通知权限管理（iOS / HarmonyOS / Desktop / Android）。 */
    val supportsLocalNotifications: Boolean = false,
    /** 是否支持通过系统分享面板向应用传入取件短信等纯文本（HarmonyOS Share Kit 等）。 */
    val supportsInboundSharedText: Boolean = false,
    /** 是否启用服务页卡片形变展开过渡动画；关闭时直接以普通二级页推入跳转。 */
    val supportsCardMorphTransition: Boolean = true,
)

/**
 * 宿主 UI 能力桥接端口：由各端（Android / Desktop / iOS / HarmonyOS）在根 Composable 注入。
 * 未注入时自动回落到安全的空实现，便于预览与单元测试。
 */
interface PlatformUiHost {
    val capabilities: PlatformCapabilities get() = PlatformCapabilities()
    /**
     * 底部悬浮导航栏对系统底部安全区的额外收紧量。
     *
     * iOS 主屏幕指示条安全区（34pt）比 Android 手势导航栏更高，直接叠加会让底栏明显偏高；
     * iOS 宿主通过该值收紧避让高度以贴近 Android 观感，Android / 桌面保持 0.dp 不变。
     */
    val bottomBarBottomInsetTrim: Dp get() = 0.dp
    fun openUrl(url: String) = Unit
    fun copyText(label: String, text: String, sensitive: Boolean = false) = Unit
    fun readClipboardText(): String? = null
    fun shareText(text: String, title: String? = null) = Unit
    fun showToast(message: String) = Unit
    fun performHaptic(type: PlatformHaptic) = Unit
    fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? = null

    /**
     * 发起系统文件选择流程并读取用户选中文件的原始字节（仅用于导入加密密钥等小文件）。
     *
     * 回调约定：
     * - 返回 `true` 表示已发起系统选择/打开流程，随后会在平台主线程恰好回调一次 [onResult]；
     *   用户取消、无法读取或读取失败时传 `null`，成功时传完整文件字节。
     * - 返回 `false` 表示当前平台/宿主不支持或当前无法发起（如尚未挂载到窗口），此时不会回调。
     */
    fun pickFileBytes(onResult: (ByteArray?) -> Unit): Boolean = false

    /**
     * 发起系统相机二维码扫描流程（目前仅 iOS 宿主实现；其余平台默认返回 false）。
     *
     * 回调约定：
     * - 返回 `true` 表示已发起扫码流程，随后会在平台主线程恰好回调一次 [onResult]；
     *   用户取消、权限被拒绝、设备无相机或扫码失败时传 `null`，成功时传二维码文本。
     * - 返回 `false` 表示当前平台/宿主不支持或当前无法发起（如尚未挂载到窗口、已有扫码进行中），
     *   此时不会回调。
     */
    fun scanQrCode(onResult: (String?) -> Unit): Boolean = false

    /**
     * 开始持续定位更新（用于校园地图当前位置与步行导航）。
     * 返回 `false` 表示当前平台没有定位能力，不会回调。
     */
    fun startLocationUpdates(
        onLocation: (lng: Double, lat: Double, accuracyMeters: Int?) -> Unit,
        onError: (String) -> Unit,
    ): Boolean = false

    /** 停止定位更新；离开地图页面时调用。 */
    fun stopLocationUpdates() = Unit

    /**
     * 将字节保存为文件（例如调起系统“存储到文件”/分享面板）。
     *
     * @param suggestedFileName 建议文件名；平台实现必须过滤路径分隔符与相对路径片段，避免路径穿越。
     * 回调约定：
     * - 返回 `true` 表示已发起系统保存/分享流程，随后会在平台主线程恰好回调一次 [onResult]；
     *   用户取消或保存失败传 `false`，成功传 `true`。
     * - 返回 `false` 表示当前平台/宿主不支持或当前无法发起，此时不会回调。
     */
    fun saveFileBytes(
        suggestedFileName: String,
        bytes: ByteArray,
        onResult: (Boolean) -> Unit,
    ): Boolean = false

    /**
     * 使用系统应用内预览器打开字节文件（例如公告 PDF / Office 附件）。
     *
     * 回调约定：
     * - 返回 `true` 表示已发起预览流程，随后会在平台主线程回调一次 [onResult]（成功为 `true`）；
     * - 返回 `false` 表示当前平台/宿主不支持或当前无法发起，此时不会回调。
     */
    fun previewFileBytes(
        suggestedFileName: String,
        bytes: ByteArray,
        mimeType: String? = null,
        onResult: (Boolean) -> Unit = {},
    ): Boolean = false

    /** 异步查询当前系统通知权限状态，回调在主线程或安全线程触发。 */
    fun checkNotificationPermission(onResult: (PlatformNotificationPermission) -> Unit) {
        onResult(PlatformNotificationPermission.UNSUPPORTED)
    }

    /** 发起系统通知权限请求弹窗（已拒绝或不支持时回调 false）。 */
    fun requestNotificationPermission(onResult: (Boolean) -> Unit) {
        onResult(false)
    }

    /** 跳转到当前系统的应用通知设置页。 */
    fun openNotificationSettings() = Unit

    /** 发送一条本地系统通知（用于测试通知投递或跨端提醒）。 */
    fun sendLocalNotification(title: String, body: String): Boolean = false

    /** 覆盖排程未来一段时间的本地课程/考试提醒（iOS 使用 UNUserNotificationCenter，桌面/鸿蒙使用定时通知）。 */
    fun scheduleCourseReminders(reminders: List<ScheduledCourseReminder>) = Unit

    /** 取消全部已排程的本地课程/考试提醒。 */
    fun cancelCourseReminders() = Unit

    /**
     * 注册系统分享入站纯文本监听（例如鸿蒙 Share Kit 从系统短信分享取件码到南信时光）。
     * 注册时会立即回放启动阶段暂存的待处理文本；返回的 lambda 用于注销监听。
     */
    fun registerInboundSharedTextListener(onText: (String) -> Unit): () -> Unit = {}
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
