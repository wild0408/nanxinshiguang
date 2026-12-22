package com.wild0408.nanxinshiguang.service.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.getSystemService
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector

/**
 * 全应用通知渠道统一注册器。
 *
 * 在 `Application.onCreate()` 阶段预创建所有渠道，确保用户未触发过推送前
 * 也能在系统通知设置中看到并自定义各渠道（提示音、横幅、重要程度）。
 */
object NotificationChannels {
    /** 课程提醒渠道（保留旧 ID，兼容已安装用户的系统渠道配置） */
    const val COURSE_REMINDER = "course_notification_channel"

    /** 校园公告订阅渠道（保留旧 ID） */
    const val BULLETIN_SUBSCRIPTION = "bulletin_subscription_channel"

    /** 7MA 骑行中实时状态与控车渠道 */
    const val SEVENMA_RIDING = "sevenma_riding_live_channel"

    /** NexioUI 品牌主题强调色（NexioLightColorScheme.primary = 0xFF3482FF） */
    const val NEXIO_PRIMARY_COLOR = 0xFF3482FF.toInt()

    fun ensureAll(context: Context) {
        val manager = context.getSystemService<NotificationManager>() ?: return
        ensureCourseChannel(context, manager)
        ensureBulletinChannel(context, manager)
        ensureSevenMaRidingChannel(context, manager)
    }

    fun ensureCourseChannel(
        context: Context,
        manager: NotificationManager? = context.getSystemService(),
    ) {
        val nm = manager ?: return
        val name = context.getString(R.string.item_course_reminder)
        val desc = context.getString(R.string.notification_channel_course_desc)
        val existing = nm.getNotificationChannel(COURSE_REMINDER)
        if (existing == null) {
            val channel = NotificationChannel(
                COURSE_REMINDER,
                name,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = desc
                setShowBadge(true)
                enableVibration(true)
                enableLights(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        } else if (existing.description.isNullOrBlank()) {
            existing.description = desc
            nm.createNotificationChannel(existing)
        }
    }

    fun ensureBulletinChannel(
        context: Context,
        manager: NotificationManager? = context.getSystemService(),
    ) {
        val nm = manager ?: return
        val name = context.getString(R.string.notification_channel_bulletin_name)
        val desc = context.getString(R.string.notification_channel_bulletin_desc)
        val existing = nm.getNotificationChannel(BULLETIN_SUBSCRIPTION)
        if (existing == null) {
            val channel = NotificationChannel(
                BULLETIN_SUBSCRIPTION,
                name,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = desc
                setShowBadge(true)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        } else if (existing.description.isNullOrBlank()) {
            existing.description = desc
            nm.createNotificationChannel(existing)
        }
    }

    fun ensureSevenMaRidingChannel(
        context: Context,
        manager: NotificationManager? = context.getSystemService(),
    ) {
        val nm = manager ?: return
        val name = context.getString(R.string.notification_channel_sevenma_name)
        val desc = context.getString(R.string.notification_channel_sevenma_desc)
        val existing = nm.getNotificationChannel(SEVENMA_RIDING)
        if (existing == null) {
            val importance = if (RomDetector.current().isContainerEnvironment) {
                NotificationManager.IMPORTANCE_HIGH
            } else {
                NotificationManager.IMPORTANCE_LOW
            }
            val channel = NotificationChannel(
                SEVENMA_RIDING,
                name,
                importance,
            ).apply {
                description = desc
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        } else if (existing.description.isNullOrBlank()) {
            existing.description = desc
            nm.createNotificationChannel(existing)
        }
    }
}
