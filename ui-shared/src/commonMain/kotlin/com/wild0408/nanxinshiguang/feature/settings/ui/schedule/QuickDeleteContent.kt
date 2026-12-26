package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.haooz.softglass.shape.ContinuousRoundedRectangle

private val QuickDeleteDayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

@Immutable
data class QuickDeletePreviewItem(
    val key: String,
    val courseName: String,
    val targetWeek: Int,
    val day: Int,
    val startSection: Int,
    val endSection: Int,
)

@Immutable
data class QuickDeleteContentState(
    val selectedDays: Set<Int> = emptySet(),
    val selectedWeeks: Set<Int> = emptySet(),
    val affectedCourses: List<QuickDeletePreviewItem> = emptyList(),
    val isLoading: Boolean = false,
    val totalWeeks: Int = 20,
)

@Immutable
data class QuickDeleteContentActions(
    val onToggleDay: (Int) -> Unit = {},
    val onSelectAllDays: () -> Unit = {},
    val onClearFilters: () -> Unit = {},
    val onToggleWeek: (Int) -> Unit = {},
    val onExecuteDelete: () -> Unit = {},
)

@Composable
fun QuickDeleteContent(
    state: QuickDeleteContentState,
    actions: QuickDeleteContentActions,
    onBack: () -> Unit,
) {
    var showConfirm by remember { mutableStateOf(false) }

    DocumentPageScaffold(
        title = "快捷批量删除",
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
            item(key = "days_filter") {
                SmallTitle(text = "按星期筛选（已选 ${state.selectedDays.size} 天）")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            QuickDeleteDayLabels.forEachIndexed { idx, label ->
                                val dayNum = idx + 1
                                val selected = state.selectedDays.contains(dayNum)
                                FilterGridCell(
                                    label = label,
                                    selected = selected,
                                    onClick = { actions.onToggleDay(dayNum) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CompactFilterChip(
                                text = "全选星期",
                                onClick = actions.onSelectAllDays,
                            )
                            CompactFilterChip(
                                text = "清空条件",
                                onClick = actions.onClearFilters,
                            )
                        }
                    }
                }
            }

            item(key = "weeks_grid") {
                SmallTitle(text = "按周次筛选（已选 ${state.selectedWeeks.size} 周）")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (1..state.totalWeeks).chunked(5).forEach { rowWeeks ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowWeeks.forEach { week ->
                                    FilterGridCell(
                                        label = "$week",
                                        selected = state.selectedWeeks.contains(week),
                                        onClick = { actions.onToggleWeek(week) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "delete_action") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioText(
                            text = if (state.affectedCourses.isEmpty()) {
                                "选择上方星期与周次，下方将实时预览受影响的课程记录"
                            } else {
                                "已匹配 ${state.affectedCourses.size} 条课程周次记录"
                            },
                            style = NexioTheme.textStyles.footnote1,
                            color = if (state.affectedCourses.isNotEmpty()) {
                                NexioTheme.colorScheme.error
                            } else {
                                NexioTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                        NexioTextButton(
                            text = "删除匹配的 ${state.affectedCourses.size} 条课程",
                            onClick = { showConfirm = true },
                            enabled = state.affectedCourses.isNotEmpty() && !state.isLoading,
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (state.affectedCourses.isNotEmpty()) {
                item(key = "preview_title") {
                    SmallTitle(text = "受影响课程预览（${state.affectedCourses.size}）")
                }
                items(state.affectedCourses, key = { it.key }) { item ->
                    val dayText = QuickDeleteDayLabels.getOrElse(item.day - 1) { item.day.toString() }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = item.courseName,
                                style = NexioTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            NexioText(
                                text = "第${item.targetWeek}周 · 周$dayText " +
                                    if (item.startSection > 0) "${item.startSection}-${item.endSection}节" else "自定义时间",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }
    }

    NexioConfirmDialog(
        show = showConfirm,
        title = "确认批量删除",
        summary = "将删除 ${state.affectedCourses.size} 条受影响课程的对应周次记录，是否继续？",
        onConfirm = actions.onExecuteDelete,
        onDismiss = { showConfirm = false },
    )
}

@Composable
private fun FilterGridCell(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.primary
        } else {
            NexioTheme.colorScheme.surfaceContainer
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "filterCellBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.onPrimary
        } else {
            NexioTheme.colorScheme.onSurface
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "filterCellFg",
    )
    Box(
        modifier = modifier
            .clip(ContinuousRoundedRectangle(10.dp))
            .background(bg)
            .pressSpringClickable(
                pressedScale = 0.93f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
        )
    }
}

@Composable
private fun CompactFilterChip(
    text: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(10.dp))
            .background(NexioTheme.colorScheme.surfaceContainer)
            .pressSpringClickable(
                pressedScale = 0.94f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}
