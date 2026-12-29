package com.wild0408.nanxinshiguang.service.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityForecast
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetRenderer
import java.util.Locale

private const val TAG = "BalanceAlertNotifier"
private const val NOTIFICATION_ID_ELECTRICITY_LOW = 9101

/**
 * 宿舍电费低电量本地提醒通知器：点击通知直达电费详情页。
 */
object BalanceAlertNotifier {

    fun notifyLowElectricity(
        context: Context,
        roomLabel: String,
        forecast: ElectricityForecast,
    ) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        NotificationChannels.ensureBulletinChannel(context)

        val balanceStr = String.format(Locale.US, "%.1f", forecast.currentBalanceKwh)
        val daysSuffix = forecast.estimatedDaysRounded?.let { days ->
            if (days <= 0) "，预计今日耗尽" else "，预计还能用约 $days 天"
        }.orEmpty()
        val roomPrefix = if (roomLabel.isNotBlank()) "$roomLabel " else ""
        val content = "${roomPrefix}当前剩余 $balanceStr 度$daysSuffix，点击前往查看"

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("extra_destination", ElectricityWidgetRenderer.DESTINATION_ELECTRICITY)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_ELECTRICITY_LOW,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.BULLETIN_SUBSCRIPTION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("宿舍电量偏低提醒")
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_ELECTRICITY_LOW, notification)
        }.onFailure { err ->
            AppLog.w(TAG, "Failed to post electricity low-balance notification: ${err.message}")
        }
    }
}
