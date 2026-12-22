package com.wild0408.nanxinshiguang.service

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCyclingOrder
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationIds
import com.wild0408.nanxinshiguang.service.tile.SevenMaScanTileService
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 7MA 骑行中常驻实况通知管理器：
 * - 骑行开始后常驻通知栏（Android 16+ 自动请求 Promoted Ongoing 实况胶囊）；
 * - 内置实时计时器、预计费用/临停状态与「临时锁车 / 鸣笛寻车」快捷控车按钮；
 * - 还车结束或退出登录后自动取消。
 */
object SevenMaRideNotificationHelper {

    private val START_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun syncFromOverview(context: Context, overview: SevenMaOverviewState) {
        val authority = overview.authority
        val order = authority?.order
        if (authority?.isRiding == true && order != null) {
            showOrUpdate(context, order)
        } else {
            cancel(context)
        }
    }

    fun showOrUpdate(context: Context, order: SevenMaCyclingOrder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService<NotificationManager>() ?: return
        NotificationChannels.ensureSevenMaRidingChannel(context, nm)

        val isTempLocked = order.temporaryLock == 1
        val startEpochMs = parseStartEpochMillis(order.carStartTime)
            ?: parseStartEpochMillis(order.createdAt)
            ?: System.currentTimeMillis()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("extra_destination", SevenMaScanTileService.DESTINATION_SEVENMA)
        }
        val openPi = PendingIntent.getActivity(
            context,
            NotificationIds.PI_SEVENMA_CONTENT,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val tempLockIntent = Intent(context, SevenMaRideActionReceiver::class.java).apply {
            action = SevenMaRideActionReceiver.ACTION_TEMP_LOCK
            putExtra(SevenMaRideActionReceiver.EXTRA_IS_TEMP_LOCKED, isTempLocked)
        }
        val tempLockPi = PendingIntent.getBroadcast(
            context,
            NotificationIds.PI_SEVENMA_TEMP_LOCK,
            tempLockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val ringIntent = Intent(context, SevenMaRideActionReceiver::class.java).apply {
            action = SevenMaRideActionReceiver.ACTION_RING_CAR
            putExtra(SevenMaRideActionReceiver.EXTRA_CAR_NUMBER, order.carNumber)
        }
        val ringPi = PendingIntent.getBroadcast(
            context,
            NotificationIds.PI_SEVENMA_RING,
            ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = context.getString(
            if (isTempLocked) R.string.sevenma_live_notif_title_locked
            else R.string.sevenma_live_notif_title_riding,
            order.carNumber.ifBlank { "7MA" },
        )
        val amountText = order.estimatedCost.trim()
            .takeIf { it.isNotBlank() && it != "0" && it != "0.00" }
            ?: order.orderAmount.trim().takeIf { it.isNotBlank() && it != "0" && it != "0.00" }
        val summary = buildList {
            add(
                context.getString(
                    if (isTempLocked) R.string.sevenma_live_notif_status_locked
                    else R.string.sevenma_live_notif_status_riding,
                ),
            )
            amountText?.let { add("¥$it") }
            order.electricity.trim().takeIf { it.isNotBlank() }?.let {
                val pct = if (it.endsWith("%")) it else "$it%"
                add(context.getString(R.string.sevenma_riding_battery_compact, pct))
            }
        }.joinToString(" · ")

        val isContainer = RomDetector.current().isContainerEnvironment
        val builder = NotificationCompat.Builder(context, NotificationChannels.SEVENMA_RIDING)
            .setSmallIcon(R.drawable.pedal_bike_24px)
            .setContentTitle(title)
            .setContentText(summary)
            .setColor(NotificationChannels.NEXIO_PRIMARY_COLOR)
            .setOngoing(!isContainer)
            .setAutoCancel(isContainer)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(startEpochMs)
            .setUsesChronometer(!isContainer)
            .setCategory(
                if (isContainer) NotificationCompat.CATEGORY_REMINDER
                else NotificationCompat.CATEGORY_TRANSPORT,
            )
            .setPriority(
                if (isContainer) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_LOW,
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .addAction(
                R.drawable.pedal_bike_24px,
                context.getString(
                    if (isTempLocked) R.string.sevenma_action_resume_unlock
                    else R.string.sevenma_action_temp_lock,
                ),
                tempLockPi,
            )

        if (order.carNumber.isNotBlank()) {
            builder.addAction(
                R.drawable.pedal_bike_24px,
                context.getString(R.string.sevenma_action_ring_car),
                ringPi,
            )
        }

        if (Build.VERSION.SDK_INT >= 36 && !isContainer) {
            builder.setRequestPromotedOngoing(true)
            builder.setShortCriticalText(
                if (isTempLocked) {
                    context.getString(R.string.sevenma_live_notif_chip_locked)
                } else {
                    context.getString(R.string.sevenma_live_notif_chip_riding)
                },
            )
        }

        runCatching {
            nm.notify(NotificationIds.SEVENMA_RIDING_ACTIVE, builder.build())
        }
    }

    fun cancel(context: Context) {
        context.getSystemService<NotificationManager>()?.cancel(NotificationIds.SEVENMA_RIDING_ACTIVE)
    }

    internal fun parseStartEpochMillis(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val ldt = LocalDateTime.parse(trimmed, START_TIME_FORMATTER)
            ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
    }
}
