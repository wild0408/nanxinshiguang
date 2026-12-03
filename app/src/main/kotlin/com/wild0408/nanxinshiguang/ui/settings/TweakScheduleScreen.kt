package com.wild0408.nanxinshiguang.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.data.repository.CourseTableRepository
import com.wild0408.nanxinshiguang.tool.AppStrings
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioDatePickerDialog
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.quickactions.TweakScheduleViewModel
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TweakScheduleScreen(
    onBack: () -> Unit,
    viewModel: TweakScheduleViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pickingFromDate by remember { mutableStateOf(false) }
    var pickingToDate by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let {
            ToastManager.show(AppStrings.get(it.resource, *it.args.toTypedArray()))
            viewModel.resetMessages()
        }
        uiState.successMessage?.let {
            ToastManager.show(AppStrings.get(it.resource, *it.args.toTypedArray()))
            viewModel.resetMessages()
        }
    }

    DocumentPageScaffold(
        title = "一键调课",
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
            item(key = "mode_and_table") {
                SmallTitle(text = "调课配置")
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (uiState.allCourseTables.isNotEmpty()) {
                        OverlayDropdownMenu(
                            title = "目标课表",
                            entry = DropdownEntry(
                                items = uiState.allCourseTables.map { table ->
                                    DropdownItem(
                                        text = table.name,
                                        selected = uiState.selectedCourseTable?.id == table.id,
                                        onClick = { viewModel.onCourseTableSelected(table) },
                                    )
                                },
                            ),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NexioText(
                            text = "调课模式",
                            style = NexioTheme.textStyles.body1,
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
                            CourseTableRepository.TweakMode.entries.forEach { mode ->
                                val selected = uiState.tweakMode == mode
                                val bg by animateColorAsState(
                                    targetValue = if (selected) NexioTheme.colorScheme.primary else Color.Transparent,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "tweakModeBg",
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (selected) {
                                        NexioTheme.colorScheme.onPrimary
                                    } else {
                                        NexioTheme.colorScheme.onSurfaceVariantSummary
                                    },
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "tweakModeFg",
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bg)
                                        .pressSpringClickable(
                                            pressedScale = 0.96f,
                                            hapticOnClick = true,
                                            onClick = { viewModel.onTweakModeChanged(mode) },
                                        )
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    NexioText(
                                        text = when (mode) {
                                            CourseTableRepository.TweakMode.MERGE -> "合并"
                                            CourseTableRepository.TweakMode.OVERWRITE -> "覆盖"
                                            CourseTableRepository.TweakMode.EXCHANGE -> "交换"
                                        },
                                        style = NexioTheme.textStyles.footnote1,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = fg,
                                    )
                                }
                            }
                        }
                        AnimatedContent(
                            targetState = uiState.tweakMode,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tweakModeDesc",
                        ) { mode ->
                            NexioText(
                                text = when (mode) {
                                    CourseTableRepository.TweakMode.MERGE -> "将源日期的课程追加合并到目标日期，保留目标日期原有课程。"
                                    CourseTableRepository.TweakMode.OVERWRITE -> "用源日期的课程替换目标日期原有课程。"
                                    CourseTableRepository.TweakMode.EXCHANGE -> "互换源日期与目标日期两天的全部课程安排。"
                                },
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            item(key = "date_pickers") {
                SmallTitle(text = "日期对照（轻触日期可滚轮跳转）")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TweakDateStepperRow(
                            roleLabel = "源日期",
                            date = uiState.fromDate,
                            courseCount = uiState.fromCourses.size,
                            onPrev = { viewModel.onFromDateSelected(uiState.fromDate.minus(1, DateTimeUnit.DAY)) },
                            onNext = { viewModel.onFromDateSelected(uiState.fromDate.plus(1, DateTimeUnit.DAY)) },
                            onPickDate = { pickingFromDate = true },
                        )

                        // 中间流向指示
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = if (uiState.tweakMode == CourseTableRepository.TweakMode.EXCHANGE) "⇅" else "↓",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NexioTheme.colorScheme.primary,
                                )
                            }
                        }

                        TweakDateStepperRow(
                            roleLabel = "目标日期",
                            date = uiState.toDate,
                            courseCount = uiState.toCourses.size,
                            onPrev = { viewModel.onToDateSelected(uiState.toDate.minus(1, DateTimeUnit.DAY)) },
                            onNext = { viewModel.onToDateSelected(uiState.toDate.plus(1, DateTimeUnit.DAY)) },
                            onPickDate = { pickingToDate = true },
                        )

                        NexioTextButton(
                            text = "执行调课",
                            onClick = { viewModel.moveCourses() },
                            primary = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }

    NexioDatePickerDialog(
        show = pickingFromDate,
        title = "选择源日期",
        initialDate = uiState.fromDate,
        onConfirm = { viewModel.onFromDateSelected(it) },
        onDismiss = { pickingFromDate = false },
    )

    NexioDatePickerDialog(
        show = pickingToDate,
        title = "选择目标日期",
        initialDate = uiState.toDate,
        onConfirm = { viewModel.onToDateSelected(it) },
        onDismiss = { pickingToDate = false },
    )
}

@Composable
private fun TweakDateStepperRow(
    roleLabel: String,
    date: LocalDate,
    courseCount: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPickDate: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NexioTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DateStepperIconButton(
            icon = NexioIcons.ChevronBackward,
            contentDescription = "前一天",
            onClick = onPrev,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .pressSpringClickable(
                    pressedScale = 0.97f,
                    hapticOnClick = true,
                    onClick = onPickDate,
                )
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NexioText(
                text = roleLabel,
                style = NexioTheme.textStyles.footnote2,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            AnimatedContent(
                targetState = date to courseCount,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "tweakDateContent",
            ) { (d, count) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NexioText(
                        text = "${d.year}-${d.month.number.toString().padStart(2, '0')}-${d.day.toString().padStart(2, '0')} ${formatChineseWeekday(d.dayOfWeek)}",
                        style = NexioTheme.textStyles.body1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = if (count > 0) "共 $count 节课" else "当日无课",
                        style = NexioTheme.textStyles.footnote1,
                        color = if (count > 0) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        DateStepperIconButton(
            icon = NexioIcons.ChevronForward,
            contentDescription = "后一天",
            onClick = onNext,
        )
    }
}

@Composable
private fun DateStepperIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(NexioTheme.colorScheme.surface)
            .pressSpringClickable(
                pressedScale = 0.90f,
                hapticOnClick = true,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun formatChineseWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}
