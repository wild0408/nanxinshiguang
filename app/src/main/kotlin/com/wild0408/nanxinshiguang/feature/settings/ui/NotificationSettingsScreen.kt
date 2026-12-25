package com.wild0408.nanxinshiguang.feature.settings.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.settings.data.AutoControlMode
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.RomType
import com.wild0408.nanxinshiguang.core.platform.oem.SettingsLaunchTarget
import com.wild0408.nanxinshiguang.service.CourseAlarmReceiver
import com.wild0408.nanxinshiguang.service.notification.CourseReminderPayload
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryStatus
import com.wild0408.nanxinshiguang.service.notification.NotificationIds
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.FloatingGlassPillButton
import com.wild0408.nanxinshiguang.core.ui.components.NexioNumberPickerDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import org.koin.compose.viewmodel.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.haooz.softglass.shape.ContinuousRoundedRectangle

private val PresetRemindMinutes = listOf(5, 10, 15, 20, 30)
private val HHMM_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationSettingsScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showMinutesDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val romInfo = remember { RomDetector.current() }

    // 记录本次权限弹窗发起前的 rationale 状态，用于准确识别“永久拒绝”而非首次拒绝即强跳设置
    var rationaleBeforeRequest by remember { mutableStateOf(false) }
    var pendingEnableReminderAfterGrant by remember { mutableStateOf(false) }

    // 读取当前全部权限与渠道状态并回填到 ViewModel
    fun refreshPermissions() {
        val deliveryStatus = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.COURSE_REMINDER,
        )
        viewModel.updateNotificationStatus(deliveryStatus == NotificationDeliveryStatus.READY)
        viewModel.updatePromotedNotificationStatus(
            NotificationDeliveryGuard.canPostPromotedNotifications(context),
        )
        viewModel.updateExactAlarmStatus(NotificationDeliveryGuard.canScheduleExactAlarms(context))
        viewModel.updateDndPermissionStatus(NotificationDeliveryGuard.hasDndPolicyAccess(context))
        viewModel.updateBatteryOptimizationStatus(
            NotificationDeliveryGuard.isIgnoringBatteryOptimizations(context),
        )
        viewModel.updateCourseChannelDemoted(
            NotificationDeliveryGuard.isCourseChannelDemoted(context),
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val enableAfter = pendingEnableReminderAfterGrant
        pendingEnableReminderAfterGrant = false
        refreshPermissions()

        if (granted) {
            if (enableAfter) {
                viewModel.updateReminderEnabled(true)
                if (!romInfo.isContainerEnvironment && !NotificationDeliveryGuard.canScheduleExactAlarms(context)) {
                    ToastManager.show("已开启提醒（建议同时授予精确闹钟权限以提高准时度）")
                    NotificationDeliveryGuard.openExactAlarmSettings(context)
                }
            }
        } else {
            val permanentlyDenied = !rationaleBeforeRequest &&
                !NotificationDeliveryGuard.shouldShowNotificationRationale(context)
            if (permanentlyDenied) {
                ToastManager.show("通知权限已被永久拒绝，请在系统设置中开启")
                NotificationDeliveryGuard.openAppNotificationSettings(context)
            } else {
                ToastManager.show("需要通知权限才能接收上课提醒")
            }
        }
    }

    fun requestNotificationPermission(enableReminderAfterGrant: Boolean) {
        val status = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.COURSE_REMINDER,
        )
        when (status) {
            NotificationDeliveryStatus.READY -> {
                if (enableReminderAfterGrant) {
                    viewModel.updateReminderEnabled(true)
                    if (!romInfo.isContainerEnvironment && !NotificationDeliveryGuard.canScheduleExactAlarms(context)) {
                        ToastManager.show("已开启提醒（建议授予精确闹钟权限以防延迟）")
                        NotificationDeliveryGuard.openExactAlarmSettings(context)
                    }
                }
            }
            NotificationDeliveryStatus.MISSING_PERMISSION -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    rationaleBeforeRequest = NotificationDeliveryGuard.shouldShowNotificationRationale(context)
                    pendingEnableReminderAfterGrant = enableReminderAfterGrant
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED -> {
                ToastManager.show("应用通知总开关已关闭，请前往系统设置开启")
                NotificationDeliveryGuard.openAppNotificationSettings(context)
            }
            NotificationDeliveryStatus.CHANNEL_DISABLED -> {
                ToastManager.show("课程提醒渠道已关闭，请在通知类别中重新开启")
                NotificationDeliveryGuard.openChannelNotificationSettings(
                    context,
                    NotificationChannels.COURSE_REMINDER,
                )
            }
        }
    }

    // 开启上课自动化前检查勿扰与精确闹钟权限，缺失则跳对应设置页
    fun requestAutoModePermission(enabled: Boolean, mode: AutoControlMode) {
        if (!enabled) {
            viewModel.updateAutoMode(false, mode)
            return
        }
        if (!NotificationDeliveryGuard.hasDndPolicyAccess(context)) {
            ToastManager.show("请先授予勿扰权限")
            NotificationDeliveryGuard.openDndSettings(context)
            return
        }
        if (!NotificationDeliveryGuard.canScheduleExactAlarms(context)) {
            ToastManager.show("请先授予精确闹钟权限")
            NotificationDeliveryGuard.openExactAlarmSettings(context)
            return
        }
        viewModel.updateAutoMode(true, mode)
    }

    // 发送一条测试课程通知：直接同步投递（避免鸿蒙卓易通容器吞掉广播），失败时自动降级极简样式并回显真实结果
    fun sendTestNotification() {
        val status = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.COURSE_REMINDER,
        )
        if (status != NotificationDeliveryStatus.READY) {
            requestNotificationPermission(enableReminderAfterGrant = false)
            return
        }

        CourseAlarmReceiver.cancelActiveCourseNotification(context)

        val zone = ZoneId.systemDefault()
        val nowMillis = System.currentTimeMillis()
        val startEpoch = nowMillis - 10 * 60_000L
        val endEpoch = nowMillis + 35 * 60_000L
        val startStr = Instant.ofEpochMilli(startEpoch).atZone(zone).toLocalTime().format(HHMM_FORMATTER)
        val endStr = Instant.ofEpochMilli(endEpoch).atZone(zone).toLocalTime().format(HHMM_FORMATTER)

        val payload = CourseReminderPayload(
            courseName = "测试课程 · 高等数学 A",
            position = "明德楼 N101",
            teacher = "张老师",
            startTime = startStr,
            endTime = endStr,
            startEpochMillis = startEpoch,
            endEpochMillis = endEpoch,
            isCompatMode = uiState.compatWearableSync || romInfo.isContainerEnvironment,
        )
        val result = CourseAlarmReceiver.postTestNotificationNow(context, payload)
        if (result.isSuccess) {
            ToastManager.show(
                if (romInfo.isContainerEnvironment) {
                    "已发送兼容测试通知，若未弹窗请检查鸿蒙设置与卓易通内的双重通知开关"
                } else {
                    "测试课程通知已发送"
                },
            )
        } else {
            ToastManager.show("测试通知发送失败：${result.exceptionOrNull()?.message ?: "未知原因"}")
        }
    }

    // 进入页面及从系统设置页返回时都刷新权限状态
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DocumentPageScaffold(
        title = stringResource(R.string.item_course_reminder),
        onBack = onBack,
        floatingActionButton = { backdrop ->
            FloatingGlassPillButton(
                text = "测试通知",
                onClick = { sendTestNotification() },
                backdrop = backdrop,
                modifier = Modifier.width(180.dp),
            )
        },
        fabAlignment = Alignment.BottomCenter,
        fabPadding = PaddingValues(bottom = 24.dp),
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
                // 为底部悬浮“测试通知”按钮预留足够滚动留白，防止遮挡末尾权限卡片
                bottom = paddingValues.calculateBottomPadding() + 100.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "basic_reminder") {
                SmallTitle(text = stringResource(R.string.item_course_reminder))
                Card(modifier = Modifier.fillMaxWidth()) {
                    NexioSwitchPreference(
                        checked = uiState.reminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                requestNotificationPermission(enableReminderAfterGrant = true)
                            } else {
                                viewModel.updateReminderEnabled(false)
                            }
                        },
                        title = "启用上课提醒",
                        summary = if (uiState.reminderEnabled) "课前 ${uiState.remindBeforeMinutes} 分钟推送提醒" else "关闭后不再发送课程通知",
                    )

                    AnimatedVisibility(
                        visible = uiState.reminderEnabled,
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
                        Column {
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
                                        text = "${uiState.remindBeforeMinutes} 分钟",
                                        style = NexioTheme.textStyles.body2,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.primary,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PresetRemindMinutes.forEach { mins ->
                                        RemindPresetPill(
                                            text = "${mins} 分钟",
                                            selected = uiState.remindBeforeMinutes == mins,
                                            onClick = { viewModel.updateRemindBeforeMinutes(mins) },
                                        )
                                    }
                                    val isCustom = uiState.remindBeforeMinutes !in PresetRemindMinutes
                                    RemindPresetPill(
                                        text = if (isCustom) "${uiState.remindBeforeMinutes} 分钟 · 自定义" else "自定义",
                                        selected = isCustom,
                                        onClick = { showMinutesDialog = true },
                                    )
                                }
                            }

                            NexioSwitchPreference(
                                checked = uiState.compatWearableSync,
                                onCheckedChange = viewModel::updateCompatWearableSync,
                                title = "穿戴设备兼容同步",
                                summary = "关闭实况常驻与分钟刷新，便于手环/手表抓取",
                            )
                            NexioSwitchPreference(
                                checked = uiState.highPriorityAlarmEnabled,
                                onCheckedChange = viewModel::updateHighPriorityAlarmEnabled,
                                title = "高优先级准时提醒（防休眠延迟）",
                                summary = if (romInfo.isChineseOem) {
                                    "使用系统闹钟通道调度，突破 ${romInfo.type.displayName} 深度休眠对齐延迟"
                                } else {
                                    "使用系统闹钟通道调度，锁屏休眠下更准时"
                                },
                            )
                        }
                    }
                }
            }

            item(key = "auto_mode") {
                SmallTitle(text = "上课自动化")
                Card(modifier = Modifier.fillMaxWidth()) {
                    NexioSwitchPreference(
                        checked = uiState.autoModeEnabled,
                        onCheckedChange = { enabled ->
                            requestAutoModePermission(enabled, uiState.autoControlMode)
                        },
                        title = "上课自动静音/勿扰",
                        summary = if (uiState.autoModeEnabled) "上课时自动切换，下课后恢复" else null,
                    )

                    AnimatedVisibility(
                        visible = uiState.autoModeEnabled,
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
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NexioText(
                                text = "控制模式",
                                style = NexioTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ContinuousRoundedRectangle(14.dp))
                                    .background(NexioTheme.colorScheme.surfaceContainer)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AutoControlMode.entries.forEach { mode ->
                                    val selected = uiState.autoControlMode == mode
                                    val bg by animateColorAsState(
                                        targetValue = if (selected) NexioTheme.colorScheme.primary else Color.Transparent,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "autoModeBg",
                                    )
                                    val fg by animateColorAsState(
                                        targetValue = if (selected) {
                                            NexioTheme.colorScheme.onPrimary
                                        } else {
                                            NexioTheme.colorScheme.onSurfaceVariantSummary
                                        },
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "autoModeFg",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(ContinuousRoundedRectangle(10.dp))
                                            .background(bg)
                                            .pressSpringClickable(
                                                pressedScale = 0.96f,
                                                hapticOnClick = true,
                                                onClick = { viewModel.updateAutoMode(uiState.autoModeEnabled, mode) },
                                            )
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = if (mode == AutoControlMode.DND) "勿扰模式" else "静音模式",
                                            style = NexioTheme.textStyles.footnote1,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = fg,
                                        )
                                    }
                                }
                            }
                            if (romInfo.prefersDndOverSilent) {
                                NexioText(
                                    text = "检测到 ${romInfo.formattedLabel}：配备三段式静音按键的机型建议选择「勿扰模式」，避免与物理拨片状态冲突。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "bulletin_summary") {
                SmallTitle(text = "校园公告订阅")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "公告订阅通知",
                        summary = if (uiState.bulletinNotifyEnabled) {
                            "已开启 · 共 ${uiState.bulletinRuleCount} 条订阅规则"
                        } else if (uiState.bulletinRuleCount > 0) {
                            "已配置 ${uiState.bulletinRuleCount} 条规则 · 后台提醒未开启"
                        } else {
                            "前往选择关注的公告分类或关键词"
                        },
                        onClick = {
                            onNavigate(Destination.Bulletin(initialSubscribedTab = true))
                        },
                    )
                }
            }

            item(key = "holidays") {
                SmallTitle(text = "节假日跳过")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "更新法定节假日",
                        summary = if (uiState.isLoading) stringResource(R.string.status_loading) else "已配置 ${uiState.skippedDates.size} 天",
                        enabled = !uiState.isLoading,
                        onClick = {
                            viewModel.updateHolidays { res ->
                                ToastManager.show(if (res.isSuccess) "节假日已更新" else "更新失败")
                            }
                        },
                    )
                    AnimatedVisibility(
                        visible = uiState.skippedDates.isNotEmpty(),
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
                        ArrowPreference(
                            title = "清空跳过日期",
                            enabled = !uiState.isLoading,
                            onClick = {
                                viewModel.clearSkippedDates { res ->
                                    ToastManager.show(if (res.isSuccess) "已清空" else "清空失败")
                                }
                            },
                        )
                    }
                }
            }

            item(key = "permissions") {
                SmallTitle(
                    text = if (romInfo.isChineseOem) {
                        "权限与系统适配（${romInfo.formattedLabel}）"
                    } else {
                        "权限状态"
                    },
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (romInfo.isContainerEnvironment) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ContinuousRoundedRectangle(12.dp))
                                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.10f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                NexioText(
                                    text = "检测到鸿蒙卓易通兼容容器（已自动切换为标准非实况通知以防拦截）。若通知仍不弹出，请同时确认：\n1. 鸿蒙「设置 → 应用和元服务 → 卓易通」开启允许通知、横幅与锁屏通知，且电池管理允许后台运行；\n2. 卓易通「我的 → 应用管理 → 南信拾光 → 通知管理」已开启，且卓易通服务工具已更新至最新；\n3. 后台准时上课提醒仍推荐前往「课表转换」导出 ICS 到鸿蒙原生系统日历。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (romInfo.type == RomType.COLOR_OS) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ContinuousRoundedRectangle(12.dp))
                                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.10f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                NexioText(
                                    text = "ColorOS 后台唤醒提示（已自动启用系统闹钟通道调度上课提醒）：\n仅授予「允许完全后台行为」仍会在不打开应用时被系统拦截广播，请同时在下方「开机自启动」中开启「允许自启动」与「允许关联启动」，并在「精确闹钟权限」中保持允许。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        PermissionStatusRow(
                            label = "通知权限",
                            granted = uiState.notificationStatus,
                            onRequest = { requestNotificationPermission(enableReminderAfterGrant = false) },
                            onOpenSettings = { NotificationDeliveryGuard.openAppNotificationSettings(context) },
                        )
                        if (uiState.courseChannelDemoted) {
                            PermissionGuideRow(
                                label = "课程通知被折叠（重要度过低）",
                                summary = "请将「上课提醒」渠道调整为「重要/允许横幅与锁屏显示」",
                                actionText = "去修复",
                                onClick = {
                                    NotificationDeliveryGuard.openChannelNotificationSettings(
                                        context,
                                        NotificationChannels.COURSE_REMINDER,
                                    )
                                },
                            )
                        }
                        if (Build.VERSION.SDK_INT >= 36 && !romInfo.isContainerEnvironment) {
                            PermissionStatusRow(
                                label = romInfo.liveNotificationFeatureName,
                                granted = uiState.promotedNotificationStatus,
                                onRequest = { NotificationDeliveryGuard.openPromotedNotificationSettings(context) },
                                onOpenSettings = { NotificationDeliveryGuard.openPromotedNotificationSettings(context) },
                            )
                        }
                        PermissionStatusRow(
                            label = "精确闹钟权限",
                            granted = uiState.exactAlarmStatus,
                            onRequest = { NotificationDeliveryGuard.openExactAlarmSettings(context) },
                            onOpenSettings = { NotificationDeliveryGuard.openExactAlarmSettings(context) },
                        )
                        PermissionStatusRow(
                            label = "勿扰权限",
                            granted = uiState.dndPermissionStatus,
                            onRequest = { NotificationDeliveryGuard.openDndSettings(context) },
                            onOpenSettings = { NotificationDeliveryGuard.openDndSettings(context) },
                        )
                        PermissionStatusRow(
                            label = "后台无限制（电池优化）",
                            granted = uiState.batteryOptimizationIgnored,
                            grantedText = "已允许后台运行",
                            deniedText = romInfo.batteryGuideHint,
                            requestActionText = "去设置",
                            onRequest = {
                                val target = NotificationDeliveryGuard.openBatteryOptimizationSettings(context)
                                if (target == SettingsLaunchTarget.APP_DETAILS_FALLBACK) {
                                    ToastManager.show("请按路径操作：${romInfo.batteryGuideHint}")
                                }
                            },
                            onOpenSettings = { NotificationDeliveryGuard.openBatteryOptimizationSettings(context) },
                        )
                        if (!romInfo.isContainerEnvironment) {
                            PermissionGuideRow(
                                label = "开机自启动",
                                summary = romInfo.autoStartGuideHint,
                                actionText = "去设置",
                                onClick = {
                                    val target = NotificationDeliveryGuard.openAutoStartSettings(context)
                                    if (target == SettingsLaunchTarget.APP_DETAILS_FALLBACK) {
                                        ToastManager.show("请按路径操作：${romInfo.autoStartGuideHint}")
                                    }
                                },
                            )
                        }
                        if (romInfo.type == RomType.HYPER_OS ||
                            romInfo.type == RomType.MIUI ||
                            romInfo.type == RomType.ORIGIN_OS
                        ) {
                            PermissionGuideRow(
                                label = "锁屏显示与悬浮提醒",
                                summary = "确保锁屏与桌面状态可正常弹出课前提醒横幅",
                                actionText = "去检查",
                                onClick = { NotificationDeliveryGuard.openOemPermissionSettings(context) },
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(0.5.dp)
                            .background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)),
                    )
                    ArrowPreference(
                        title = stringResource(R.string.item_system_diagnostics),
                        summary = stringResource(R.string.item_system_diagnostics_summary),
                        onClick = { onNavigate(Destination.SystemDiagnostics) },
                    )
                }
            }
        }
    }

    NexioNumberPickerDialog(
        show = showMinutesDialog,
        title = "自定义提前提醒时间",
        initialValue = uiState.remindBeforeMinutes.coerceIn(1, 120),
        range = 1..120,
        label = { "$it 分钟" },
        onConfirm = { mins -> viewModel.updateRemindBeforeMinutes(mins) },
        onDismiss = { showMinutesDialog = false },
    )
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    grantedText: String = "已授权",
    deniedText: String = "未授权",
    requestActionText: String = "去申请",
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            NexioText(
                text = label,
                style = NexioTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.onSurface,
            )
            NexioText(
                text = if (granted) grantedText else deniedText,
                style = NexioTheme.textStyles.footnote1,
                color = if (granted) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.error
                },
            )
        }
        if (!granted) {
            Box(
                modifier = Modifier
                    .clip(ContinuousRoundedRectangle(10.dp))
                    .background(NexioTheme.colorScheme.surfaceContainer)
                    .pressSpringClickable(
                        pressedScale = 0.94f,
                        hapticOnClick = true,
                        onClick = onRequest,
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = requestActionText,
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.primary,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(ContinuousRoundedRectangle(10.dp))
                    .background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f))
                    .pressSpringClickable(
                        pressedScale = 0.94f,
                        hapticOnClick = true,
                        onClick = onOpenSettings,
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = "设置",
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun PermissionGuideRow(
    label: String,
    summary: String,
    actionText: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            NexioText(
                text = label,
                style = NexioTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.onSurface,
            )
            NexioText(
                text = summary,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Box(
            modifier = Modifier
                .clip(ContinuousRoundedRectangle(10.dp))
                .background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f))
                .pressSpringClickable(
                    pressedScale = 0.94f,
                    hapticOnClick = true,
                    onClick = onClick,
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = actionText,
                style = NexioTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun RemindPresetPill(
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
        label = "presetPillBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.onPrimary
        } else {
            NexioTheme.colorScheme.onSurface
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "presetPillFg",
    )
    Box(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(10.dp))
            .background(bg)
            .pressSpringClickable(
                pressedScale = 0.94f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
        )
    }
}
