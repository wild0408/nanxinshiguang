package com.wild0408.nanxinshiguang.feature.onboarding.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.SettingsLaunchTarget
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryStatus
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable

/**
 * 阶段 2 · 核心权限就绪页。
 *
 * 紧接门户登录之后：若后台已拉回姓名则自动温情问候；
 * 所有权限均遵循“透明说明、按需即点即开、绝不阻断流程”的克制准则。
 */
@Composable
fun OnboardingPermissionStage(
    userName: String?,
    onEnableReminder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val romInfo = remember { RomDetector.current() }

    var notifGranted by remember { mutableStateOf(false) }
    var exactAlarmGranted by remember { mutableStateOf(false) }
    var promotedGranted by remember { mutableStateOf(false) }
    var batteryIgnored by remember { mutableStateOf(false) }
    var rationaleBeforeRequest by remember { mutableStateOf(false) }

    fun refreshAll() {
        notifGranted = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.COURSE_REMINDER,
        ) == NotificationDeliveryStatus.READY
        exactAlarmGranted = NotificationDeliveryGuard.canScheduleExactAlarms(context)
        promotedGranted = NotificationDeliveryGuard.canPostPromotedNotifications(context)
        batteryIgnored = NotificationDeliveryGuard.isIgnoringBatteryOptimizations(context)
    }

    DisposableEffect(lifecycleOwner) {
        refreshAll()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshAll()
        if (granted) {
            onEnableReminder()
            ToastManager.show("已开启上课提醒与校园公告推送")
        } else {
            val permanentlyDenied = !rationaleBeforeRequest &&
                !NotificationDeliveryGuard.shouldShowNotificationRationale(context)
            if (permanentlyDenied) {
                NotificationDeliveryGuard.openAppNotificationSettings(context)
            }
        }
    }

    fun requestNotification() {
        val status = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.COURSE_REMINDER,
        )
        when (status) {
            NotificationDeliveryStatus.READY -> onEnableReminder()
            NotificationDeliveryStatus.MISSING_PERMISSION -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    rationaleBeforeRequest = NotificationDeliveryGuard.shouldShowNotificationRationale(context)
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED -> {
                NotificationDeliveryGuard.openAppNotificationSettings(context)
            }
            NotificationDeliveryStatus.CHANNEL_DISABLED -> {
                NotificationDeliveryGuard.openChannelNotificationSettings(
                    context,
                    NotificationChannels.COURSE_REMINDER,
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .overScrollVertical()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        NexioText(
            text = if (!userName.isNullOrBlank()) "你好，$userName" else "让提醒恰到好处",
            style = NexioTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
            color = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 40, offsetY = 14.dp),
        )

        Spacer(modifier = Modifier.height(6.dp))

        NexioText(
            text = "授予以下可选权限，即可享受准时课前提醒、实况胶囊与后台公告推送，随时可在设置中调整。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 90, offsetY = 14.dp),
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OnboardingPermissionCard(
                title = "通知提醒",
                summary = "课前准时提醒、上课实时进度与新校园公告推送",
                granted = notifGranted,
                actionText = "允许",
                onClick = { requestNotification() },
                modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 130, offsetY = 18.dp),
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                OnboardingPermissionCard(
                    title = "准时提醒 · 精确闹钟",
                    summary = "保证每节课按提前分钟数准时响起，不因系统省电漂移",
                    granted = exactAlarmGranted,
                    actionText = "去开启",
                    onClick = { NotificationDeliveryGuard.openExactAlarmSettings(context) },
                    modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 190, offsetY = 18.dp),
                )
            }

            if (Build.VERSION.SDK_INT >= 36 && !romInfo.isContainerEnvironment) {
                OnboardingPermissionCard(
                    title = romInfo.liveNotificationFeatureName,
                    summary = "上课期间在状态栏胶囊实时显示剩余分钟与课程进度",
                    granted = promotedGranted,
                    actionText = "去设置",
                    onClick = { NotificationDeliveryGuard.openPromotedNotificationSettings(context) },
                    modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 250, offsetY = 18.dp),
                )
            }

            OnboardingPermissionCard(
                title = "后台无限制（推荐）",
                summary = romInfo.batteryGuideHint,
                granted = batteryIgnored,
                actionText = "去设置",
                onClick = {
                    val target = NotificationDeliveryGuard.openBatteryOptimizationSettings(context)
                    if (target == SettingsLaunchTarget.APP_DETAILS_FALLBACK) {
                        ToastManager.show("请按路径操作：${romInfo.batteryGuideHint}")
                    }
                },
                modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 310, offsetY = 18.dp),
            )
        }

        Spacer(modifier = Modifier.height(120.dp))
    }
}

@Composable
private fun OnboardingPermissionCard(
    title: String,
    summary: String,
    granted: Boolean,
    actionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val badgeBg by animateColorAsState(
        targetValue = if (granted) {
            NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            NexioTheme.colorScheme.primary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "permBadgeBg",
    )
    val badgeFg by animateColorAsState(
        targetValue = if (granted) {
            NexioTheme.colorScheme.primary
        } else {
            NexioTheme.colorScheme.onPrimary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "permBadgeFg",
    )

    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = summary,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            if (granted) {
                Row(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(badgeBg)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NexioIcon(
                        imageVector = NexioIcons.Ok,
                        contentDescription = "已就绪",
                        tint = badgeFg,
                        modifier = Modifier.size(14.dp),
                    )
                    NexioText(
                        text = "已就绪",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(badgeBg)
                        .pressSpringClickable(
                            pressedScale = 0.94f,
                            hapticOnClick = true,
                            onClick = onClick,
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = actionText,
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                    )
                }
            }
        }
    }
}
