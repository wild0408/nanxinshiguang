package com.wild0408.nanxinshiguang.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.AutoControlMode
import com.wild0408.nanxinshiguang.service.CourseAlarmReceiver
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioNumberPickerDialog
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.notification.NotificationSettingsViewModel
import org.koin.compose.viewmodel.koinViewModel

private val PresetRemindMinutes = listOf(5, 10, 15, 20, 30)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showMinutesDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasRequestedNotification by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.updateNotificationStatus(granted)
        if (granted) {
            viewModel.updateReminderEnabled(true)
        } else if (hasRequestedNotification) {
            // 已请求过但仍未授权，说明被永久拒绝，跳系统设置页
            openAppNotificationSettings(context)
        }
    }

    // 申请通知权限：首次弹系统框，已被永久拒绝则跳设置页
    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            viewModel.updateReminderEnabled(true)
            return
        }
        val alreadyGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (alreadyGranted) {
            viewModel.updateReminderEnabled(true)
            return
        }
        hasRequestedNotification = true
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // 开启上课自动化前检查勿扰与精确闹钟权限，缺失则跳对应设置页
    fun requestAutoModePermission(enabled: Boolean, mode: AutoControlMode) {
        if (!enabled) {
            viewModel.updateAutoMode(false, mode)
            return
        }
        val hasDnd = (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
            ?.isNotificationPolicyAccessGranted == true
        if (!hasDnd) {
            openDndSettings(context)
            return
        }
        val hasExactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.canScheduleExactAlarms() == true
        } else {
            true
        }
        if (!hasExactAlarm) {
            openExactAlarmSettings(context)
            return
        }
        viewModel.updateAutoMode(true, mode)
    }

    // 发送一条测试课程通知：走真实 CourseAlarmReceiver 链路，样式与正式课程提醒一致
    fun sendTestNotification() {
        // 先清掉上一轮测试通知，避免旧内容干扰对比
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
            ?.cancel(CourseAlarmReceiver.REMINDER_NOTIFICATION_ID)

        val now = java.time.LocalTime.now()
        val startTime = now.toString().take(5)
        val endTime = now.plusMinutes(45).toString().take(5)
        val intent = Intent(context, CourseAlarmReceiver::class.java).apply {
            action = "com.wild0408.nanxinshiguang.ACTION_COURSE_REMIND"
            putExtra(CourseAlarmReceiver.EXTRA_ALARM_SLOT_ID, CourseAlarmReceiver.REMINDER_NOTIFICATION_ID)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_ID, "test-course-reminder")
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_NAME, "测试课程")
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_POSITION, "明德楼 N101")
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_TEACHER, "张老师")
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_START_TIME, startTime)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_END_TIME, endTime)
        }
        context.sendBroadcast(intent)
        ToastManager.show("测试课程通知已发送")
    }

    // 读取当前权限状态并回填到 ViewModel
    fun refreshPermissions() {
        val hasNotification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        viewModel.updateNotificationStatus(hasNotification)

        val hasExactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.canScheduleExactAlarms() == true
        } else {
            true
        }
        viewModel.updateExactAlarmStatus(hasExactAlarm)

        val hasDnd = (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
            ?.isNotificationPolicyAccessGranted == true
        viewModel.updateDndPermissionStatus(hasDnd)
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
            TextButton(
                text = "测试通知",
                onClick = { sendTestNotification() },
                backdrop = backdrop,
                modifier = Modifier.width(180.dp),
            )
        },
        fabAlignment = Alignment.BottomCenter,
        fabPadding = PaddingValues(bottom = 32.dp),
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
            item(key = "basic_reminder") {
                SmallTitle(text = stringResource(R.string.item_course_reminder))
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = uiState.reminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                requestNotificationPermission()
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

                            SwitchPreference(
                                checked = uiState.compatWearableSync,
                                onCheckedChange = viewModel::updateCompatWearableSync,
                                title = "穿戴设备兼容同步",
                                summary = "关闭 Ongoing 以便手环/手表抓取通知",
                            )
                        }
                    }
                }
            }

            item(key = "auto_mode") {
                SmallTitle(text = "上课自动化")
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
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
                                    .clip(RoundedCornerShape(14.dp))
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
                                            .clip(RoundedCornerShape(10.dp))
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
                        }
                    }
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
                SmallTitle(text = "权限状态")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PermissionStatusRow(
                            label = "通知权限",
                            granted = uiState.notificationStatus,
                            onRequest = { requestNotificationPermission() },
                            onOpenSettings = { openAppNotificationSettings(context) },
                        )
                        PermissionStatusRow(
                            label = "精确闹钟权限",
                            granted = uiState.exactAlarmStatus,
                            onRequest = { openExactAlarmSettings(context) },
                            onOpenSettings = { openExactAlarmSettings(context) },
                        )
                        PermissionStatusRow(
                            label = "勿扰权限",
                            granted = uiState.dndPermissionStatus,
                            onRequest = { openDndSettings(context) },
                            onOpenSettings = { openDndSettings(context) },
                        )
                    }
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
                text = if (granted) "已授权" else "未授权",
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
                    .clip(RoundedCornerShape(10.dp))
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
                    text = "去申请",
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.primary,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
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

private fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
    }
    context.startActivity(intent)
}

private fun openExactAlarmSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .setData(Uri.fromParts("package", context.packageName, null))
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
    }
    context.startActivity(intent)
}

private fun openDndSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    context.startActivity(intent)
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
            .clip(RoundedCornerShape(10.dp))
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
