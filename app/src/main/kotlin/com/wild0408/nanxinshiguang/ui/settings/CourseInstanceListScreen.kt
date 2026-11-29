package com.wild0408.nanxinshiguang.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.course.CourseInstanceListViewModel
import org.koin.compose.viewmodel.koinViewModel

private val ChineseDays = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun CourseInstanceListScreen(
    courseName: String,
    onBack: () -> Unit,
    onNavigate: (Destination) -> Unit,
    viewModel: CourseInstanceListViewModel = koinViewModel(),
) {
    LaunchedEffect(courseName) {
        viewModel.initCourseName(courseName)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val instances by viewModel.courseInstances.collectAsStateWithLifecycle()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    DocumentPageScaffold(
        title = if (uiState.isSelectionMode) "已选 ${uiState.selectedCourseIds.size} 项" else courseName,
        onBack = {
            if (uiState.isSelectionMode) viewModel.toggleSelectionMode() else onBack()
        },
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            if (uiState.isSelectionMode && uiState.selectedCourseIds.isNotEmpty()) {
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    backdrop = backdrop,
                    icon = NexioIcons.Delete,
                    contentDescription = "删除选中",
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
            } else {
                IconButton(
                    onClick = { viewModel.toggleSelectionMode() },
                    backdrop = backdrop,
                    icon = NexioIcons.Edit,
                    contentDescription = "多选管理",
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
            }
        },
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "instances_header") {
                SmallTitle(
                    text = if (uiState.isSelectionMode) {
                        "轻触卡片勾选要删除的时段"
                    } else {
                        "共 ${instances.size} 个上课时段 · 轻触编辑"
                    },
                )
            }

            items(instances, key = { it.course.id }) { item ->
                val c = item.course
                val isSelected = uiState.selectedCourseIds.contains(c.id)
                val primary = NexioTheme.colorScheme.primary
                val borderColor by animateColorAsState(
                    targetValue = if (uiState.isSelectionMode && isSelected) primary.copy(alpha = 0.55f) else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "instanceBorder",
                )
                val dayLabel = "周${ChineseDays.getOrElse(c.day - 1) { c.day.toString() }}"
                val timeLabel = if (c.isCustomTime && !c.customStartTime.isNullOrBlank()) {
                    "${c.customStartTime}-${c.customEndTime.orEmpty()}"
                } else {
                    val s = c.startSection ?: 1
                    val e = c.endSection ?: s
                    if (s == e) "第 $s 节" else "第 $s-$e 节"
                }
                val weeksCompact = formatCompactWeeks(item.weeks.map { it.weekNumber })

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        )
                        .border(1.5.dp, borderColor, RoundedCornerShape(18.dp))
                        .pressSpringClickable(
                            pressedScale = 0.985f,
                            hapticOnClick = true,
                            onClick = {
                                if (uiState.isSelectionMode) {
                                    viewModel.toggleCourseSelection(c.id)
                                } else {
                                    onNavigate(Destination.AddEditCourse(c.id))
                                }
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiState.isSelectionMode) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) primary
                                        else NexioTheme.colorScheme.surfaceContainer,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                                    exit = fadeOut() + scaleOut(),
                                ) {
                                    NexioText(
                                        text = "✓",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NexioTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(primary.copy(alpha = 0.12f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    NexioText(
                                        text = "$dayLabel $timeLabel",
                                        style = NexioTheme.textStyles.footnote1,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primary,
                                    )
                                }
                                if (c.teacher.isNotBlank()) {
                                    NexioText(
                                        text = c.teacher,
                                        style = NexioTheme.textStyles.body2,
                                        fontWeight = FontWeight.Medium,
                                        color = NexioTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            val metaLine = buildString {
                                if (c.position.isNotBlank()) {
                                    append(c.position.removePrefix("@"))
                                    if (weeksCompact.isNotBlank()) append(" · ")
                                }
                                if (weeksCompact.isNotBlank()) append(weeksCompact)
                            }.ifBlank { "未填写地点与周次" }
                            NexioText(
                                text = metaLine,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (!uiState.isSelectionMode) {
                            Icon(
                                imageVector = NexioIcons.ChevronForward,
                                contentDescription = null,
                                tint = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    NexioConfirmDialog(
        show = showDeleteConfirm,
        title = "删除选中课程",
        summary = "确认删除已选中的 ${uiState.selectedCourseIds.size} 条课程记录吗？",
        onConfirm = { viewModel.deleteSelectedCourses() },
        onDismiss = { showDeleteConfirm = false },
    )
}

private fun formatCompactWeeks(rawWeeks: List<Int>): String {
    val sorted = rawWeeks.distinct().sorted()
    if (sorted.isEmpty()) return ""
    if (sorted.size == 1) return "第 ${sorted.first()} 周"

    // 检查是否全为单周或全为双周（且步长为 2）
    val isStep2 = sorted.size >= 3 && sorted.zipWithNext().all { (a, b) -> b - a == 2 }
    if (isStep2) {
        val tag = if (sorted.first() % 2 == 1) "单周" else "双周"
        return "第 ${sorted.first()}–${sorted.last()} 周（$tag）"
    }

    val ranges = mutableListOf<String>()
    var start = sorted.first()
    var prev = start
    for (i in 1 until sorted.size) {
        val cur = sorted[i]
        if (cur == prev + 1) {
            prev = cur
        } else {
            ranges.add(if (start == prev) "$start" else "$start–$prev")
            start = cur
            prev = cur
        }
    }
    ranges.add(if (start == prev) "$start" else "$start–$prev")
    return "第 ${ranges.joinToString("、")} 周"
}
