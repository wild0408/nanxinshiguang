package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownImpl
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaypopup.OverlayPopup
import com.haooz.nexioui.overlaypopup.PopupAlignment
import com.haooz.nexioui.overlaypopup.PopupColumn
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioNumberPickerDialog
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.rememberDropdownMenuColors
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamDateUtils
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleMergedBlock
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_add
import com.wild0408.nanxinshiguang.uishared.resources.action_back_to_current_week
import com.wild0408.nanxinshiguang.uishared.resources.action_close
import com.wild0408.nanxinshiguang.uishared.resources.action_edit
import com.wild0408.nanxinshiguang.uishared.resources.action_more
import com.wild0408.nanxinshiguang.uishared.resources.exam_badge_short
import com.wild0408.nanxinshiguang.uishared.resources.exam_detail_title
import com.wild0408.nanxinshiguang.uishared.resources.item_course_table_conversion
import com.wild0408.nanxinshiguang.uishared.resources.item_manage_course_tables
import com.wild0408.nanxinshiguang.uishared.resources.item_style_settings
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WeeklyScheduleQuickMenuActions(
    showQuickMenu: Boolean,
    onShowQuickMenuChange: (Boolean) -> Unit,
    contentBackdrop: LayerBackdrop,
    backdropAlpha: Float,
    shadowAlpha: Float,
    actionShadow: ((Float) -> Modifier)?,
    onBackToCurrentWeek: () -> Unit,
    actions: WeeklyScheduleActions,
) {
    val density = LocalDensity.current
    val menuBackdrop = if (NexioMaterial.isNone()) {
        null
    } else {
        LocalOverlayDialogBackdrop.current ?: contentBackdrop
    }
    val menuColors = rememberDropdownMenuColors(useGlass = menuBackdrop != null)
    val buttonDiameterPx = with(density) { 42.dp.roundToPx() }
    val collapseBtnSize = remember(buttonDiameterPx) {
        IntSize(buttonDiameterPx, buttonDiameterPx)
    }
    var menuFullyDismissed by remember { mutableStateOf(true) }
    LaunchedEffect(showQuickMenu) {
        if (showQuickMenu) {
            withFrameNanos { }
            menuFullyDismissed = false
        }
    }
    val quickMenuItems = listOf(
        DropdownItem(
            text = stringResource(Res.string.action_back_to_current_week),
            onClick = onBackToCurrentWeek,
        ),
        DropdownItem(
            text = stringResource(Res.string.item_course_table_conversion),
            onClick = actions.onOpenConversion,
        ),
        DropdownItem(
            text = stringResource(Res.string.item_style_settings),
            onClick = actions.onOpenStyleSettings,
        ),
        DropdownItem(
            text = stringResource(Res.string.item_manage_course_tables),
            onClick = actions.onOpenManageTables,
        ),
    )

    val glassShadowAlpha = if (actionShadow == null) shadowAlpha else 0f
    Row(
        modifier = actionShadow?.invoke(if (menuFullyDismissed) shadowAlpha else 0f) ?: Modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = { actions.onOpenAddCourse(null) },
            backdrop = contentBackdrop,
            icon = NexioIcons.Add,
            contentDescription = stringResource(Res.string.action_add),
            backdropAlpha = backdropAlpha,
            shadowAlpha = glassShadowAlpha,
        )
        Box {
            IconButton(
                onClick = { onShowQuickMenuChange(true) },
                backdrop = contentBackdrop,
                icon = NexioIcons.More,
                contentDescription = stringResource(Res.string.action_more),
                backdropAlpha = backdropAlpha,
                shadowAlpha = glassShadowAlpha,
                modifier = Modifier.graphicsLayer {
                    alpha = if (menuFullyDismissed) 1f else 0f
                },
            )
            OverlayPopup(
                show = showQuickMenu,
                alignment = PopupAlignment.End,
                anchorOffsetX = 0.dp,
                anchorOffsetY = 0.dp,
                onDismissRequest = { onShowQuickMenuChange(false) },
                onDismissFinished = { menuFullyDismissed = true },
                liquidGlassBackdrop = menuBackdrop,
                collapseSize = collapseBtnSize,
                collapseContent = {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = NexioIcons.More,
                            contentDescription = null,
                            tint = NexioTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
            ) {
                PopupColumn {
                    quickMenuItems.forEachIndexed { idx, item ->
                        DropdownImpl(
                            item = item,
                            optionSize = quickMenuItems.size,
                            isSelected = false,
                            index = idx,
                            dropdownColors = menuColors,
                            onSelectedIndexChange = {
                                onShowQuickMenuChange(false)
                                item.onClick?.invoke()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WeeklyScheduleWeekPickerDialog(
    show: Boolean,
    displayedWeekIndex: Int?,
    currentWeekNumber: Int?,
    totalWeeks: Int,
    semesterStartDate: LocalDate?,
    firstDayOfWeek: Int,
    currentWeekMonday: LocalDate,
    initialWeekPage: Int,
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    NexioNumberPickerDialog(
        show = show,
        title = "跳转周次",
        initialValue = (displayedWeekIndex ?: currentWeekNumber ?: 1).coerceIn(1, totalWeeks.coerceAtLeast(1)),
        range = 1..totalWeeks.coerceAtLeast(1),
        label = { "第 $it 周" },
        onConfirm = { targetWeek ->
            val startDate = semesterStartDate ?: return@NexioNumberPickerDialog
            val targetIso = DayOfWeek(firstDayOfWeek).isoDayNumber
            val startDiff = (startDate.dayOfWeek.isoDayNumber - targetIso + 7) % 7
            val week1Monday = startDate.minus(startDiff, DateTimeUnit.DAY)
            val targetMonday = week1Monday.plus((targetWeek - 1) * 7, DateTimeUnit.DAY)
            val weekDelta = ((targetMonday.toEpochDays() - currentWeekMonday.toEpochDays()) / 7).toInt()
            val targetPage = (initialWeekPage + weekDelta).coerceIn(0, 999)
            onJumpToPage(targetPage)
        },
        onDismiss = onDismiss,
    )
}

@Composable
internal fun WeeklyScheduleCourseDetailSheet(
    selectedBlock: ScheduleMergedBlock?,
    displayedWeekIndex: Int?,
    style: ScheduleGridStyleComposed,
    isDark: Boolean,
    statusBarTop: Dp,
    examRecordsByCourseId: Map<String, ExamRecord>,
    onDismiss: () -> Unit,
    onSelectExam: (ExamRecord) -> Unit,
    onOpenAddCourse: (String?) -> Unit,
) {
    val detailCourses = remember(selectedBlock) {
        if (selectedBlock == null) emptyList()
        else (selectedBlock.clusterCourses.ifEmpty { selectedBlock.courses }).distinctBy { it.id }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BlurBottomSheet(
        show = selectedBlock != null,
        title = when {
            detailCourses.size > 1 -> "课程详情（共 ${detailCourses.size} 门）"
            else -> detailCourses.firstOrNull()?.name ?: "课程详情"
        },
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
                    contentDescription = stringResource(Res.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
        endAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = {
                        onDismiss()
                        onOpenAddCourse(null)
                    },
                    backdrop = backdrop,
                    icon = NexioIcons.Add,
                    contentDescription = stringResource(Res.string.action_add),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        },
    ) {
        val detailScroll = rememberScrollState()
        val viewingWeek = displayedWeekIndex
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .desktopWheelScrollAndBounce()
                .scrollEdge(detailScroll, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(detailScroll)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            detailCourses.forEach { c: ScheduleCourseItem ->
                val isExamItem = ScheduleExamDateUtils.isExamCourseId(c.id)
                val examRecord = if (isExamItem) examRecordsByCourseId[c.id] else null
                val dual = style.courseColorMaps.getOrNull(c.colorInt)
                val accent = when {
                    isExamItem -> WeeklyExamBadgeBg
                    dual != null -> if (isDark) dual.darkColor else dual.lightColor
                    else -> NexioTheme.colorScheme.primary
                }
                val weekNums = c.weeks.sorted()
                val isActiveThisWeek = isExamItem || viewingWeek == null || viewingWeek in weekNums
                val weekSummary = when {
                    isExamItem -> ""
                    weekNums.isEmpty() -> ""
                    weekNums.size == 1 -> "第 ${weekNums.first()} 周"
                    else -> "第 ${weekNums.first()}–${weekNums.last()} 周（共 ${weekNums.size} 周）"
                }
                val timeDesc = if (c.isCustomTime && !c.customStartTime.isNullOrBlank()) {
                    "${c.customStartTime}-${c.customEndTime.orEmpty()}"
                } else {
                    val s = c.startSection ?: 1
                    val e = c.endSection ?: s
                    if (s == e) "第 $s 节" else "第 $s-$e 节"
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isExamItem && examRecord != null) {
                                Modifier.clickable {
                                    onDismiss()
                                    onSelectExam(examRecord)
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(38.dp)
                                .clip(ContinuousRoundedRectangle(2.dp))
                                .background(if (isActiveThisWeek) accent else NexioTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isExamItem) {
                                    Box(
                                        modifier = Modifier
                                            .clip(ContinuousRoundedRectangle(6.dp))
                                            .background(WeeklyExamBadgeBg)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        NexioText(
                                            text = stringResource(Res.string.exam_badge_short),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                    }
                                }
                                NexioText(
                                    text = c.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (!isExamItem) {
                                    val primaryColor = NexioTheme.colorScheme.primary
                                    Box(
                                        modifier = Modifier
                                            .clip(ContinuousRoundedRectangle(6.dp))
                                            .background(
                                                if (isActiveThisWeek) primaryColor.copy(alpha = 0.14f)
                                                else NexioTheme.colorScheme.surfaceContainerHigh,
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        NexioText(
                                            text = if (isActiveThisWeek) "本周" else "非本周",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isActiveThisWeek) primaryColor else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                            val compactMeta = buildList {
                                add(timeDesc)
                                if (weekSummary.isNotBlank()) add(weekSummary)
                                if (c.position.isNotBlank()) add(c.position)
                                if (!isExamItem && c.teacher.isNotBlank()) add(c.teacher)
                            }.joinToString(" · ")
                            NexioText(
                                text = compactMeta,
                                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            c.remark?.takeIf { it.isNotBlank() }?.let { remark ->
                                NexioText(
                                    text = remark,
                                    fontSize = 11.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (isExamItem) {
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(10.dp))
                                    .background(WeeklyExamBadgeBg.copy(alpha = 0.14f))
                                    .clickable(enabled = examRecord != null) {
                                        onDismiss()
                                        examRecord?.let(onSelectExam)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.exam_detail_title),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WeeklyExamBadgeBg,
                                )
                            }
                        } else {
                            val editPrimary = NexioTheme.colorScheme.primary
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(10.dp))
                                    .background(
                                        if (isActiveThisWeek) editPrimary.copy(alpha = 0.14f)
                                        else NexioTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .clickable {
                                        onDismiss()
                                        onOpenAddCourse(c.id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.action_edit),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isActiveThisWeek) editPrimary else NexioTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
