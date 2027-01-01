package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Back
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overscroll.LocalOverScrollState
import com.haooz.nexioui.overscroll.OverScrollState
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.LocalTopBarMaterial
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.GlassEnvironment
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.adaptiveNavBottomReserve
import com.wild0408.nanxinshiguang.core.ui.components.adaptiveNavContentStartReserve
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.rememberScrollRecordPredicate
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformWindowMetrics
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridMode
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleMergedBlock
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_back_to_current_week
import com.wild0408.nanxinshiguang.uishared.resources.status_current_week_format
import com.wild0408.nanxinshiguang.uishared.resources.title_semester_not_set
import com.wild0408.nanxinshiguang.uishared.resources.title_vacation
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Composable
fun WeeklyScheduleContent(
    uiState: WeeklyScheduleContentState,
    contentBackdrop: LayerBackdrop,
    actions: WeeklyScheduleActions,
    hasWallpaper: Boolean = false,
    wallpaperContentKey: Any? = null,
    wallpaperBackground: (@Composable () -> Unit)? = null,
) {
    val style = uiState.style

    SideEffect {
        GlassEnvironment.update(hasWallpaper = hasWallpaper)
    }

    val scrollBehavior = rememberSharedScrollBehavior()
    val scrollState = rememberScrollState()
    val pageOverScroll = remember { OverScrollState() }
    val surfaceColor = NexioTheme.colorScheme.surface
    val isDark = NexioTheme.isDark
    val statusBarTop = rememberPlatformTopSystemBarInset()
    val windowMetrics = rememberPlatformWindowMetrics()
    val bottomReserve = adaptiveNavBottomReserve()
    val navStartReserve = adaptiveNavContentStartReserve()
    var measuredBarHeight by remember { mutableStateOf(56.dp) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var selectedBlock by remember { mutableStateOf<ScheduleMergedBlock?>(null) }
    var selectedExam by remember { mutableStateOf<ExamRecord?>(null) }
    var showQuickMenu by remember { mutableStateOf(false) }
    var showWeekPicker by remember { mutableStateOf(false) }

    val weekdayOrder5 = remember(uiState.firstDayOfWeek) {
        (0 until 5).map { offset -> ((uiState.firstDayOfWeek - 1 + offset) % 7) + 1 }
    }
    val weekdayOrder7 = remember(uiState.firstDayOfWeek) {
        (0 until 7).map { offset -> ((uiState.firstDayOfWeek - 1 + offset) % 7) + 1 }
    }
    val dayColIndexMap5 = remember(weekdayOrder5) {
        weekdayOrder5.withIndex().associate { (idx, day) -> day to idx }
    }
    val dayColIndexMap7 = remember(weekdayOrder7) {
        weekdayOrder7.withIndex().associate { (idx, day) -> day to idx }
    }
    val today = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
    val currentWeekMonday = remember(today, uiState.firstDayOfWeek) {
        val targetIso = DayOfWeek(uiState.firstDayOfWeek).isoDayNumber
        val diff = (today.dayOfWeek.isoDayNumber - targetIso + 7) % 7
        today.minus(diff, DateTimeUnit.DAY)
    }
    val initialWeekPage = 500
    val pagerState = rememberPagerState(initialPage = initialWeekPage, pageCount = { 1000 })
    var lastHapticPage by remember { mutableIntStateOf(initialWeekPage) }
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastHapticPage) {
            lastHapticPage = pagerState.currentPage
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }
    LaunchedEffect(pagerState.settledPage, currentWeekMonday) {
        val targetMonday = currentWeekMonday.plus((pagerState.settledPage - initialWeekPage) * 7, DateTimeUnit.DAY)
        if (targetMonday != uiState.pagerMondayDate) {
            actions.onUpdatePagerDate(targetMonday)
        }
    }
    val displayedMonday by remember(currentWeekMonday) {
        derivedStateOf {
            currentWeekMonday.plus((pagerState.currentPage - initialWeekPage) * 7, DateTimeUnit.DAY)
        }
    }
    val displayedDayOrder by remember(
        uiState.showWeekends,
        uiState.courseCache,
        uiState.currentMergedCourses,
        uiState.pagerMondayDate,
        weekdayOrder5,
        weekdayOrder7,
    ) {
        derivedStateOf {
            if (uiState.showWeekends) {
                weekdayOrder7
            } else {
                val courses = uiState.courseCache[displayedMonday.toString()]
                    ?: if (displayedMonday == uiState.pagerMondayDate) uiState.currentMergedCourses else emptyList()
                if (courses.hasActiveWeekendCourse()) weekdayOrder7 else weekdayOrder5
            }
        }
    }
    val displayedWeekIndex by remember(
        currentWeekMonday,
        uiState.semesterStartDate,
        uiState.firstDayOfWeek,
        uiState.totalWeeks,
    ) {
        derivedStateOf {
            val startDate = uiState.semesterStartDate ?: return@derivedStateOf null
            val targetIso = DayOfWeek(uiState.firstDayOfWeek).isoDayNumber
            val startDiff = (startDate.dayOfWeek.isoDayNumber - targetIso + 7) % 7
            val week1Monday = startDate.minus(startDiff, DateTimeUnit.DAY)
            val days = (displayedMonday.toEpochDays() - week1Monday.toEpochDays()).toInt()
            if (days < 0) return@derivedStateOf null
            val candidate = days / 7 + 1
            if (candidate in 1..uiState.totalWeeks) candidate else null
        }
    }
    val dynamicWeekTitle = when {
        displayedWeekIndex != null -> stringResource(Res.string.status_current_week_format, displayedWeekIndex!!)
        !uiState.isSemesterSet -> stringResource(Res.string.title_semester_not_set)
        else -> stringResource(Res.string.title_vacation)
    }
    val isOnCurrentWeek by remember {
        derivedStateOf { pagerState.currentPage == initialWeekPage }
    }

    var desktopBounceOffset by remember { mutableFloatStateOf(0f) }
    CompositionLocalProvider(LocalOverScrollState provides pageOverScroll) {
        val material = rememberTopBarMaterialState(scrollBehavior)
        CompositionLocalProvider(LocalTopBarMaterial provides material) {
            Box(modifier = Modifier.fillMaxSize()) {
                val baseRecordPredicate = rememberScrollRecordPredicate(
                    scrollBehavior = scrollBehavior,
                    overScrollState = pageOverScroll,
                    extraOffset = desktopBounceOffset,
                )
                val currentCoursesRef = rememberUpdatedState(uiState.courseCache)
                val scheduleRecordPredicate = remember(baseRecordPredicate, scrollState, pagerState) {
                    var lastScroll = Int.MIN_VALUE
                    var lastPager = Float.NaN
                    var lastCacheRef: Any? = null
                    {
                        val baseChanged = baseRecordPredicate()
                        val s = scrollState.value
                        val p = pagerState.currentPage + pagerState.currentPageOffsetFraction
                        val cacheRef = currentCoursesRef.value
                        val changed = baseChanged || s != lastScroll || p != lastPager || cacheRef !== lastCacheRef
                        lastScroll = s
                        lastPager = p
                        lastCacheRef = cacheRef
                        changed
                    }
                }

                val scheduleBackdropRecordKey = remember(
                    isDark,
                    surfaceColor.value,
                    windowMetrics.widthDp,
                    windowMetrics.heightDp,
                    uiState.courseCache,
                    style,
                    wallpaperContentKey,
                    uiState.showWeekends,
                    uiState.pagerMondayDate,
                ) {
                    listOf(
                        isDark,
                        surfaceColor.value,
                        windowMetrics.widthDp,
                        windowMetrics.heightDp,
                        uiState.courseCache,
                        style,
                        wallpaperContentKey,
                        uiState.showWeekends,
                        uiState.pagerMondayDate,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = contentBackdrop,
                                    recordKey = scheduleBackdropRecordKey,
                                    mustRecord = scheduleRecordPredicate,
                                )
                            },
                        )
                        .background(surfaceColor),
                ) {
                    if (hasWallpaper && wallpaperBackground != null) {
                        wallpaperBackground()
                    }

                    val slotCount = if (style.scheduleMode == ScheduleGridMode.TIME_24H_MODE) {
                        24
                    } else uiState.timeSlots.size.coerceAtLeast(12)
                    val gridHeight = style.sectionHeight * slotCount
                    val gridTopInset = statusBarTop + measuredBarHeight + style.dayHeaderHeight
                    val cardShape = remember(style.courseBlockCornerRadius) {
                        ContinuousRoundedRectangle(style.courseBlockCornerRadius)
                    }
                    val gridLineColor = NexioTheme.colorScheme.outline.copy(alpha = 0.18f)
                    val sectionHeightPx = with(density) { style.sectionHeight.toPx() }
                    val gridLineStrokePx = with(density) { 0.5.dp.toPx() }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(start = navStartReserve)
                            .desktopWheelScrollAndBounce(
                                scrollBehavior = scrollBehavior,
                                onBounceOffsetChanged = { desktopBounceOffset = it },
                            )
                            .scrollEdge(scrollState, scrollBehavior, overscroll = false)
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .verticalScroll(scrollState)
                            .padding(top = gridTopInset, bottom = bottomReserve),
                    ) {
                        val gridAvailableWidth = (maxWidth - style.timeColumnWidth).coerceAtLeast(1.dp)
                        val colWidth5 = gridAvailableWidth / 5
                        val colWidth7 = gridAvailableWidth / 7

                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            key = { it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(gridHeight),
                        ) { page ->
                            val pageMonday = currentWeekMonday.plus((page - initialWeekPage) * 7, DateTimeUnit.DAY)
                            val pageCourses = uiState.courseCache[pageMonday.toString()]
                                ?: if (pageMonday == uiState.pagerMondayDate) uiState.currentMergedCourses else emptyList()
                            val isCurrentWeekPage = page == initialWeekPage
                            val pageShowWeekends = uiState.showWeekends || pageCourses.hasActiveWeekendCourse()
                            val pageColWidth = if (pageShowWeekends) colWidth7 else colWidth5
                            val pageDayColIndexMap = if (pageShowWeekends) dayColIndexMap7 else dayColIndexMap5

                            WeeklySchedulePageGrid(
                                pageCourses = pageCourses,
                                timeSlots = uiState.timeSlots,
                                slotCount = slotCount,
                                style = style,
                                cardShape = cardShape,
                                gridLineColor = gridLineColor,
                                sectionHeightPx = sectionHeightPx,
                                gridLineStrokePx = gridLineStrokePx,
                                pageColWidth = pageColWidth,
                                pageDayColIndexMap = pageDayColIndexMap,
                                isCurrentWeekPage = isCurrentWeekPage,
                                currentSectionIndex = uiState.currentSectionIndex,
                                today = today,
                                isDark = isDark,
                                hasWallpaper = hasWallpaper,
                                examRecordsByCourseId = uiState.examRecordsByCourseId,
                                onExamClick = { selectedExam = it },
                                onBlockClick = { selectedBlock = it },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    ProgressiveBlurTopBar(
                        backdrop = contentBackdrop,
                        height = statusBarTop + measuredBarHeight + style.dayHeaderHeight,
                        tintColor = surfaceColor,
                        resampleKey = listOf(
                            isDark,
                            surfaceColor.value,
                            windowMetrics.widthDp,
                            windowMetrics.heightDp,
                            hasWallpaper,
                            wallpaperContentKey,
                        ).hashCode(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                CollapsibleTopAppBar(
                                    title = "",
                                    showLargeTitle = false,
                                    showSmallTitle = true,
                                    scrollBehavior = scrollBehavior,
                                    materialState = material,
                                    contentPadding = { h -> measuredBarHeight = h },
                                    startAction = { backdropAlpha, shadowAlpha ->
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = !isOnCurrentWeek,
                                            enter = fadeIn(tween(180)) + scaleIn(
                                                initialScale = 0.82f,
                                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
                                            ),
                                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.82f),
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    scope.launch { pagerState.animateScrollToPage(initialWeekPage) }
                                                },
                                                backdrop = contentBackdrop,
                                                icon = NexioIcons.Back,
                                                contentDescription = stringResource(Res.string.action_back_to_current_week),
                                                backdropAlpha = backdropAlpha,
                                                shadowAlpha = shadowAlpha,
                                            )
                                        }
                                    },
                                    endAction = { backdropAlpha, shadowAlpha ->
                                        WeeklyScheduleQuickMenuActions(
                                            showQuickMenu = showQuickMenu,
                                            onShowQuickMenuChange = { showQuickMenu = it },
                                            contentBackdrop = contentBackdrop,
                                            backdropAlpha = backdropAlpha,
                                            shadowAlpha = shadowAlpha,
                                            onBackToCurrentWeek = {
                                                scope.launch { pagerState.animateScrollToPage(initialWeekPage) }
                                            },
                                            actions = actions,
                                        )
                                    },
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = statusBarTop, start = 100.dp, end = 100.dp)
                                        .height(measuredBarHeight),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(ContinuousRoundedRectangle(12.dp))
                                            .pressSpringClickable(
                                                enabled = uiState.isSemesterSet && uiState.totalWeeks > 1,
                                                pressedScale = 0.94f,
                                                hapticOnClick = true,
                                                onClick = { showWeekPicker = true },
                                            )
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        AnimatedContent(
                                            targetState = dynamicWeekTitle,
                                            transitionSpec = {
                                                fadeIn(tween(180)) togetherWith fadeOut(tween(110))
                                            },
                                            label = "weekTitleTransition",
                                        ) { titleText ->
                                            NexioText(
                                                text = titleText,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = NexioTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                            WeekDayHeaderRow(
                                dayOrder = displayedDayOrder,
                                pagerMondayDate = displayedMonday,
                                today = today,
                                timeColumnWidth = style.timeColumnWidth,
                                dayHeaderHeight = style.dayHeaderHeight,
                                hideDate = style.hideDateUnderDay,
                                textColor = style.pageTextColor ?: NexioTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    WeeklyScheduleWeekPickerDialog(
        show = showWeekPicker,
        displayedWeekIndex = displayedWeekIndex,
        currentWeekNumber = uiState.currentWeekNumber,
        totalWeeks = uiState.totalWeeks,
        semesterStartDate = uiState.semesterStartDate,
        firstDayOfWeek = uiState.firstDayOfWeek,
        currentWeekMonday = currentWeekMonday,
        initialWeekPage = initialWeekPage,
        onJumpToPage = { targetPage ->
            scope.launch { pagerState.animateScrollToPage(targetPage) }
        },
        onDismiss = { showWeekPicker = false },
    )

    WeeklyScheduleCourseDetailSheet(
        selectedBlock = selectedBlock,
        displayedWeekIndex = displayedWeekIndex,
        style = style,
        isDark = isDark,
        statusBarTop = statusBarTop,
        examRecordsByCourseId = uiState.examRecordsByCourseId,
        onDismiss = { selectedBlock = null },
        onSelectExam = { selectedExam = it },
        onOpenAddCourse = actions.onOpenAddCourse,
    )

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
private fun WeekDayHeaderRow(
    dayOrder: List<Int>,
    pagerMondayDate: LocalDate,
    today: LocalDate,
    timeColumnWidth: Dp,
    dayHeaderHeight: Dp,
    hideDate: Boolean,
    textColor: Color,
) {
    val weekDayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(dayHeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(timeColumnWidth),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = "${pagerMondayDate.month.number}月",
                fontSize = 11.sp,
                color = textColor.copy(alpha = 0.72f),
            )
        }
        dayOrder.forEachIndexed { idx, isoDay ->
            val date = pagerMondayDate.plus(idx, DateTimeUnit.DAY)
            val isToday = date == today
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                NexioText(
                    text = "周${weekDayLabels.getOrElse(isoDay - 1) { "" }}",
                    fontSize = 12.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isToday) NexioTheme.colorScheme.primary else textColor,
                )
                if (!hideDate) {
                    NexioText(
                        text = "${date.month.number}/${date.day}",
                        fontSize = 10.sp,
                        color = if (isToday) NexioTheme.colorScheme.primary else textColor.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }
}
