package com.wild0408.nanxinshiguang.feature.settings.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeProvider
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeProvider
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeProvider

private data class DiagnosticItem(
    val label: String,
    val value: String,
    val healthy: Boolean,
    val onClick: (() -> Unit)? = null,
)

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

    DocumentPageScaffold(
        title = "系统适配诊断",
        onBack = onBack,
    ) { paddingValues, scrollBehavior, _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "environment") {
                SmallTitle(text = "设备环境")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        NexioText(
                            text = romInfo.formattedLabel,
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = "${romInfo.manufacturer} ${romInfo.model} · Android SDK ${romInfo.sdkInt}",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = "实时通知：${romInfo.liveNotificationFeatureName}",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            item(key = "capabilities") {
                SmallTitle(text = "能力状态")
                Card(modifier = Modifier.fillMaxWidth()) {
                    diagnosticItems.forEach { item ->
                        if (item.onClick != null) {
                            ArrowPreference(
                                title = item.label,
                                summary = item.value,
                                onClick = item.onClick,
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                NexioText(
                                    text = item.label,
                                    style = NexioTheme.textStyles.body2,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = item.value,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = statusColor(item.healthy),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "details") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "通知详细设置",
                        summary = "查看通知渠道、精准闹钟和后台运行状态",
                        onClick = { onNavigate(Destination.NotificationSettings) },
                    )
                }
                NexioText(
                    text = "厂商专属能力不可用时，应用会继续使用 Android 标准通知、日历和小组件能力。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun statusColor(healthy: Boolean) = if (healthy) {
    NexioTheme.colorScheme.primary
} else {
    NexioTheme.colorScheme.error
}

private fun buildDiagnosticItems(context: Context): List<DiagnosticItem> {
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
        DiagnosticItem(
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
        DiagnosticItem(
            label = "精准闹钟",
            value = if (exactAlarm) "可用" else "未授权或受系统限制",
            healthy = exactAlarm,
            onClick = { NotificationDeliveryGuard.openExactAlarmSettings(context) },
        ),
        DiagnosticItem(
            label = "电池优化",
            value = if (batteryOptimizationIgnored) "不受限制" else "可能限制后台运行",
            healthy = batteryOptimizationIgnored,
            onClick = { NotificationDeliveryGuard.openBatteryOptimizationSettings(context) },
        ),
        DiagnosticItem(
            label = "系统日历权限",
            value = if (calendarPermissionGranted) "读写权限已授予" else "未授予读写权限",
            healthy = calendarPermissionGranted,
            onClick = { NotificationDeliveryGuard.openOemPermissionSettings(context) },
        ),
        DiagnosticItem(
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
        DiagnosticItem(
            label = "桌面课表小组件",
            value = if (widgetCount > 0) "已添加 $widgetCount 个" else "尚未添加",
            healthy = widgetCount > 0,
        ),
    )
}
