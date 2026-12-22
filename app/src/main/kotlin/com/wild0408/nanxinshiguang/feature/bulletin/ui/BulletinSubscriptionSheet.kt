package com.wild0408.nanxinshiguang.feature.bulletin.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.service.notification.BulletinNotificationRenderer
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryStatus
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable

private val SuggestedKeywords = listOf("选课", "奖学金", "放假", "四六级", "体测", "补考", "竞赛")
private val IntervalOptions = listOf(30 to "30分钟", 60 to "1小时", 120 to "2小时", 240 to "4小时")

@Composable
internal fun BulletinItemCard(
    item: BulletinItem,
    isRead: Boolean,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val pillShape = remember { ContinuousRoundedRectangle(6.dp) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = item.title,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = if (isRead) FontWeight.Normal else FontWeight.SemiBold,
                color = if (isRead) {
                    NexioTheme.colorScheme.onSurfaceVariantSummary
                } else {
                    NexioTheme.colorScheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.categoryLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(primary.copy(alpha = 0.11f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        NexioText(
                            text = item.categoryLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = primary,
                        )
                    }
                }
                val meta = listOfNotNull(
                    item.publisher.takeIf { it.isNotBlank() },
                    item.publishDate.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                NexioText(
                    text = meta,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun BulletinSkeletonCard() {
    val shimmer = NexioTheme.colorScheme.secondaryContainer
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(15.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(shimmer),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(shimmer.copy(alpha = 0.7f)),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BulletinSubscriptionSheet(
    visible: Boolean,
    config: BulletinSubscriptionConfig,
    onDismiss: () -> Unit,
    onToggleCategory: (String) -> Unit,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onSetNotifyEnabled: (Boolean) -> Unit,
    onSetIntervalMinutes: (Int) -> Unit,
    onTriggerImmediateCheck: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var keywordInput by remember { mutableStateOf("") }
    var rationaleBeforeRequest by remember { mutableStateOf(false) }
    var deliveryStatus by remember {
        mutableStateOf(
            NotificationDeliveryGuard.checkChannelDelivery(
                context,
                NotificationChannels.BULLETIN_SUBSCRIPTION,
            ),
        )
    }

    fun refreshDeliveryStatus() {
        deliveryStatus = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.BULLETIN_SUBSCRIPTION,
        )
    }

    DisposableEffect(lifecycleOwner, visible) {
        if (visible) refreshDeliveryStatus()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshDeliveryStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshDeliveryStatus()
        if (granted) {
            onSetNotifyEnabled(true)
        } else {
            val permanentlyDenied = !rationaleBeforeRequest &&
                !NotificationDeliveryGuard.shouldShowNotificationRationale(context)
            if (permanentlyDenied) {
                ToastManager.show("通知权限已被永久拒绝，请在系统设置中开启")
                NotificationDeliveryGuard.openAppNotificationSettings(context)
            } else {
                ToastManager.show("需要通知权限才能接收公告提醒")
            }
        }
    }

    fun handleNotificationGuardRedirect(status: NotificationDeliveryStatus) {
        when (status) {
            NotificationDeliveryStatus.READY -> Unit
            NotificationDeliveryStatus.MISSING_PERMISSION -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    rationaleBeforeRequest = NotificationDeliveryGuard.shouldShowNotificationRationale(context)
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED -> {
                ToastManager.show("应用通知总开关已关闭，请前往系统设置开启")
                NotificationDeliveryGuard.openAppNotificationSettings(context)
            }
            NotificationDeliveryStatus.CHANNEL_DISABLED -> {
                ToastManager.show("校园公告订阅渠道已关闭，请在通知类别中重新开启")
                NotificationDeliveryGuard.openChannelNotificationSettings(
                    context,
                    NotificationChannels.BULLETIN_SUBSCRIPTION,
                )
            }
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = visible,
        title = "公告订阅管理",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))
            // 1. 后台通知提醒开关与检查频率
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            NexioText(
                                text = "新公告通知提醒",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = if (config.hasRules) {
                                    "后台定期巡检，命中订阅分类或关键词时推送通知"
                                } else {
                                    "请先在下方选择至少一个分类或关键词"
                                },
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        NexioSwitch(
                            checked = config.notifyEnabled,
                            onCheckedChange = { checked ->
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (checked) {
                                    refreshDeliveryStatus()
                                    if (deliveryStatus != NotificationDeliveryStatus.READY) {
                                        handleNotificationGuardRedirect(deliveryStatus)
                                        return@NexioSwitch
                                    }
                                }
                                onSetNotifyEnabled(checked)
                            },
                        )
                    }

                    if (config.notifyEnabled && deliveryStatus != NotificationDeliveryStatus.READY) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexioTheme.colorScheme.error.copy(alpha = 0.10f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            NexioText(
                                text = when (deliveryStatus) {
                                    NotificationDeliveryStatus.MISSING_PERMISSION -> "通知权限未授予，无法弹出提醒"
                                    NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED -> "系统应用通知已关闭"
                                    NotificationDeliveryStatus.CHANNEL_DISABLED -> "「校园公告订阅」通知渠道已关闭"
                                    NotificationDeliveryStatus.READY -> ""
                                },
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NexioTheme.colorScheme.error.copy(alpha = 0.14f))
                                    .clickable { handleNotificationGuardRedirect(deliveryStatus) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                NexioText(
                                    text = "去开启",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    if (config.notifyEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IntervalOptions.forEach { (minutes, label) ->
                                val selected = config.checkIntervalMinutes == minutes
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            else NexioTheme.colorScheme.secondaryContainer,
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSetIntervalMinutes(minutes)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    NexioText(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) {
                                            NexioTheme.colorScheme.primary
                                        } else {
                                            NexioTheme.colorScheme.onSurfaceVariantSummary
                                        },
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NexioTheme.colorScheme.secondaryContainer)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        if (!config.hasRules) {
                                            ToastManager.show("请先选择至少一个分类或关键词")
                                        } else {
                                            onTriggerImmediateCheck()
                                            ToastManager.show("已触发后台公告巡检")
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = "立即巡检",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        val res = BulletinNotificationRenderer.showTestNotification(context)
                                        refreshDeliveryStatus()
                                        if (res == NotificationDeliveryStatus.READY) {
                                            ToastManager.show("测试公告通知已发送")
                                        } else {
                                            handleNotificationGuardRedirect(res)
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = "测试公告通知",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // 2. 分类订阅多选
            SmallTitle(text = "关注分类（已选 ${config.categoryIds.size} 个）")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BulletinCategory.subscribableEntries.forEach { category ->
                    val selected = category.id in config.categoryIds
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) NexioTheme.colorScheme.primary
                                else NexioTheme.colorScheme.secondaryContainer,
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleCategory(category.id)
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                    ) {
                        NexioText(
                            text = category.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                NexioTheme.colorScheme.onPrimary
                            } else {
                                NexioTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }

            // 3. 自定义关键词订阅
            SmallTitle(text = "关注关键词（命中标题或发布单位）")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    TextField(
                        value = keywordInput,
                        onValueChange = { keywordInput = it },
                        label = "输入关键词，如 奖学金、选课",
                        singleLine = true,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(NexioTheme.colorScheme.primary)
                        .clickable {
                            if (keywordInput.isNotBlank()) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onAddKeyword(keywordInput)
                                keywordInput = ""
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = "添加",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onPrimary,
                    )
                }
            }

            if (config.keywords.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    config.keywords.forEach { kw ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(NexioTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRemoveKeyword(kw)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            NexioText(
                                text = kw,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.primary,
                            )
                            NexioIcon(
                                imageVector = NexioIcons.Close,
                                contentDescription = "移除 $kw",
                                tint = NexioTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            // 常用关键词一键添加
            val remainingSuggestions = SuggestedKeywords.filter { s ->
                config.keywords.none { it.equals(s, ignoreCase = true) }
            }
            if (remainingSuggestions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NexioText(
                        text = "常用推荐（点击添加）",
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        remainingSuggestions.forEach { suggestion ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(NexioTheme.colorScheme.secondaryContainer)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAddKeyword(suggestion)
                                    }
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                            ) {
                                NexioText(
                                    text = "+ $suggestion",
                                    fontSize = 12.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
