package com.wild0408.nanxinshiguang.service.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler

/**
 * 校园公告订阅通知统一渲染器。
 *
 * - 统一采用 NexioUI 主色 `#3482FF` 与独立渠道 `bulletin_subscription_channel`；
 * - 单条新公告：使用 `BigTextStyle` 展示标题、发布单位与发布日期，点击直达公告详情；
 * - 多条新公告（≥ 2 条）：使用 `InboxStyle` 逐行展示最多 5 条标题，点击直达“我的订阅”列表；
 * - 发送前统一经由 `NotificationDeliveryGuard` 检查权限与渠道状态。
 */
object BulletinNotificationRenderer {

    private const val TAG = "BulletinNotifRenderer"
    private const val MAX_INBOX_LINES = 5

    /**
     * 发送新公告提醒，返回实际投递状态。
     */
    fun showNewBulletins(
        context: Context,
        newItems: List<BulletinItem>,
    ): NotificationDeliveryStatus {
        if (newItems.isEmpty()) return NotificationDeliveryStatus.READY

        NotificationChannels.ensureBulletinChannel(context)
        val status = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.BULLETIN_SUBSCRIPTION,
        )
        if (status != NotificationDeliveryStatus.READY) {
            AppLog.w(TAG, "公告通知投递被拦截: status=$status, count=${newItems.size}")
            return status
        }

        val manager = context.getSystemService<NotificationManager>()
            ?: return NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED

        val first = newItems.first()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (newItems.size == 1) {
                putExtra(BulletinNotificationScheduler.EXTRA_DESTINATION, BulletinNotificationScheduler.DESTINATION_BULLETIN_DETAIL)
                putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_ID, first.id)
                putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_URL, first.url)
                putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_TITLE, first.title)
                putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_PUBLISHER, first.publisher)
                putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_DATE, first.publishDate)
                putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_CATEGORY, first.categoryLabel)
            } else {
                putExtra(BulletinNotificationScheduler.EXTRA_DESTINATION, BulletinNotificationScheduler.DESTINATION_BULLETIN)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NotificationIds.PI_BULLETIN_CONTENT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, NotificationChannels.BULLETIN_SUBSCRIPTION)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(NotificationChannels.NEXIO_PRIMARY_COLOR)
            .setColorized(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            // 使用 MESSAGE 而非 RECOMMENDATION，避免被鸿蒙卓易通等容器按营销/推荐消息拦截
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (newItems.size == 1) {
            val catPrefix = first.categoryLabel.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
            val title = "${catPrefix}新校园公告"
            val meta = listOf(first.publisher, first.publishDate)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            val expandedText = if (meta.isNotBlank()) "${first.title}\n$meta" else first.title

            builder
                .setContentTitle(title)
                .setContentText(first.title)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(title)
                        .bigText(expandedText),
                )
        } else {
            val title = "收到 ${newItems.size} 条新订阅公告"
            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle(title)
            newItems.take(MAX_INBOX_LINES).forEach { item ->
                val catTag = item.categoryLabel.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
                inbox.addLine("$catTag${item.title}")
            }
            val overflow = newItems.size - MAX_INBOX_LINES
            inbox.setSummaryText(
                if (overflow > 0) "还有 $overflow 条，点击查看订阅列表"
                else "点击查看我的订阅公告",
            )

            builder
                .setContentTitle(title)
                .setContentText(first.title)
                .setNumber(newItems.size)
                .setStyle(inbox)
        }

        val notification = builder
            .setNumber(newItems.size)
            .build()
        com.wild0408.nanxinshiguang.core.platform.oem.OemLauncherBadgeManager.applyToNotification(
            notification = notification,
            count = newItems.size,
        )
        manager.notify(NotificationIds.BULLETIN_SUMMARY, notification)
        com.wild0408.nanxinshiguang.core.platform.oem.OemLauncherBadgeManager.updateBadgeCount(
            context = context,
            count = newItems.size,
        )
        return NotificationDeliveryStatus.READY
    }

    /**
     * 发送一条本地测试公告通知，用于验证公告渠道、样式及点击跳转“我的订阅”链路。
     */
    fun showTestNotification(context: Context): NotificationDeliveryStatus {
        val sampleItems = listOf(
            BulletinItem(
                id = "test-bulletin-1",
                title = "关于 2026-2027 学年秋季学期选课及教学安排的通知（测试）",
                url = "https://bulletin.nuist.edu.cn/",
                publishDate = "今日",
                publisher = "教务处",
                categoryId = "jwc",
                categoryLabel = "教务信息",
            ),
            BulletinItem(
                id = "test-bulletin-2",
                title = "关于开展本科生奖学金评定工作的通知（测试）",
                url = "https://bulletin.nuist.edu.cn/",
                publishDate = "今日",
                publisher = "学生工作处",
                categoryId = "xsc",
                categoryLabel = "学生工作",
            ),
        )
        return showNewBulletins(context, sampleItems)
    }
}
