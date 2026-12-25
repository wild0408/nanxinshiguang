package com.wild0408.nanxinshiguang.feature.settings.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeProvider
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeProvider
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeProvider

@Composable
fun SystemDiagnosticsScreen(
    onBack: () -> Unit,
    onNavigate: (Destination) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val romInfo = remember { RomDetector.current() }
    var refreshToken by remember { mutableStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshToken++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val diagnosticItems = remember(context, refreshToken) { buildDiagnosticItems(context) }

    val state = remember(romInfo, diagnosticItems) {
        val device = "${romInfo.manufacturer} ${romInfo.model} · Android SDK ${romInfo.sdkInt}"
        val live = "实时通知：${romInfo.liveNotificationFeatureName}"
        SystemDiagnosticsUiState(
            environmentTitle = romInfo.formattedLabel,
            environmentSubtitle = device,
            environmentDetails = listOf(live),
            items = diagnosticItems,
            diagnosticsText = buildString {
                appendLine(romInfo.formattedLabel)
                appendLine(device)
                appendLine(live)
                diagnosticItems.forEach { appendLine("${it.label}：${it.value}") }
            },
            detailEntryTitle = "通知详细设置",
            detailEntrySummary = "查看通知渠道、精准闹钟和后台运行状态",
            footnote = "厂商专属能力不可用时，应用会继续使用 Android 标准通知、日历和小组件能力。",
        )
    }
    SystemDiagnosticsContent(
        state = state,
        onBack = onBack,
        onOpenDetail = { onNavigate(Destination.NotificationSettings) },
    )
}

private fun buildDiagnosticItems(context: Context): List<SystemDiagnosticsItem> {
    val notificationStatus = NotificationDeliveryGuard.checkChannelDelivery(
        context,
        NotificationChannels.COURSE_REMINDER,
    )
    val exactAlarm = NotificationDeliveryGuard.canScheduleExactAlarms(context)
    val batteryOptimizationIgnored = NotificationDeliveryGuard.isIgnoringBatteryOptimizations(context)
    val calendarPermissionGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CALENDAR,
    ) == PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_CALENDAR,
    ) == PackageManager.PERMISSION_GRANTED
    val promotedAvailable = Build.VERSION.SDK_INT < 36 ||
        NotificationDeliveryGuard.canPostPromotedNotifications(context)
    val widgetCount = listOf(
        TinyNativeProvider::class.java,
        CompactNativeProvider::class.java,
        DoubleDaysNativeProvider::class.java,
    ).sumOf { provider ->
        AppWidgetManager.getInstance(context).getAppWidgetIds(
            ComponentName(context, provider),
        ).size
    }

    return listOf(
        SystemDiagnosticsItem(
            id = "channel",
            label = "课程通知渠道",
            value = notificationStatus.name,
            healthy = notificationStatus.name == "READY",
            onClick = {
                NotificationDeliveryGuard.openChannelNotificationSettings(
                    context,
                    NotificationChannels.COURSE_REMINDER,
                )
            },
        ),
        SystemDiagnosticsItem(
            id = "alarm",
            label = "精准闹钟",
            value = if (exactAlarm) "可用" else "未授权或受系统限制",
            healthy = exactAlarm,
            onClick = { NotificationDeliveryGuard.openExactAlarmSettings(context) },
        ),
        SystemDiagnosticsItem(
            id = "battery",
            label = "电池优化",
            value = if (batteryOptimizationIgnored) "不受限制" else "可能限制后台运行",
            healthy = batteryOptimizationIgnored,
            onClick = { NotificationDeliveryGuard.openBatteryOptimizationSettings(context) },
        ),
        SystemDiagnosticsItem(
            id = "calendar",
            label = "系统日历权限",
            value = if (calendarPermissionGranted) "读写权限已授予" else "未授予读写权限",
            healthy = calendarPermissionGranted,
            onClick = { NotificationDeliveryGuard.openOemPermissionSettings(context) },
        ),
        SystemDiagnosticsItem(
            id = "promoted",
            label = "Promoted 实况通知",
            value = when {
                Build.VERSION.SDK_INT < 36 -> "当前系统版本不支持"
                promotedAvailable -> "可用"
                else -> "未开启"
            },
            healthy = promotedAvailable,
            onClick = if (Build.VERSION.SDK_INT >= 36) {
                { NotificationDeliveryGuard.openPromotedNotificationSettings(context) }
            } else null,
        ),
        SystemDiagnosticsItem(
            id = "widgets",
            label = "桌面课表小组件",
            value = if (widgetCount > 0) "已添加 $widgetCount 个" else "尚未添加",
            healthy = widgetCount > 0,
        ),
    )
}
