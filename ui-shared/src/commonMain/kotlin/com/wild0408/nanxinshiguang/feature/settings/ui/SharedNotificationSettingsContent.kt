package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.FloatingGlassPillButton
import com.wild0408.nanxinshiguang.core.ui.components.NexioNumberPickerDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformNotificationPermission
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_course_reminder
import com.wild0408.nanxinshiguang.uishared.resources.item_system_diagnostics
import com.wild0408.nanxinshiguang.uishared.resources.item_system_diagnostics_summary
import org.jetbrains.compose.resources.stringResource
import com.haooz.softglass.shape.ContinuousRoundedRectangle

private val SharedPresetRemindMinutes = listOf(5, 10, 15, 20, 30)

@Immutable
data class SharedNotificationSettingsState(
    val platformLabel: String,
    val reminderEnabled: Boolean = false,
    val remindBeforeMinutes: Int = 15,
    val scheduledCount: Int = 0,
    val skippedDatesCount: Int = 0,
    val bulletinNotifyEnabled: Boolean = false,
    val bulletinRuleCount: Int = 0,
)

@Immutable
data class SharedNotificationSettingsActions(
    val onReminderEnabledChanged: (Boolean) -> Unit,
    val onRemindBeforeMinutesChanged: (Int) -> Unit,
    val onClearSkippedDates: () -> Unit,
    val onOpenBulletinSubscription: () -> Unit,
    val onOpenSystemDiagnostics: () -> Unit,
    val onBack: () -> Unit,
)

/**
 * 跨平台通知提醒与系统权限设置页（与 Android `NotificationSettingsScreen` 信息架构对齐）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedNotificationSettingsContent(
    state: SharedNotificationSettingsState,
    actions: SharedNotificationSettingsActions,
    modifier: Modifier = Modifier,
    showBulletinSummary: Boolean = true,
    showDefaultPermissionSection: Boolean = true,
    reminderSummaryOverride: String? = null,
    onEnableReminderOverride: (() -> Unit)? = null,
    onTestNotificationOverride: (() -> Unit)? = null,
    reminderExtraContent: (@Composable ColumnScope.() -> Unit)? = null,
    platformExtraSections: (LazyListScope.() -> Unit)? = null,
) {
    val host = LocalPlatformUiHost.current
    var permission by remember { mutableStateOf(PlatformNotificationPermission.NOT_DETERMINED) }
    var refreshTick by remember { mutableStateOf(0) }
    var showMinutesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(host, refreshTick) {
        host.checkNotificationPermission { status ->
            permission = status
        }
    }

    fun requestOrOpenSettings(enableReminderAfterGrant: Boolean = false) {
        when (permission) {
            PlatformNotificationPermission.GRANTED -> {
                if (enableReminderAfterGrant) {
                    actions.onReminderEnabledChanged(true)
                } else {
                    host.openNotificationSettings()
                }
            }
            PlatformNotificationPermission.DENIED -> {
                host.openNotificationSettings()
                ToastManager.show("请在系统通知设置中开启「南信拾光」通知权限")
            }
            PlatformNotificationPermission.NOT_DETERMINED -> {
                host.requestNotificationPermission { granted ->
                    permission = if (granted) {
                        PlatformNotificationPermission.GRANTED
                    } else {
                        PlatformNotificationPermission.DENIED
                    }
                    if (granted) {
                        if (enableReminderAfterGrant) {
                            actions.onReminderEnabledChanged(true)
                        }
                        ToastManager.show("已授予系统通知权限")
                    } else {
                        ToastManager.show("未授予通知权限，可点击前往系统设置开启")
                    }
                }
            }
            PlatformNotificationPermission.UNSUPPORTED -> {
                ToastManager.show("当前平台暂不支持系统通知")
            }
        }
    }

    fun sendTestNotification() {
        if (permission != PlatformNotificationPermission.GRANTED) {
            requestOrOpenSettings(enableReminderAfterGrant = false)
            return
        }
        val ok = host.sendLocalNotification(
            title = "测试课程 · 高等数学 A",
            body = "明德楼 N101 · 张老师（系统通知通道工作正常）",
        )
        ToastManager.show(
            if (ok) "测试课程通知已发送" else "测试通知发送失败，请检查系统通知设置",
        )
    }

    DocumentPageScaffold(
        title = stringResource(Res.string.item_course_reminder),
        onBack = actions.onBack,
        floatingActionButton = { backdrop ->
            FloatingGlassPillButton(
                text = "测试通知",
                onClick = { onTestNotificationOverride?.invoke() ?: sendTestNotification() },
                backdrop = backdrop,
                modifier = Modifier.width(180.dp),
            )
        },
        fabAlignment = Alignment.BottomCenter,
        fabPadding = PaddingValues(bottom = 24.dp),
        modifier = modifier,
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
                bottom = paddingValues.calculateBottomPadding() + 100.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "basic_reminder") {
                SmallTitle(text = stringResource(Res.string.item_course_reminder))
                Card(modifier = Modifier.fillMaxWidth()) {
                    NexioSwitchPreference(
                        checked = state.reminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                onEnableReminderOverride?.invoke()
                                    ?: requestOrOpenSettings(enableReminderAfterGrant = true)
                            } else {
                                actions.onReminderEnabledChanged(false)
                            }
                        },
                        title = "启用上课提醒",
                        summary = reminderSummaryOverride ?: if (state.reminderEnabled) {
                            "课前 ${state.remindBeforeMinutes} 分钟推送提醒 · 已排程未来 ${state.scheduledCount} 节"
                        } else {
                            "关闭后不再发送课程通知"
                        },
                    )

                    AnimatedVisibility(
                        visible = state.reminderEnabled,
                        enter = fadeIn(tween(150)) + expandVertically(
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                        exit = fadeOut(tween(100)) + shrinkVertically(
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NexioText(
                                    text = "提前提醒时间",
                                    style = NexioTheme.textStyles.body2,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = "${state.remindBeforeMinutes} 分钟",
                                    style = NexioTheme.textStyles.body2,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.primary,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SharedPresetRemindMinutes.forEach { mins ->
                                    SharedRemindPresetPill(
                                        text = "${mins} 分钟",
                                        selected = state.remindBeforeMinutes == mins,
                                        onClick = { actions.onRemindBeforeMinutesChanged(mins) },
                                    )
                                }
                                val isCustom = state.remindBeforeMinutes !in SharedPresetRemindMinutes
                                SharedRemindPresetPill(
                                    text = if (isCustom) "${state.remindBeforeMinutes} 分钟 · 自定义" else "自定义",
                                    selected = isCustom,
                                    onClick = { showMinutesDialog = true },
                                )
                            }
                            reminderExtraContent?.invoke(this)
                        }
                    }
                }
            }

            if (showBulletinSummary) {
                item(key = "bulletin_summary") {
                    SmallTitle(text = "校园公告订阅")
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "公告订阅通知",
                            summary = if (state.bulletinNotifyEnabled) {
                                "已开启 · 共 ${state.bulletinRuleCount} 条订阅规则"
                            } else if (state.bulletinRuleCount > 0) {
                                "已配置 ${state.bulletinRuleCount} 条规则 · 提醒未开启"
                            } else {
                                "前往选择关注的公告分类或关键词"
                            },
                            onClick = actions.onOpenBulletinSubscription,
                        )
                    }
                }
            }

            platformExtraSections?.invoke(this)

            if (state.skippedDatesCount > 0) {
                item(key = "holidays") {
                    SmallTitle(text = "节假日跳过")
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "清空跳过日期",
                            summary = "已配置跳过 ${state.skippedDatesCount} 天",
                            onClick = {
                                actions.onClearSkippedDates()
                                ToastManager.show("已清空跳过日期")
                            },
                        )
                    }
                }
            }

            if (showDefaultPermissionSection) {
            item(key = "permission_status") {
                SmallTitle(text = "权限与系统适配（${state.platformLabel}）")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                NexioText(
                                    text = "通知权限",
                                    style = NexioTheme.textStyles.body1,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = when (permission) {
                                        PlatformNotificationPermission.GRANTED -> "已授权，可正常接收系统通知"
                                        PlatformNotificationPermission.NOT_DETERMINED -> "尚未请求，点击右侧立即授权"
                                        PlatformNotificationPermission.DENIED -> "系统通知未开启，请前往系统设置允许"
                                        PlatformNotificationPermission.UNSUPPORTED -> "当前运行环境不支持系统通知"
                                    },
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            val pillBg = if (permission == PlatformNotificationPermission.GRANTED) {
                                NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                NexioTheme.colorScheme.primary
                            }
                            val pillFg = if (permission == PlatformNotificationPermission.GRANTED) {
                                NexioTheme.colorScheme.primary
                            } else {
                                NexioTheme.colorScheme.onPrimary
                            }
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(10.dp))
                                    .background(pillBg)
                                    .pressSpringClickable(
                                        pressedScale = 0.96f,
                                        hapticOnClick = true,
                                        onClick = { requestOrOpenSettings(enableReminderAfterGrant = false) },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                NexioText(
                                    text = when (permission) {
                                        PlatformNotificationPermission.GRANTED -> "已开启"
                                        PlatformNotificationPermission.NOT_DETERMINED -> "去申请"
                                        PlatformNotificationPermission.DENIED -> "去设置"
                                        PlatformNotificationPermission.UNSUPPORTED -> "不支持"
                                    },
                                    style = NexioTheme.textStyles.footnote1,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pillFg,
                                )
                            }
                        }
                        NexioText(
                            text = "已自动为未来 7 天课程与考试排程本地提醒；如需在系统日历或手表同步提醒，可前往「课表转换」导出 ICS。",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(0.5.dp)
                            .background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)),
                    )
                    ArrowPreference(
                        title = "刷新权限状态",
                        summary = "从系统设置返回后点击此处重新检测",
                        onClick = { refreshTick++ },
                    )
                    ArrowPreference(
                        title = "打开系统通知设置",
                        summary = "调整横幅样式、声音、角标与锁屏显示",
                        onClick = { host.openNotificationSettings() },
                    )
                    ArrowPreference(
                        title = stringResource(Res.string.item_system_diagnostics),
                        summary = stringResource(Res.string.item_system_diagnostics_summary),
                        onClick = actions.onOpenSystemDiagnostics,
                    )
                }
            }
            }
        }
    }

    NexioNumberPickerDialog(
        show = showMinutesDialog,
        title = "自定义提前提醒时间",
        initialValue = state.remindBeforeMinutes.coerceIn(1, 120),
        range = 1..120,
        label = { "$it 分钟" },
        onConfirm = { mins ->
            actions.onRemindBeforeMinutesChanged(mins)
            showMinutesDialog = false
        },
        onDismiss = { showMinutesDialog = false },
    )
}

@Composable
private fun SharedRemindPresetPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.primary
        } else {
            NexioTheme.colorScheme.surfaceContainer
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sharedRemindPresetBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.onPrimary
        } else {
            NexioTheme.colorScheme.onSurface
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sharedRemindPresetFg",
    )
    Box(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(10.dp))
            .background(bg)
            .pressSpringClickable(
                pressedScale = 0.96f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
        )
    }
}
