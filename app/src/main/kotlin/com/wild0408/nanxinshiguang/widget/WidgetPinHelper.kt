package com.wild0408.nanxinshiguang.widget

import android.app.AppOpsManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Process
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.RomType
import com.wild0408.nanxinshiguang.widget.bulletin.BulletinWidgetProvider
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeProvider
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeProvider
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetProvider
import com.wild0408.nanxinshiguang.widget.express.ExpressWidgetProvider
import com.wild0408.nanxinshiguang.widget.list_vertical.ListVerticalNativeProvider
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeProvider

/**
 * 桌面小组件一键固定结果。
 */
enum class WidgetPinResult {
    /** 系统桌面已受理固定请求 */
    REQUESTED,

    /** 小米/澎湃 OS 未授予「桌面快捷方式」权限，需引导去权限页开启 */
    NEEDS_MIUI_SHORTCUT_PERMISSION,

    /** 当前桌面不支持应用内一键固定，需返回桌面手动添加 */
    UNSUPPORTED_LAUNCHER,
}

/**
 * 桌面小组件一键固定条目定义。
 */
data class PinnableWidgetSpec(
    val title: String,
    val subtitle: String,
    val providerClass: Class<*>,
)

/**
 * 一键添加桌面小组件工具（封装 Android 8+ `requestPinAppWidget` 与厂商桌面兼容提示）。
 */
object WidgetPinHelper {

    /** 小米 MIUI / HyperOS「桌面快捷方式」AppOps 权限码 */
    private const val OP_MIUI_INSTALL_SHORTCUT = 10017

    val allWidgets: List<PinnableWidgetSpec> = listOf(
        PinnableWidgetSpec(
            title = "今日课表（紧凑 2×2）",
            subtitle = "小尺寸桌面卡片，一眼看今日剩余课程",
            providerClass = CompactNativeProvider::class.java,
        ),
        PinnableWidgetSpec(
            title = "下一节课（迷你 2×1）",
            subtitle = "极简条状卡片，展示下一节课程与教室",
            providerClass = TinyNativeProvider::class.java,
        ),
        PinnableWidgetSpec(
            title = "双日课表（4×2）",
            subtitle = "左右分栏同屏查看今日与明日课程",
            providerClass = DoubleDaysNativeProvider::class.java,
        ),
        PinnableWidgetSpec(
            title = "课程列表（纵向 4×2）",
            subtitle = "可滚动查看今日全部课程详情",
            providerClass = ListVerticalNativeProvider::class.java,
        ),
        PinnableWidgetSpec(
            title = "宿舍电费（紧凑 2×2）",
            subtitle = "快速查看宿舍剩余电量与预警状态",
            providerClass = ElectricityWidgetProvider.Compact::class.java,
        ),
        PinnableWidgetSpec(
            title = "宿舍电费（详版 4×2）",
            subtitle = "电量进度条、估算可用天数与一键刷新",
            providerClass = ElectricityWidgetProvider.Detailed::class.java,
        ),
        PinnableWidgetSpec(
            title = "校园公告（4×2）",
            subtitle = "桌面直览最新订阅与全校公告列表",
            providerClass = BulletinWidgetProvider::class.java,
        ),
        PinnableWidgetSpec(
            title = "快递取件码（4×2）",
            subtitle = "桌面滚动查看待取件码与驿站，支持一键标记已取",
            providerClass = ExpressWidgetProvider::class.java,
        ),
    )

    fun isPinSupported(context: Context): Boolean {
        if (RomDetector.current().isContainerEnvironment) return false
        return runCatching {
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
        }.getOrDefault(false)
    }

    /**
     * 检查小米 / 澎湃 OS 是否已开启「桌面快捷方式」权限（OP_INSTALL_SHORTCUT = 10017）。
     * 未开启时，`com.miui.home` 会静默拦截 `requestPinAppWidget` 且不弹任何提示。
     */
    fun hasMiuiShortcutPermission(context: Context): Boolean {
        val rom = RomDetector.current().type
        if (rom != RomType.HYPER_OS && rom != RomType.MIUI) return true
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return true
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java,
            )
            val mode = method.invoke(appOps, OP_MIUI_INSTALL_SHORTCUT, Process.myUid(), context.packageName) as Int
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(true)
    }

    /**
     * 请求系统桌面固定指定小组件。
     */
    fun requestPin(context: Context, providerClass: Class<*>): WidgetPinResult {
        if (!isPinSupported(context)) return WidgetPinResult.UNSUPPORTED_LAUNCHER
        if (!hasMiuiShortcutPermission(context)) {
            return WidgetPinResult.NEEDS_MIUI_SHORTCUT_PERMISSION
        }
        val accepted = runCatching {
            val manager = AppWidgetManager.getInstance(context)
            manager.requestPinAppWidget(ComponentName(context, providerClass), null, null)
        }.getOrDefault(false)
        return if (accepted) WidgetPinResult.REQUESTED else WidgetPinResult.UNSUPPORTED_LAUNCHER
    }
}
