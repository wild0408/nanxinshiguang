package com.wild0408.nanxinshiguang.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.bulletin.BulletinItem
import com.wild0408.nanxinshiguang.data.bulletin.BulletinRepository
import com.wild0408.nanxinshiguang.data.bulletin.BulletinSubscriptionConfig
import org.koin.android.annotation.KoinWorker
import java.util.concurrent.TimeUnit

object BulletinNotificationScheduler {
    const val WORK_NAME = "bulletin_subscription_check"
    const val CHANNEL_ID = "bulletin_subscription_channel"
    const val EXTRA_DESTINATION = "extra_destination"
    const val DESTINATION_BULLETIN = "bulletin"
    const val DESTINATION_BULLETIN_DETAIL = "bulletin_detail"
    const val EXTRA_BULLETIN_URL = "extra_bulletin_url"
    const val EXTRA_BULLETIN_TITLE = "extra_bulletin_title"
    const val EXTRA_BULLETIN_PUBLISHER = "extra_bulletin_publisher"
    const val EXTRA_BULLETIN_DATE = "extra_bulletin_date"
    const val EXTRA_BULLETIN_CATEGORY = "extra_bulletin_category"
    const val EXTRA_BULLETIN_ID = "extra_bulletin_id"
    private const val NOTIFICATION_ID = 61024

    fun syncSchedule(context: Context, config: BulletinSubscriptionConfig) {
        val workManager = WorkManager.getInstance(context)
        if (!config.notifyEnabled || !config.hasRules) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val intervalMinutes = config.checkIntervalMinutes.coerceAtLeast(30).toLong()
        val request = PeriodicWorkRequestBuilder<BulletinSubscriptionWorker>(
            intervalMinutes,
            TimeUnit.MINUTES,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    internal fun showNewBulletinNotification(
        context: Context,
        newItems: List<BulletinItem>,
    ): Boolean {
        if (newItems.isEmpty()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
        ) {
            return false
        }

        val first = newItems.first()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (newItems.size == 1) {
                putExtra(EXTRA_DESTINATION, DESTINATION_BULLETIN_DETAIL)
                putExtra(EXTRA_BULLETIN_ID, first.id)
                putExtra(EXTRA_BULLETIN_URL, first.url)
                putExtra(EXTRA_BULLETIN_TITLE, first.title)
                putExtra(EXTRA_BULLETIN_PUBLISHER, first.publisher)
                putExtra(EXTRA_BULLETIN_DATE, first.publishDate)
                putExtra(EXTRA_BULLETIN_CATEGORY, first.categoryLabel)
            } else {
                putExtra(EXTRA_DESTINATION, DESTINATION_BULLETIN)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (newItems.size == 1) {
            val cat = first.categoryLabel.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
            "${cat}新校园公告"
        } else {
            "收到 ${newItems.size} 条新订阅公告"
        }

        val contentText = if (newItems.size == 1) {
            first.title
        } else {
            newItems.take(3).joinToString("；") { it.title }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
        return true
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "信息公告订阅提醒",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "当订阅的分类或关键词有新校园公告时发送提醒"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}

/**
 * 信息公告订阅后台定时巡检 Worker。
 */
@KoinWorker
class BulletinSubscriptionWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val repository: BulletinRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val config = repository.subscription.value
        if (!config.notifyEnabled || !config.hasRules) {
            return Result.success()
        }
        return runCatching {
            val matched = repository.fetchSubscribedFeed()
            val alreadyNotified = repository.getNotifiedIds()
            val alreadyRead = repository.readIds.value
            val freshItems = matched.filter { it.id !in alreadyNotified && it.id !in alreadyRead }
            if (freshItems.isNotEmpty()) {
                val delivered = BulletinNotificationScheduler.showNewBulletinNotification(
                    context = applicationContext,
                    newItems = freshItems,
                )
                if (delivered) {
                    repository.recordNotifiedIds(freshItems.map { it.id })
                }
            }
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
