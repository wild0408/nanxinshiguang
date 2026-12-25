package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioDatePickerDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

enum class SharedTweakMode {
    MERGE,
    OVERWRITE,
    EXCHANGE,
}

@Immutable
data class TweakScheduleContentState(
    val courseTables: List<CourseTableSummaryItem>,
    val selectedCourseTableId: String?,
    val tweakMode: SharedTweakMode,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val fromCourseCount: Int,
    val toCourseCount: Int,
)

@Immutable
data class TweakScheduleContentActions(
    val onCourseTableSelected: (tableId: String) -> Unit = {},
    val onTweakModeChanged: (SharedTweakMode) -> Unit = {},
    val onFromDateSelected: (LocalDate) -> Unit = {},
    val onToDateSelected: (LocalDate) -> Unit = {},
    val onMoveCourses: () -> Unit = {},
)

@Composable
fun TweakScheduleContent(
    state: TweakScheduleContentState,
    actions: TweakScheduleContentActions,
    onBack: () -> Unit,
) {
    var pickingFromDate by remember { mutableStateOf(false) }
    var pickingToDate by remember { mutableStateOf(false) }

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
                    if (state.courseTables.isNotEmpty()) {
                        OverlayDropdownMenu(
                            title = "目标课表",
                            entry = DropdownEntry(
                                items = state.courseTables.map { table ->
                                    DropdownItem(
                                        text = table.name,
                                        selected = state.selectedCourseTableId == table.id,
                                        onClick = { actions.onCourseTableSelected(table.id) },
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
                        val modes = SharedTweakMode.entries
                        NexioSegmentedControl(
                            options = modes.map { mode ->
                                NexioSegmentedOption(
                                    label = when (mode) {
                                        SharedTweakMode.MERGE -> "合并"
                                        SharedTweakMode.OVERWRITE -> "覆盖"
                                        SharedTweakMode.EXCHANGE -> "交换"
                                    },
                                )
                            },
                            selectedIndex = modes.indexOf(state.tweakMode).coerceAtLeast(0),
                            onSelect = { idx -> modes.getOrNull(idx)?.let(actions.onTweakModeChanged) },
                        )
                        AnimatedContent(
                            targetState = state.tweakMode,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tweakModeDesc",
                        ) { mode ->
                            NexioText(
                                text = when (mode) {
                                    SharedTweakMode.MERGE -> "将源日期的课程追加合并到目标日期，保留目标日期原有课程。"
                                    SharedTweakMode.OVERWRITE -> "用源日期的课程替换目标日期原有课程。"
                                    SharedTweakMode.EXCHANGE -> "互换源日期与目标日期两天的全部课程安排。"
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
                            date = state.fromDate,
                            courseCount = state.fromCourseCount,
                            onPrev = { actions.onFromDateSelected(state.fromDate.minus(1, DateTimeUnit.DAY)) },
                            onNext = { actions.onFromDateSelected(state.fromDate.plus(1, DateTimeUnit.DAY)) },
                            onPickDate = { pickingFromDate = true },
                        )

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(ContinuousCapsule)
                                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = if (state.tweakMode == SharedTweakMode.EXCHANGE) "⇅" else "↓",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NexioTheme.colorScheme.primary,
                                )
                            }
                        }

                        TweakDateStepperRow(
                            roleLabel = "目标日期",
                            date = state.toDate,
                            courseCount = state.toCourseCount,
                            onPrev = { actions.onToDateSelected(state.toDate.minus(1, DateTimeUnit.DAY)) },
                            onNext = { actions.onToDateSelected(state.toDate.plus(1, DateTimeUnit.DAY)) },
                            onPickDate = { pickingToDate = true },
                        )

                        NexioTextButton(
                            text = "执行调课",
                            onClick = actions.onMoveCourses,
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
        initialDate = state.fromDate,
        onConfirm = actions.onFromDateSelected,
        onDismiss = { pickingFromDate = false },
    )

    NexioDatePickerDialog(
        show = pickingToDate,
        title = "选择目标日期",
        initialDate = state.toDate,
        onConfirm = actions.onToDateSelected,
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
            .clip(ContinuousRoundedRectangle(14.dp))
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
                .clip(ContinuousRoundedRectangle(10.dp))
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
                        text = "${d.year}-${d.month.number.toString().padStart(2, '0')}-${d.day.toString().padStart(2, '0')} ${formatChineseWeekdayLabel(d.dayOfWeek)}",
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
            .clip(ContinuousCapsule)
            .background(NexioTheme.colorScheme.surface)
            .pressSpringClickable(
                pressedScale = 0.90f,
                hapticOnClick = true,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        NexioIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun formatChineseWeekdayLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}
