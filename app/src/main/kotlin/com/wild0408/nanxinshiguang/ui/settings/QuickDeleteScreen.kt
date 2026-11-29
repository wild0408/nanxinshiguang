package com.wild0408.nanxinshiguang.ui.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.tool.AppStrings
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.quickactions.QuickDeleteViewModel
import org.koin.compose.viewmodel.koinViewModel

private val DayShortLabels = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun QuickDeleteScreen(
    onBack: () -> Unit,
    viewModel: QuickDeleteViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showConfirm by remember { mutableStateOf(false) }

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
                SmallTitle(text = "按星期筛选（已选 ${uiState.selectedDays.size} 天）")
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
                            DayShortLabels.forEachIndexed { idx, label ->
                                val dayNum = idx + 1
                                val selected = uiState.selectedDays.contains(dayNum)
                                FilterGridCell(
                                    label = label,
                                    selected = selected,
                                    onClick = { viewModel.toggleDay(dayNum) },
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
                                onClick = { viewModel.selectAllDays() },
                            )
                            CompactFilterChip(
                                text = "清空条件",
                                onClick = { viewModel.clearWeeksAndDays() },
                            )
                        }
                    }
                }
            }

            item(key = "weeks_grid") {
                SmallTitle(text = "按周次筛选（已选 ${uiState.selectedWeeks.size} 周）")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (1..20).chunked(5).forEach { rowWeeks ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowWeeks.forEach { week ->
                                    FilterGridCell(
                                        label = "$week",
                                        selected = uiState.selectedWeeks.contains(week),
                                        onClick = { viewModel.toggleWeek(week) },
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
                            text = if (uiState.affectedCourses.isEmpty()) {
                                "选择上方星期与周次，下方将实时预览受影响的课程记录"
                            } else {
                                "已匹配 ${uiState.affectedCourses.size} 条课程周次记录"
                            },
                            style = NexioTheme.textStyles.footnote1,
                            color = if (uiState.affectedCourses.isNotEmpty()) {
                                NexioTheme.colorScheme.error
                            } else {
                                NexioTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                        NexioTextButton(
                            text = "删除匹配的 ${uiState.affectedCourses.size} 条课程",
                            onClick = { showConfirm = true },
                            enabled = uiState.affectedCourses.isNotEmpty() && !uiState.isLoading,
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (uiState.affectedCourses.isNotEmpty()) {
                item(key = "preview_title") {
                    SmallTitle(text = "受影响课程预览（${uiState.affectedCourses.size}）")
                }
                items(
                    uiState.affectedCourses,
                    key = { "${it.courseWithWeeks.course.id}_${it.targetWeek}" },
                ) { item ->
                    val c = item.courseWithWeeks.course
                    val dayText = DayShortLabels.getOrElse(c.day - 1) { c.day.toString() }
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
                                text = c.name,
                                style = NexioTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            NexioText(
                                text = "第${item.targetWeek}周 · 周$dayText ${c.startSection ?: 1}-${c.endSection ?: 1}节",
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
        summary = "将删除 ${uiState.affectedCourses.size} 条受影响课程的对应周次记录，是否继续？",
        onConfirm = { viewModel.executeDelete() },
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
            .clip(RoundedCornerShape(10.dp))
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
            .clip(RoundedCornerShape(10.dp))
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
