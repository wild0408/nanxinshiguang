package com.wild0408.nanxinshiguang.service.notification

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.wild0408.nanxinshiguang.core.platform.oem.OemSettingsNavigator
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.RomInfo
import com.wild0408.nanxinshiguang.core.platform.oem.SettingsLaunchTarget

/**
 * 通知投递前置检查结果。
 */
enum class NotificationDeliveryStatus {
    /** 允许投递 */
    READY,

    /** Android 13+ 缺少 POST_NOTIFICATIONS 运行时权限 */
    MISSING_PERMISSION,

    /** 用户在系统设置中关闭了整个应用的通知总开关 */
    APP_NOTIFICATIONS_DISABLED,

    /** 用户在系统设置中关闭了对应通知渠道 */
    CHANNEL_DISABLED,
}

/**
 * 通知权限、渠道可用性、实况通知能力与系统设置跳转的统一守卫。
 */
object NotificationDeliveryGuard {

    fun hasPostNotificationsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService<AlarmManager>()?.canScheduleExactAlarms() == true
    }

    fun hasDndPolicyAccess(context: Context): Boolean {
        return context.getSystemService<NotificationManager>()?.isNotificationPolicyAccessGranted == true
    }

    /**
     * 检测本应用是否已被加入系统电池优化白名单（后台无限制）。
     * 该读取接口不需要声明任何权限。
     */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService<PowerManager>() ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
    }

    /**
     * Android 16+（SDK 36+）检查系统是否允许本应用发布 Promoted Live Update（实况通知）。
     */
    fun canPostPromotedNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        val nm = context.getSystemService<NotificationManager>() ?: return false
        return runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
    }

    /**
     * 综合检查某通知渠道当前是否具备实际投递条件。
     */
    fun checkChannelDelivery(context: Context, channelId: String): NotificationDeliveryStatus {
        if (!hasPostNotificationsPermission(context)) {
            return NotificationDeliveryStatus.MISSING_PERMISSION
        }
        val nm = context.getSystemService<NotificationManager>()
            ?: return NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED
        if (!nm.areNotificationsEnabled()) {
            return NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED
        }
        val channel = nm.getNotificationChannel(channelId)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
            return NotificationDeliveryStatus.CHANNEL_DISABLED
        }
        return NotificationDeliveryStatus.READY
    }

    /**
     * 是否应向用户展示权限解释（用于在拒绝后判断是否为“永久拒绝”）。
     */
    fun shouldShowNotificationRationale(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val activity = context.findActivity() ?: return false
        return ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.POST_NOTIFICATIONS,
        )
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            openAppDetailsSettings(context)
        }
    }

    fun openChannelNotificationSettings(context: Context, channelId: String) {
        NotificationChannels.ensureAll(context)
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            openAppNotificationSettings(context)
        }
    }

    /**
     * 检测课程提醒渠道是否被厂商系统降级为低重要度或关闭（例如折叠到「不重要通知」）。
     */
    fun isCourseChannelDemoted(context: Context): Boolean {
        val nm = context.getSystemService<NotificationManager>() ?: return false
        val channel = nm.getNotificationChannel(NotificationChannels.COURSE_REMINDER) ?: return false
        return channel.importance in NotificationManager.IMPORTANCE_MIN..NotificationManager.IMPORTANCE_LOW
    }

    /**
     * 获取当前设备的 ROM 识别信息。
     */
    fun currentRom(): RomInfo = RomDetector.current()

    /**
     * Android 16+ 优先直达实况/实时通知权限页，不支持时无缝回退至应用通知设置页。
     */
    fun openPromotedNotificationSettings(context: Context): SettingsLaunchTarget {
        return OemSettingsNavigator.openPromotedNotificationSettings(context)
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .setData(Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            OemSettingsNavigator.openAppDetailsSettings(context)
        }
    }

    fun openDndSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            OemSettingsNavigator.openAppDetailsSettings(context)
        }
    }

    /**
     * 按当前识别的厂商系统（HyperOS / ColorOS / OriginOS / HarmonyOS / MagicOS / AOSP）
     * 优先直达对应后台省电白名单页，失败依次回退标准系统电池优化页与应用详情页。
     */
    fun openBatteryOptimizationSettings(context: Context): SettingsLaunchTarget {
        return OemSettingsNavigator.openBatteryOptimizationSettings(context)
    }

    /**
     * 引导前往国产系统自启动管理页（用于保证重启后恢复闹钟与后台公告巡检），
     * 不支持的机型自动回退至系统应用详情页。
     */
    fun openAutoStartSettings(context: Context): SettingsLaunchTarget {
        return OemSettingsNavigator.openAutoStartSettings(context)
    }

    /**
     * 引导前往厂商应用权限详情页（如小米锁屏显示 / 后台弹出、vivo 悬浮与锁屏通知）。
     */
    fun openOemPermissionSettings(context: Context): SettingsLaunchTarget {
        return OemSettingsNavigator.openOemAppPermissionSettings(context)
    }

    private fun openAppDetailsSettings(context: Context) {
        OemSettingsNavigator.openAppDetailsSettings(context)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
