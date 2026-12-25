package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownImpl
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaypopup.OverlayPopup
import com.haooz.nexioui.overlaypopup.PopupAlignment
import com.haooz.nexioui.overlaypopup.PopupColumn
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.rememberDropdownMenuColors
import com.wild0408.nanxinshiguang.core.ui.components.withTabularNumbers
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapQueryMatcher
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.data.DualColor
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_add
import com.wild0408.nanxinshiguang.uishared.resources.action_more
import com.wild0408.nanxinshiguang.uishared.resources.exam_badge_short
import com.wild0408.nanxinshiguang.uishared.resources.exam_detail_title
import com.wild0408.nanxinshiguang.uishared.resources.item_course_table_conversion
import com.wild0408.nanxinshiguang.uishared.resources.item_manage_course_tables
import com.wild0408.nanxinshiguang.uishared.resources.item_style_settings
import com.wild0408.nanxinshiguang.uishared.resources.nav_today_schedule
import com.wild0408.nanxinshiguang.uishared.resources.status_current_week_format
import com.wild0408.nanxinshiguang.uishared.resources.text_no_courses_today
import com.wild0408.nanxinshiguang.uishared.resources.title_semester_ended
import com.wild0408.nanxinshiguang.uishared.resources.title_semester_not_set
import com.wild0408.nanxinshiguang.uishared.resources.title_vacation
import kotlinx.coroutines.delay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import com.haooz.softglass.shape.ContinuousCapsule

internal val OngoingGreen = Color(0xFF2E9E5B)
internal val TodayExamAccentLight = Color(0xFFD97706)
internal val TodayExamAccentDark = Color(0xFFF59E0B)
internal val TodayExamBadgeBg = Color(0xFFE05A47)

@Composable
fun TodayScheduleContent(
    uiState: TodayScheduleUiState,
    courseColorMaps: List<DualColor>,
    dailyQuote: DailyQuote?,
    nextSoonExam: UpcomingExamBanner?,
    contentBackdrop: LayerBackdrop,
    actions: TodayScheduleActions,
    tabReselectTrigger: Int = 0,
    showQuickMenuButton: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    var showQuickMenu by remember { mutableStateOf(false) }
    var selectedExam by remember { mutableStateOf<ExamRecord?>(null) }

    var nowTime by remember {
        mutableStateOf(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time)
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time
        }
    }

    val surfaceColor = NexioTheme.colorScheme.surface
    val listState = rememberLazyListState()
    val backdropRecordKey = remember(
        surfaceColor.value,
        uiState,
        courseColorMaps,
        dailyQuote,
        nextSoonExam,
        nowTime,
    ) {
        listOf(surfaceColor.value, uiState, courseColorMaps, dailyQuote, nextSoonExam, nowTime)
    }
    val listScrollRecordPredicate = remember(listState) {
        var lastIdx = Int.MIN_VALUE
        var lastOff = Int.MIN_VALUE
        {
            val idx = listState.firstVisibleItemIndex
            val off = listState.firstVisibleItemScrollOffset
            (idx != lastIdx || off != lastOff).also {
                lastIdx = idx
                lastOff = off
            }
        }
    }

    MainTabScaffold(
        title = stringResource(Res.string.nav_today_schedule),
        contentBackdrop = contentBackdrop,
        backdropRecordKey = backdropRecordKey,
        extraMustRecord = listScrollRecordPredicate,
        endAction = if (showQuickMenuButton) {
            { backdropAlpha, shadowAlpha, backdrop ->
                val menuBackdrop = if (NexioMaterial.isNone()) {
                    null
                } else {
                    LocalOverlayDialogBackdrop.current ?: contentBackdrop
                }
                val menuColors = rememberDropdownMenuColors(useGlass = menuBackdrop != null)
                val buttonDiameterPx = with(LocalDensity.current) { 42.dp.roundToPx() }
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
                        text = stringResource(Res.string.action_add),
                        onClick = actions.onOpenAddCourse,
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

                Box {
                    IconButton(
                        onClick = { showQuickMenu = true },
                        backdrop = backdrop,
                        icon = NexioIcons.More,
                        contentDescription = stringResource(Res.string.action_more),
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (menuFullyDismissed) 1f else 0f
                        },
                    )
                    OverlayPopup(
                        show = showQuickMenu,
                        alignment = PopupAlignment.End,
                        anchorOffsetX = 0.dp,
                        anchorOffsetY = 0.dp,
                        onDismissRequest = { showQuickMenu = false },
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
                                        showQuickMenu = false
                                        item.onClick?.invoke()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            null
        },
    ) { contentPadding, scrollBehavior, _ ->
        LaunchedEffect(tabReselectTrigger) {
            if (tabReselectTrigger > 0) {
                scrollBehavior.state.heightOffset = 0f
                listState.animateScrollToItem(0)
            }
        }

        when (uiState) {
            TodayScheduleUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is TodayScheduleUiState.Success -> {
                val isDark = NexioTheme.isDark
                val phases = remember(uiState.courses, nowTime) {
                    uiState.courses.map { course -> course.phaseAt(nowTime) }
                }
                val ongoingIdx = phases.indexOfFirst { it == TodayCoursePhase.ONGOING }
                val upcomingIdx = phases.indexOfFirst { it == TodayCoursePhase.UPCOMING }
                val remainingCount = phases.count { it != TodayCoursePhase.FINISHED }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEdge(listState, scrollBehavior, overscroll = false)
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = contentPadding.calculateTopPadding() + 6.dp,
                        bottom = contentPadding.calculateBottomPadding() + 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "editorial_header") {
                        TodayEditorialHeader(
                            state = uiState,
                            remainingCount = remainingCount,
                        )
                    }

                    if (nextSoonExam != null) {
                        val daysLeft = nextSoonExam.daysLeft
                        item(key = "soon_exam_strip") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {}
                                    .pressSpringClickable(
                                        pressedScale = 0.98f,
                                        hapticOnClick = true,
                                        onClick = actions.onOpenExamSchedule,
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        NexioText(
                                            text = "近期考试 · ${nextSoonExam.courseName}",
                                            style = NexioTheme.textStyles.body2,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        NexioText(
                                            text = "${nextSoonExam.date} ${nextSoonExam.startTime}-${nextSoonExam.endTime}" +
                                                if (nextSoonExam.location.isNotBlank()) " · ${nextSoonExam.location}" else "",
                                            style = NexioTheme.textStyles.footnote1.withTabularNumbers(),
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    NexioText(
                                        text = when (daysLeft) {
                                            0 -> "今天"
                                            1 -> "明天"
                                            else -> "${daysLeft}天后"
                                        },
                                        style = NexioTheme.textStyles.body2.withTabularNumbers(),
                                        fontWeight = FontWeight.Bold,
                                        color = NexioTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 10.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.status == TodayStatus.NoSemesterConfig) {
                        item(key = "no_config") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    NexioText(
                                        text = stringResource(Res.string.title_semester_not_set),
                                        style = NexioTheme.textStyles.title3,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    NexioText(
                                        text = "配置开学日期后，这里会自动呈现每日课程与实时上课进度。",
                                        style = NexioTheme.textStyles.body2,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    NexioTextButton(
                                        text = "前往设置开学日期",
                                        onClick = actions.onOpenSettings,
                                        primary = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    } else if (uiState.courses.isEmpty()) {
                        item(key = "empty_today") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 28.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    NexioText(
                                        text = when (uiState.status) {
                                            TodayStatus.Vacation -> stringResource(Res.string.title_vacation)
                                            TodayStatus.SemesterEnded -> stringResource(Res.string.title_semester_ended)
                                            else -> stringResource(Res.string.text_no_courses_today)
                                        },
                                        style = NexioTheme.textStyles.title2,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    NexioText(
                                        text = "今天没有排课，留一点时间给自己。",
                                        style = NexioTheme.textStyles.body2,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        val focusIdx = if (ongoingIdx >= 0) ongoingIdx else upcomingIdx
                        if (focusIdx >= 0) {
                            item(key = "now_focus") {
                                NowFocusSpotlightCard(
                                    course = uiState.courses[focusIdx],
                                    isOngoing = ongoingIdx >= 0,
                                    nowTime = nowTime,
                                    onOpenLocation = { rawPosition ->
                                        actions.onOpenCampusMap(
                                            CampusMapQueryMatcher.extractCampusBuildingQuery(rawPosition),
                                        )
                                    },
                                    onClickExam = { exam -> selectedExam = exam },
                                )
                            }
                        }

                        itemsIndexed(uiState.courses, key = { _, it -> it.course.id }) { idx, item ->
                            val phase = phases[idx]
                            val dualColor = courseColorMaps.getOrNull(item.course.colorInt)
                            val dotColor = when {
                                item.isExam -> if (isDark) TodayExamAccentDark else TodayExamAccentLight
                                dualColor != null -> if (isDark) dualColor.darkColor else dualColor.lightColor
                                else -> NexioTheme.colorScheme.primary
                            }
                            CleanTimelineCourseItem(
                                item = item,
                                dotColor = dotColor,
                                phase = phase,
                                isFirst = idx == 0,
                                isLast = idx == uiState.courses.lastIndex,
                                onOpenLocation = { rawPosition ->
                                    actions.onOpenCampusMap(
                                        CampusMapQueryMatcher.extractCampusBuildingQuery(rawPosition),
                                    )
                                },
                                onClickExam = { exam -> selectedExam = exam },
                            )
                        }
                    }

                    dailyQuote?.let { quote ->
                        item(key = "daily_quote_footer") {
                            QuietDailyQuoteFooter(
                                quote = quote,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    actions.onRefreshDailyQuote()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    ExamDetailBottomSheet(
        exam = selectedExam,
        onDismiss = { selectedExam = null },
        onNavigateToMap = { q ->
            selectedExam = null
            actions.onOpenCampusMap(q)
        },
        onOpenAllExams = {
            selectedExam = null
            actions.onOpenExamSchedule()
        },
    )
}

@Composable
private fun TodayEditorialHeader(
    state: TodayScheduleUiState.Success,
    remainingCount: Int,
) {
    val weekDayZh = when (state.today.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
    val weekTag = when (state.status) {
        TodayStatus.Normal -> if (state.weekIndex > 0) {
            stringResource(Res.string.status_current_week_format, state.weekIndex)
        } else {
            stringResource(Res.string.exam_detail_title)
        }
        TodayStatus.Vacation -> stringResource(Res.string.title_vacation)
        TodayStatus.SemesterEnded -> stringResource(Res.string.title_semester_ended)
        TodayStatus.NoSemesterConfig -> stringResource(Res.string.title_semester_not_set)
    }
    val rightStatus = when {
        state.courses.isEmpty() -> null
        remainingCount == 0 -> "今日已全部完成"
        else -> "剩余 $remainingCount / ${state.courses.size} 门"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NexioText(
                    text = "${state.today.month.number} 月 ${state.today.day} 日",
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = weekDayZh,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(7.dp))
                        .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = weekTag,
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.primary,
                    )
                }
                rightStatus?.let { status ->
                    NexioText(
                        text = status,
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 12.sp,
                        color = if (remainingCount == 0) OngoingGreen else NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun NowFocusSpotlightCard(
    course: TodayCourseItem,
    isOngoing: Boolean,
    nowTime: LocalTime,
    onOpenLocation: (String) -> Unit,
    onClickExam: (ExamRecord) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val examAccent = if (NexioTheme.isDark) TodayExamAccentDark else TodayExamAccentLight
    val statusColor = when {
        course.isExam && isOngoing -> TodayExamBadgeBg
        course.isExam -> examAccent
        isOngoing -> OngoingGreen
        else -> primary
    }
    val startMin = course.startTime.toMinutesOfDayOrNull()
    val endMin = course.endTime.toMinutesOfDayOrNull()
    val nowMin = nowTime.hour * 60 + nowTime.minute

    val statusText = if (course.isExam) {
        if (isOngoing) {
            val remain = endMin?.let { (it - nowMin).coerceAtLeast(1) }
            if (remain != null) "考试进行中 · 剩余 $remain 分钟" else "考试进行中"
        } else {
            val wait = startMin?.let { (it - nowMin).coerceAtLeast(1) }
            when {
                wait == null -> "即将开考"
                wait < 60 -> "即将开考 · $wait 分钟后"
                else -> "即将开考 · ${wait / 60} 小时 ${wait % 60} 分钟后"
            }
        }
    } else if (isOngoing) {
        val remain = endMin?.let { (it - nowMin).coerceAtLeast(1) }
        if (remain != null) "正在上课 · 剩余 $remain 分钟" else "正在上课"
    } else {
        val wait = startMin?.let { (it - nowMin).coerceAtLeast(1) }
        when {
            wait == null -> "下一节课程"
            wait < 60 -> "下一节 · $wait 分钟后"
            else -> "下一节 · ${wait / 60} 小时 ${wait % 60} 分钟后"
        }
    }

    val rawProgress = if (isOngoing && startMin != null && endMin != null && endMin > startMin) {
        ((nowMin - startMin).toFloat() / (endMin - startMin).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(400),
        label = "lessonProgress",
    )

    val examRecord = course.examRecord
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (examRecord != null) {
                    Modifier.pressSpringClickable(
                        pressedScale = 0.98f,
                        hapticOnClick = true,
                        onClick = { onClickExam(examRecord) },
                    )
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(ContinuousCapsule)
                            .background(statusColor),
                    )
                    NexioText(
                        text = statusText,
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (course.startTime != null && course.endTime != null) {
                    NexioText(
                        text = "${course.startTime}–${course.endTime}",
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (course.isExam) {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(6.dp))
                            .background(TodayExamBadgeBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        NexioText(
                            text = stringResource(Res.string.exam_badge_short),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
                NexioText(
                    text = course.course.name,
                    fontSize = 19.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            val position = course.course.position.trim()
            val teacher = course.course.teacher.trim()
            if (position.isNotBlank() || teacher.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (position.isNotBlank()) {
                        ClassroomLocationBadge(
                            position = position,
                            accentColor = statusColor,
                            onClick = { onOpenLocation(position) },
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    if (teacher.isNotBlank()) {
                        NexioText(
                            text = teacher,
                            fontSize = 13.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }

            if (isOngoing) {
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(ContinuousCapsule)
                        .background(statusColor.copy(alpha = 0.16f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(4.dp)
                            .clip(ContinuousCapsule)
                            .background(statusColor),
                    )
                }
            }
        }
    }
}
