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
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Back
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overscroll.LocalOverScrollState
import com.haooz.nexioui.overscroll.OverScrollState
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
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
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.sync.WallpaperPreloader
import com.wild0408.nanxinshiguang.core.ui.components.appBottomBarHeight
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.rememberScrollRecordPredicate
import com.wild0408.nanxinshiguang.core.ui.components.rememberTopSystemBarInset
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed.Companion.toComposedStyle
import kotlinx.coroutines.delay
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
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.io.File
import kotlin.time.Clock

@Composable
fun WeeklyScheduleScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    viewModel: WeeklyScheduleViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val wallpaperPreloader: WallpaperPreloader = koinInject()
    val preloadedWallpaper by wallpaperPreloader.state.collectAsStateWithLifecycle()
    val style = remember(uiState.style) { uiState.style.toComposedStyle() }
    val effectiveWallpaperPath = style.backgroundImagePath.ifBlank { preloadedWallpaper.path }
    val preloadedAndroidBitmap = preloadedWallpaper.bitmap?.takeIf {
        effectiveWallpaperPath.isNotBlank() && preloadedWallpaper.path == effectiveWallpaperPath
    }
    val preloadedBitmap = remember(preloadedAndroidBitmap) { preloadedAndroidBitmap?.asImageBitmap() }
    val hasWallpaper = preloadedBitmap != null ||
        (effectiveWallpaperPath.isNotBlank() && File(effectiveWallpaperPath).exists())

    // 与 NexioSchedule 一致：按壁纸状态同步 GlassEnvironment.hasWallpaper
    SideEffect {
        GlassEnvironment.update(hasWallpaper = hasWallpaper)
    }

    val scrollBehavior = rememberSharedScrollBehavior()
    val scrollState = rememberScrollState()
    val pageOverScroll = remember { OverScrollState() }
    val surfaceColor = NexioTheme.colorScheme.surface
    val isDark = NexioTheme.isDark
    val statusBarTop = rememberTopSystemBarInset()
    val bottomReserve = appBottomBarHeight() + 24.dp
    var measuredBarHeight by remember { mutableStateOf(56.dp) }
    val density = LocalDensity.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val containerSize = LocalWindowInfo.current.containerSize
    val scope = rememberCoroutineScope()

    var selectedBlock by remember { mutableStateOf<MergedCourseBlock?>(null) }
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
    // 翻页越过阈值即触发触感（currentPage 在 fling 动画前就会更新），避免等到落定后才反馈
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastHapticPage) {
            lastHapticPage = pagerState.currentPage
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }
    // 整学期课程已全部常驻内存缓存，仅在落定后轻量同步 ViewModel 页码
    LaunchedEffect(pagerState.settledPage, currentWeekMonday) {
        val targetMonday = currentWeekMonday.plus((pagerState.settledPage - initialWeekPage) * 7, DateTimeUnit.DAY)
        if (targetMonday != uiState.pagerMondayDate) {
            viewModel.updatePagerDate(targetMonday)
        }
    }
    val displayedMonday by remember(currentWeekMonday) {
        derivedStateOf {
            currentWeekMonday.plus((pagerState.currentPage - initialWeekPage) * 7, DateTimeUnit.DAY)
        }
    }
    // 按当前展示周独立决定是否显示周末：关闭「显示周末」时仅该周周末有本周课才展示 7 列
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
        displayedWeekIndex != null -> stringResource(R.string.status_current_week_format, displayedWeekIndex!!)
        !uiState.isSemesterSet -> stringResource(R.string.title_semester_not_set)
        else -> stringResource(R.string.title_vacation)
    }
    val isOnCurrentWeek by remember {
        derivedStateOf { pagerState.currentPage == initialWeekPage }
    }

    CompositionLocalProvider(LocalOverScrollState provides pageOverScroll) {
        val material = rememberTopBarMaterialState(
            contentOffsetProvider = {
                minOf(scrollBehavior.state.contentOffset, scrollBehavior.state.heightOffset)
            },
            overScrollState = pageOverScroll,
        )
        CompositionLocalProvider(LocalTopBarMaterial provides material) {
            Box(
                modifier = Modifier.fillMaxSize(),
            ) {
                // 严禁在 Composable 主体里读取 scrollState.value 或 pagerState.currentPageOffsetFraction，
                // 仅在 mustRecord 回调（绘制/采样阶段）读取，确保滑动期间 0 重组。
                val baseRecordPredicate = rememberScrollRecordPredicate(scrollBehavior, pageOverScroll)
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
                    surfaceColor.value,
                    uiState.courseCache,
                    style,
                    effectiveWallpaperPath,
                    uiState.wallpaperBlurDp,
                    uiState.showWeekends,
                    uiState.pagerMondayDate,
                ) {
                    listOf(
                        surfaceColor.value,
                        uiState.courseCache,
                        style,
                        effectiveWallpaperPath,
                        uiState.wallpaperBlurDp,
                        uiState.showWeekends,
                        uiState.pagerMondayDate,
                    )
                }

                // 整页采样层供顶栏与悬浮底栏采样（background 必须在 layerBackdrop 之后）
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
                    // 优先同步绘制 Application 启动期已预热的 ImageBitmap（首帧即现，0 异步延迟），未命中再走 Coil 兜底
                    if (hasWallpaper) {
                        val wallpaperBlurModifier = if (uiState.wallpaperBlurDp > 0.5f) {
                            Modifier.fillMaxSize().blur(uiState.wallpaperBlurDp.dp)
                        } else {
                            Modifier.fillMaxSize()
                        }
                        if (preloadedBitmap != null) {
                            Image(
                                bitmap = preloadedBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = wallpaperBlurModifier,
                            )
                        } else {
                            val wallpaperRequest = remember(effectiveWallpaperPath, containerSize) {
                                ImageRequest.Builder(context)
                                    .data(File(effectiveWallpaperPath))
                                    .memoryCacheKey(effectiveWallpaperPath)
                                    .size(
                                        containerSize.width.coerceAtLeast(720),
                                        containerSize.height.coerceAtLeast(1280),
                                    )
                                    .precision(Precision.INEXACT)
                                    .build()
                            }
                            AsyncImage(
                                model = wallpaperRequest,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = wallpaperBlurModifier,
                            )
                        }
                        val dimAlpha = uiState.wallpaperDimAlpha.coerceIn(0f, 0.75f)
                        if (dimAlpha > 0.005f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = dimAlpha)),
                            )
                        }
                    }

                    // 全屏可滚动课表网格（顶部留白写在滚动内容内部，使卡片滚动时可以滑到顶栏玻璃背后被实时采样）
                    val slotCount = uiState.timeSlots.size.coerceAtLeast(12)
                    val gridHeight = style.sectionHeight * slotCount
                    val gridTopInset = statusBarTop + measuredBarHeight + style.dayHeaderHeight
                    val cardShape = remember(style.courseBlockCornerRadius) {
                        ContinuousRoundedRectangle(style.courseBlockCornerRadius)
                    }
                    val gridLineColor = NexioTheme.colorScheme.outline.copy(alpha = 0.18f)
                    val sectionHeightPx = with(density) { style.sectionHeight.toPx() }
                    val gridLineStrokePx = with(density) { 0.5.dp.toPx() }

                    // 将 BoxWithConstraints 提到 HorizontalPager 外层，避免每页都创建 SubcomposeLayout
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .verticalScroll(scrollState)
                            .padding(top = gridTopInset, bottom = bottomReserve),
                    ) {
                        val gridAvailableWidth = (maxWidth - style.timeColumnWidth).coerceAtLeast(1.dp)
                        val colWidth5 = gridAvailableWidth / 5
                        val colWidth7 = gridAvailableWidth / 7

                        // 分阶段预热邻页：首帧仅组合当前 1 周缩短冷启动，120ms 后预热 ±1 周，350ms 后扩到 ±2 周防连续快滑卡顿
                        var pagerBeyondCount by remember { mutableIntStateOf(0) }
                        LaunchedEffect(Unit) {
                            delay(120L)
                            pagerBeyondCount = 1
                            delay(230L)
                            pagerBeyondCount = 2
                        }

                        // 整周（含左侧时间栏 + 课程网格）一起横向跟手翻页
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = pagerBeyondCount,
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

                // 顶栏 + 悬浮星期栏（顶栏糊带平滑覆盖顶栏与星期栏区域，下方课程滚动时实时透出玻璃）
                Box(modifier = Modifier.fillMaxWidth()) {
                    ProgressiveBlurTopBar(
                        backdrop = contentBackdrop,
                        height = statusBarTop + measuredBarHeight + style.dayHeaderHeight,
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
                                                contentDescription = stringResource(R.string.action_back_to_current_week),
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
                                            onNavigate = onNavigate,
                                        )
                                    },
                                )
                                // 居中可点击周次标题（AnimatedContent 平滑淡入淡出 + 点击弹滚轮跳周）
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = statusBarTop)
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
        onNavigate = onNavigate,
    )

    ExamDetailBottomSheet(
        exam = selectedExam,
        onDismiss = { selectedExam = null },
        onNavigateToMap = { q ->
            selectedExam = null
            onNavigate(Destination.CampusMap(initialQuery = q))
        },
        onOpenAllExams = {
            selectedExam = null
            onNavigate(Destination.ExamSchedule)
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
