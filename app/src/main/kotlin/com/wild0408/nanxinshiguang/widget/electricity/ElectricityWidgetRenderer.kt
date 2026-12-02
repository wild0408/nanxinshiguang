package com.wild0408.nanxinshiguang.widget.electricity

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

object ElectricityWidgetRenderer {

    const val ACTION_REFRESH_ELECTRICITY = "com.wild0408.nanxinshiguang.ACTION_REFRESH_ELECTRICITY_WIDGET"
    const val EXTRA_DESTINATION = "extra_destination"
    const val DESTINATION_ELECTRICITY = "electricity_center"

    // 与 App 内 ElectricityCenterScreen 保持完全一致的告警阈值
    private const val THRESHOLD_NORMAL = 25.0
    private const val THRESHOLD_WARNING = 10.0

    private enum class HealthLevel { NORMAL, WARNING, DANGER, NEUTRAL }

    private data class StatusInfo(
        val text: String,
        @ColorRes val colorRes: Int,
        @DrawableRes val pillBgRes: Int,
        val level: HealthLevel,
    )

    /**
     * 渲染精简版 (2x2) 电费小组件
     */
    fun renderCompact(context: Context, snapshot: ElectricityWidgetSnapshot): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_electricity_compact)

        rv.setOnClickPendingIntent(R.id.widget_root, createLaunchPendingIntent(context, requestCode = 100))
        rv.setOnClickPendingIntent(
            R.id.btn_refresh,
            createRefreshPendingIntent(context, ElectricityWidgetProvider.Compact::class.java, requestCode = 102),
        )

        if (!snapshot.isConfigured) {
            rv.setViewVisibility(R.id.container_balance, View.GONE)
            rv.setViewVisibility(R.id.container_unconfigured, View.VISIBLE)
            rv.setTextViewText(R.id.tv_unconfigured_tip, context.getString(R.string.widget_electricity_unconfigured))
            rv.setTextViewText(R.id.tv_room_name, context.getString(R.string.widget_electricity_title))
            return rv
        }

        rv.setViewVisibility(R.id.container_unconfigured, View.GONE)
        rv.setViewVisibility(R.id.container_balance, View.VISIBLE)

        val roomDisplay = snapshot.roomName.ifBlank { context.getString(R.string.widget_electricity_title) }
        rv.setTextViewText(R.id.tv_room_name, roomDisplay)
        rv.setTextViewText(R.id.tv_updated_time, formatRelativeTime(context, snapshot.lastUpdated))

        val balance = snapshot.balance
        if (balance != null) {
            rv.setTextViewText(R.id.tv_balance, String.format("%.2f", balance))
            val statusInfo = getStatusInfo(context, snapshot, balance)
            applyStatusPill(context, rv, statusInfo)

            val changeText = formatYesterdayChange(context, balance, snapshot.yesterdayBalance)
            if (changeText != null) {
                rv.setTextViewText(R.id.tv_yesterday_change, changeText)
                rv.setViewVisibility(R.id.tv_yesterday_change, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.tv_yesterday_change, View.GONE)
            }
        } else {
            rv.setTextViewText(R.id.tv_balance, "--")
            applyStatusPill(context, rv, buildErrorStatus(context, snapshot))
            rv.setViewVisibility(R.id.tv_yesterday_change, View.GONE)
        }

        return rv
    }

    /**
     * 渲染详细版 (4x2) 电费小组件
     */
    fun renderDetailed(context: Context, snapshot: ElectricityWidgetSnapshot): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_electricity_detailed)

        rv.setOnClickPendingIntent(R.id.widget_root, createLaunchPendingIntent(context, requestCode = 103))
        rv.setOnClickPendingIntent(
            R.id.btn_refresh,
            createRefreshPendingIntent(context, ElectricityWidgetProvider.Detailed::class.java, requestCode = 101),
        )

        if (!snapshot.isConfigured) {
            rv.setViewVisibility(R.id.container_balance, View.GONE)
            rv.setViewVisibility(R.id.container_unconfigured, View.VISIBLE)
            rv.setTextViewText(R.id.tv_unconfigured_tip, context.getString(R.string.widget_electricity_unconfigured))
            rv.setTextViewText(R.id.tv_room_name, context.getString(R.string.widget_electricity_title))
            rv.setTextViewText(R.id.tv_updated_time, "")
            return rv
        }

        rv.setViewVisibility(R.id.container_unconfigured, View.GONE)
        rv.setViewVisibility(R.id.container_balance, View.VISIBLE)

        val roomDisplay = snapshot.roomName.ifBlank { context.getString(R.string.widget_electricity_title) }
        rv.setTextViewText(R.id.tv_room_name, roomDisplay)

        val updatedStr = formatRelativeTime(context, snapshot.lastUpdated)
        rv.setTextViewText(
            R.id.tv_updated_time,
            if (updatedStr.isNotBlank()) context.getString(R.string.widget_electricity_updated_format, updatedStr) else "",
        )

        val balance = snapshot.balance
        if (balance != null) {
            rv.setTextViewText(R.id.tv_balance, String.format("%.2f", balance))
            val statusInfo = getStatusInfo(context, snapshot, balance)
            applyStatusPill(context, rv, statusInfo)

            val percent = balance.coerceIn(0.0, 100.0).roundToInt()
            rv.setTextViewText(R.id.tv_health_percent, "$percent%")
            WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_health_percent, statusInfo.colorRes)
            applyHealthProgress(rv, percent, statusInfo.level)

            val changeText = formatYesterdayChange(context, balance, snapshot.yesterdayBalance)
            if (changeText != null) {
                rv.setTextViewText(R.id.tv_yesterday_change, changeText)
                rv.setViewVisibility(R.id.tv_yesterday_change, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.tv_yesterday_change, View.GONE)
            }

            val days = snapshot.estimatedDaysLeft
            if (days != null) {
                rv.setTextViewText(
                    R.id.tv_estimated_days,
                    context.getString(R.string.widget_electricity_estimated_days_format, days),
                )
                rv.setViewVisibility(R.id.tv_estimated_days, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.tv_estimated_days, View.GONE)
            }
        } else {
            rv.setTextViewText(R.id.tv_balance, "--")
            val errorStatus = buildErrorStatus(context, snapshot)
            applyStatusPill(context, rv, errorStatus)
            rv.setTextViewText(R.id.tv_health_percent, "--")
            WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_health_percent, R.color.widget_text_hint)
            applyHealthProgress(rv, 0, HealthLevel.NORMAL)
            rv.setViewVisibility(R.id.tv_yesterday_change, View.GONE)
            rv.setViewVisibility(R.id.tv_estimated_days, View.GONE)
        }

        return rv
    }

    private fun applyStatusPill(context: Context, rv: RemoteViews, info: StatusInfo) {
        rv.setInt(R.id.pill_status, "setBackgroundResource", info.pillBgRes)
        rv.setTextViewText(R.id.tv_status_tag, info.text)
        WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_status_tag, info.colorRes)
        WidgetCourseHelper.setRemoteImageTintRes(context, rv, R.id.iv_status_dot, info.colorRes)
    }

    private fun applyHealthProgress(rv: RemoteViews, progress: Int, level: HealthLevel) {
        val showNormal = level == HealthLevel.NORMAL || level == HealthLevel.NEUTRAL
        val showWarning = level == HealthLevel.WARNING
        val showDanger = level == HealthLevel.DANGER

        rv.setViewVisibility(R.id.pb_health_normal, if (showNormal) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.pb_health_warning, if (showWarning) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.pb_health_danger, if (showDanger) View.VISIBLE else View.GONE)

        val activeId = when {
            showWarning -> R.id.pb_health_warning
            showDanger -> R.id.pb_health_danger
            else -> R.id.pb_health_normal
        }
        rv.setProgressBar(activeId, 100, progress.coerceIn(0, 100), false)
    }

    private fun getStatusInfo(
        context: Context,
        snapshot: ElectricityWidgetSnapshot,
        balance: Double,
    ): StatusInfo {
        if (snapshot.isTokenExpired) {
            return StatusInfo(
                text = context.getString(R.string.widget_electricity_token_expired),
                colorRes = R.color.widget_status_warn,
                pillBgRes = R.drawable.widget_status_pill_warning,
                level = HealthLevel.WARNING,
            )
        }
        return when {
            balance >= THRESHOLD_NORMAL -> StatusInfo(
                text = context.getString(R.string.widget_electricity_normal),
                colorRes = R.color.widget_status_ok,
                pillBgRes = R.drawable.widget_status_pill_normal,
                level = HealthLevel.NORMAL,
            )
            balance >= THRESHOLD_WARNING -> StatusInfo(
                text = context.getString(R.string.widget_electricity_warning),
                colorRes = R.color.widget_status_warn,
                pillBgRes = R.drawable.widget_status_pill_warning,
                level = HealthLevel.WARNING,
            )
            else -> StatusInfo(
                text = context.getString(R.string.widget_electricity_danger),
                colorRes = R.color.widget_status_danger,
                pillBgRes = R.drawable.widget_status_pill_danger,
                level = HealthLevel.DANGER,
            )
        }
    }

    private fun buildErrorStatus(
        context: Context,
        snapshot: ElectricityWidgetSnapshot,
    ): StatusInfo {
        if (snapshot.isTokenExpired) {
            return StatusInfo(
                text = context.getString(R.string.widget_electricity_token_expired),
                colorRes = R.color.widget_status_warn,
                pillBgRes = R.drawable.widget_status_pill_warning,
                level = HealthLevel.WARNING,
            )
        }
        return StatusInfo(
            text = context.getString(R.string.widget_electricity_error_short),
            colorRes = R.color.widget_text_secondary,
            pillBgRes = R.drawable.widget_pill_neutral,
            level = HealthLevel.NEUTRAL,
        )
    }

    private fun formatYesterdayChange(
        context: Context,
        balance: Double,
        yesterdayBalance: Double?,
    ): String? {
        if (yesterdayBalance == null) return null
        val diff = balance - yesterdayBalance
        return if (abs(diff) < 0.01) {
            "较昨日持平"
        } else {
            val sign = if (diff > 0) "+" else ""
            context.getString(R.string.widget_electricity_change_format, String.format("%s%.2f", sign, diff))
        }
    }

    private fun createLaunchPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DESTINATION, DESTINATION_ELECTRICITY)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createRefreshPendingIntent(
        context: Context,
        providerClass: Class<*>,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, providerClass).apply {
            action = ACTION_REFRESH_ELECTRICITY
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun formatRelativeTime(context: Context, timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return ""
        val now = System.currentTimeMillis()
        val diffSeconds = ((now - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSeconds < 60L -> context.getString(R.string.widget_electricity_updated_just_now)
            diffSeconds < 3600L -> "${diffSeconds / 60L}m前"
            diffSeconds < 86400L -> "${diffSeconds / 3600L}h前"
            else -> {
                val instant = Instant.ofEpochMilli(timestampMs)
                instant.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
            }
        }
    }
}
