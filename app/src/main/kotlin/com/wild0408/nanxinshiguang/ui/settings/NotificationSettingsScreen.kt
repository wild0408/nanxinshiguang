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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.AutoControlMode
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

    DocumentPageScaffold(
        title = stringResource(R.string.item_course_reminder),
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
            item(key = "basic_reminder") {
                SmallTitle(text = stringResource(R.string.item_course_reminder))
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        checked = uiState.reminderEnabled,
                        onCheckedChange = viewModel::updateReminderEnabled,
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
                            viewModel.updateAutoMode(enabled, uiState.autoControlMode)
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
