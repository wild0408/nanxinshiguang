package com.wild0408.nanxinshiguang.service.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.getSystemService
import com.wild0408.nanxinshiguang.R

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

    /** NexioUI 品牌主题强调色（NexioLightColorScheme.primary = 0xFF3482FF） */
    const val NEXIO_PRIMARY_COLOR = 0xFF3482FF.toInt()

    fun ensureAll(context: Context) {
        val manager = context.getSystemService<NotificationManager>() ?: return
        ensureCourseChannel(context, manager)
        ensureBulletinChannel(context, manager)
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
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = desc
                setShowBadge(true)
            }
            nm.createNotificationChannel(channel)
        } else if (existing.description.isNullOrBlank()) {
            existing.description = desc
            nm.createNotificationChannel(existing)
        }
    }
}
