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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownImpl
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Back
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaypopup.OverlayPopup
import com.haooz.nexioui.overlaypopup.PopupAlignment
import com.haooz.nexioui.overlaypopup.PopupColumn
import com.haooz.nexioui.overscroll.LocalOverScrollState
import com.haooz.nexioui.overscroll.OverScrollState
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.text.NexioText
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.LocalTopBarMaterial
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.GlassEnvironment
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.core.sync.WallpaperPreloader
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.appBottomBarHeight
import com.wild0408.nanxinshiguang.core.ui.components.NexioNumberPickerDialog
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.rememberDropdownMenuColors
import com.wild0408.nanxinshiguang.core.ui.components.rememberScrollRecordPredicate
import com.wild0408.nanxinshiguang.core.ui.components.rememberTopSystemBarInset
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamMapper
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed.Companion.toComposedStyle
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.io.File
import kotlin.time.Clock

private val WeeklyExamAccentLight = Color(0xFFD97706)
private val WeeklyExamAccentDark = Color(0xFFF59E0B)
private val WeeklyExamSurfaceLight = Color(0xFFFEEBD0)
private val WeeklyExamSurfaceDark = Color(0xFF5C2E14)
private val WeeklyExamBadgeBg = Color(0xFFE05A47)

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

    val weekTitle = when {
        uiState.weekIndexInPager != null -> stringResource(R.string.status_current_week_format, uiState.weekIndexInPager!!)
        !uiState.isSemesterSet -> stringResource(R.string.title_semester_not_set)
        else -> stringResource(R.string.title_vacation)
    }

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
    fun List<MergedCourseBlock>.hasActiveWeekendCourse(): Boolean =
        any { !it.isVisualDemoted && (it.day == 6 || it.day == 7) }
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

                            Row(modifier = Modifier.fillMaxSize()) {
                                // 左侧节次时间栏（随周页整体滑动）
                                Column(
                                    modifier = Modifier
                                        .width(style.timeColumnWidth)
                                        .fillMaxHeight(),
                                ) {
                                    for (idx in 0 until slotCount) {
                                        val slot = uiState.timeSlots.getOrNull(idx)
                                        val isCurrent = isCurrentWeekPage && uiState.currentSectionIndex == (idx + 1)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(style.sectionHeight),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                NexioText(
                                                    text = "${slot?.number ?: (idx + 1)}",
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) {
                                                        NexioTheme.colorScheme.primary
                                                    } else {
                                                        (style.pageTextColor ?: NexioTheme.colorScheme.onSurface).copy(alpha = 0.85f)
                                                    },
                                                )
                                                if (!style.hideSectionTime && slot != null) {
                                                    NexioText(
                                                        text = slot.startTime,
                                                        fontSize = 9.sp,
                                                        color = (style.pageTextColor ?: NexioTheme.colorScheme.onSurfaceVariantSummary).copy(alpha = 0.7f),
                                                    )
                                                    if (slot.endTime.isNotBlank()) {
                                                        NexioText(
                                                            text = slot.endTime,
                                                            fontSize = 9.sp,
                                                            color = (style.pageTextColor ?: NexioTheme.colorScheme.onSurfaceVariantSummary).copy(alpha = 0.7f),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // 右侧课程网格：网格线用单次 drawBehind 绘制，0 额外 Composable 节点
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .drawBehind {
                                            if (!style.hideGridLines) {
                                                for (row in 1 until slotCount) {
                                                    val y = sectionHeightPx * row
                                                    drawLine(
                                                        color = gridLineColor,
                                                        start = Offset(0f, y),
                                                        end = Offset(size.width, y),
                                                        strokeWidth = gridLineStrokePx,
                                                    )
                                                }
                                            }
                                        },
                                ) {
                                    // 课程块：同日同起止节次的叠加块（如考试/本周/非本周）合并为单张主卡防文字重叠，考试始终优先展示在顶层；错峰重叠按子列并排
                                    val renderBlocks = remember(pageCourses) {
                                        pageCourses
                                            .groupBy { Triple(it.day, it.startSection, it.endSection) }
                                            .values
                                            .map { group ->
                                                val primaryBlock = group.firstOrNull { b ->
                                                    b.courses.firstOrNull()?.let { ScheduleExamMapper.isExamCourseId(it.course.id) } == true
                                                } ?: group.firstOrNull { !it.isVisualDemoted } ?: group.first()
                                                val orderedGroup = listOf(primaryBlock) + group.filter { it !== primaryBlock }
                                                val mergedCluster = (orderedGroup.flatMap { it.clusterCourses } + orderedGroup.flatMap { it.courses })
                                                    .distinctBy { it.course.id }
                                                    .sortedByDescending { ScheduleExamMapper.isExamCourseId(it.course.id) }
                                                primaryBlock.copy(
                                                    courses = orderedGroup.flatMap { it.courses }.distinctBy { it.course.id },
                                                    clusterCourses = mergedCluster,
                                                )
                                            }
                                    }
                                    renderBlocks.forEach { block ->
                                        val colIdx = pageDayColIndexMap[block.day] ?: return@forEach
                                        val topOffset = style.sectionHeight * block.startSection
                                        val blockHeight = (style.sectionHeight * (block.endSection - block.startSection))
                                            .coerceAtLeast(24.dp)
                                        val primaryCourse = block.courses.firstOrNull()?.course ?: return@forEach
                                        val isExamBlock = ScheduleExamMapper.isExamCourseId(primaryCourse.id)
                                        val examAccent = if (isDark) WeeklyExamAccentDark else WeeklyExamAccentLight
                                        val dual = style.courseColorMaps.getOrNull(primaryCourse.colorInt)
                                        val baseColor = when {
                                            isExamBlock -> if (isDark) WeeklyExamSurfaceDark else WeeklyExamSurfaceLight
                                            block.isVisualDemoted -> NexioTheme.colorScheme.surfaceContainerHigh
                                            dual != null -> if (isDark) dual.darkColor else dual.lightColor
                                            else -> NexioTheme.colorScheme.primary
                                        }

                                        // 仅在存在错峰部分重叠（同列另有不同起止节次但时间相交的块）时才做子列分宽
                                        val staggeredOverlap = renderBlocks.any { other ->
                                            other !== block &&
                                                other.day == block.day &&
                                                other.startSection < block.endSection - 0.01f &&
                                                other.endSection > block.startSection + 0.01f
                                        }
                                        val subColInfo = if (staggeredOverlap) block.nonActiveRanges.firstOrNull() else null
                                        val totalSubCols = subColInfo?.second?.toInt()?.coerceAtLeast(1) ?: 1
                                        val subColIdx = subColInfo?.first?.toInt()?.coerceIn(0, totalSubCols - 1) ?: 0
                                        val cardWidth = pageColWidth / totalSubCols
                                        val cardX = pageColWidth * colIdx + cardWidth * subColIdx

                                        val isOngoing = isCurrentWeekPage &&
                                            block.day == today.dayOfWeek.isoDayNumber &&
                                            uiState.currentSectionIndex >= 1 &&
                                            block.startSection <= (uiState.currentSectionIndex - 1f) &&
                                            block.endSection > (uiState.currentSectionIndex - 1f)

                                        ScheduleCourseCard(
                                            block = block,
                                            baseColor = baseColor,
                                            alpha = when {
                                                isExamBlock -> style.courseBlockAlpha.coerceAtLeast(0.88f)
                                                block.isVisualDemoted -> 0.45f
                                                else -> style.courseBlockAlpha
                                            },
                                            shape = cardShape,
                                            hasWallpaper = hasWallpaper && !NexioMaterial.isNone(),
                                            style = style,
                                            isOngoing = isOngoing,
                                            isExam = isExamBlock,
                                            examAccentColor = examAccent,
                                            modifier = Modifier
                                                .offset(x = cardX, y = topOffset)
                                                .width(cardWidth)
                                                .height(blockHeight)
                                                .padding(style.courseBlockOuterPadding),
                                            onClick = {
                                                val allInBlock = (block.clusterCourses.ifEmpty { block.courses })
                                                    .distinctBy { it.course.id }
                                                val singleCourse = allInBlock.singleOrNull()?.course
                                                if (singleCourse != null && ScheduleExamMapper.isExamCourseId(singleCourse.id)) {
                                                    val examRecord = uiState.examRecordsByCourseId[singleCourse.id]
                                                    if (examRecord != null) {
                                                        selectedExam = examRecord
                                                    } else {
                                                        selectedBlock = block
                                                    }
                                                } else {
                                                    selectedBlock = block
                                                }
                                            },
                                        )
                                    }
                                }
                            }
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
                                            text = stringResource(R.string.action_back_to_current_week),
                                            onClick = {
                                                scope.launch { pagerState.animateScrollToPage(initialWeekPage) }
                                            },
                                        ),
                                        DropdownItem(
                                            text = stringResource(R.string.item_course_table_conversion),
                                            onClick = { onNavigate(Destination.CourseTableConversion) },
                                        ),
                                        DropdownItem(
                                            text = stringResource(R.string.item_style_settings),
                                            onClick = { onNavigate(Destination.StyleSettings) },
                                        ),
                                        DropdownItem(
                                            text = stringResource(R.string.item_manage_course_tables),
                                            onClick = { onNavigate(Destination.ManageCourseTables) },
                                        ),
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        IconButton(
                                            onClick = { onNavigate(Destination.AddEditCourse(null)) },
                                            backdrop = contentBackdrop,
                                            icon = NexioIcons.Add,
                                            contentDescription = stringResource(R.string.action_add),
                                            backdropAlpha = backdropAlpha,
                                            shadowAlpha = shadowAlpha,
                                        )
                                        Box {
                                            IconButton(
                                                onClick = { showQuickMenu = true },
                                                backdrop = contentBackdrop,
                                                icon = NexioIcons.More,
                                                contentDescription = stringResource(R.string.action_more),
                                                backdropAlpha = backdropAlpha,
                                                shadowAlpha = shadowAlpha,
                                                modifier = Modifier.graphicsLayer {
                                                    alpha = if (menuFullyDismissed) 1f else 0f
                                                },
                                            )
                                            // 使用 OverlayPopup(anchorOffset = 0.dp) 使收起态圆盒严格贴合 42dp 原按钮位置，
                                            // 并在 onDismissFinished 同步恢复原按钮显示，彻底消除收起过冲与空白闪烁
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

    // 点击顶栏「第 X 周」弹出的滚轮快速跳周弹窗
    NexioNumberPickerDialog(
        show = showWeekPicker,
        title = "跳转周次",
        initialValue = (displayedWeekIndex ?: uiState.currentWeekNumber ?: 1).coerceIn(1, uiState.totalWeeks.coerceAtLeast(1)),
        range = 1..uiState.totalWeeks.coerceAtLeast(1),
        label = { "第 $it 周" },
        onConfirm = { targetWeek ->
            val startDate = uiState.semesterStartDate ?: return@NexioNumberPickerDialog
            val targetIso = DayOfWeek(uiState.firstDayOfWeek).isoDayNumber
            val startDiff = (startDate.dayOfWeek.isoDayNumber - targetIso + 7) % 7
            val week1Monday = startDate.minus(startDiff, DateTimeUnit.DAY)
            val targetMonday = week1Monday.plus((targetWeek - 1) * 7, DateTimeUnit.DAY)
            val weekDelta = ((targetMonday.toEpochDays() - currentWeekMonday.toEpochDays()) / 7).toInt()
            val targetPage = (initialWeekPage + weekDelta).coerceIn(0, 999)
            scope.launch { pagerState.animateScrollToPage(targetPage) }
        },
        onDismiss = { showWeekPicker = false },
    )

    // 课程详情底部弹窗（官方 BlurBottomSheet，支持多课程/非本周课程逐门查看与独立编辑）
    val inspecting = selectedBlock
    val detailCourses = remember(inspecting) {
        if (inspecting == null) emptyList()
        else (inspecting.clusterCourses.ifEmpty { inspecting.courses }).distinctBy { it.course.id }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BlurBottomSheet(
        show = inspecting != null,
        title = when {
            detailCourses.size > 1 -> "课程详情（共 ${detailCourses.size} 门）"
            else -> detailCourses.firstOrNull()?.course?.name ?: "课程详情"
        },
        dimBackground = true,
        onDismissRequest = { selectedBlock = null },
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = { selectedBlock = null },
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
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
                        selectedBlock = null
                        onNavigate(Destination.AddEditCourse(null))
                    },
                    backdrop = backdrop,
                    icon = NexioIcons.Add,
                    contentDescription = stringResource(R.string.action_add),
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
                .overScrollVertical()
                .verticalScroll(detailScroll)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            detailCourses.forEach { item: CourseWithWeeks ->
                val c = item.course
                val isExamItem = ScheduleExamMapper.isExamCourseId(c.id)
                val examRecord = if (isExamItem) uiState.examRecordsByCourseId[c.id] else null
                val dual = style.courseColorMaps.getOrNull(c.colorInt)
                val accent = when {
                    isExamItem -> WeeklyExamBadgeBg
                    dual != null -> if (isDark) dual.darkColor else dual.lightColor
                    else -> NexioTheme.colorScheme.primary
                }
                val weekNums = item.weeks.map { it.weekNumber }.sorted()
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
                                    selectedBlock = null
                                    selectedExam = examRecord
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
                                            text = stringResource(R.string.exam_badge_short),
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
                                        selectedBlock = null
                                        selectedExam = examRecord
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(R.string.exam_detail_title),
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
                                        selectedBlock = null
                                        onNavigate(Destination.AddEditCourse(c.id))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(R.string.action_edit),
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

@Composable
private fun ScheduleCourseCard(
    block: MergedCourseBlock,
    baseColor: Color,
    alpha: Float,
    shape: ContinuousRoundedRectangle,
    hasWallpaper: Boolean,
    style: ScheduleGridStyleComposed,
    isOngoing: Boolean = false,
    isExam: Boolean = false,
    examAccentColor: Color = WeeklyExamAccentLight,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = block.courses.firstOrNull()?.course ?: return
    val resolvedAlpha = alpha.coerceIn(0.15f, 1f)
    val textPalette = resolveCourseCardTextPalette(
        baseColor = baseColor,
        alpha = resolvedAlpha,
        backdropColor = NexioTheme.colorScheme.background,
        explicitTextColor = if (isExam) null else style.courseTextColor,
        isVisualDemoted = !isExam && block.isVisualDemoted,
        demotedFallback = NexioTheme.colorScheme.onSurfaceVariantSummary,
    )
    val textColor = textPalette.primaryText

    // 纯净半透表面：考试块使用醒目暖色 1dp 边框；普通课程保持原有样式透明度公式
    val surfaceModifier = when {
        isExam -> Modifier
            .clip(shape)
            .background(baseColor.copy(alpha = resolvedAlpha))
            .border(
                if (isOngoing) 2.dp else 1.dp,
                if (isOngoing) WeeklyExamBadgeBg else examAccentColor,
                shape,
            )

        hasWallpaper -> Modifier
            .clip(shape)
            .background(baseColor.copy(alpha = resolvedAlpha))
            .border(
                if (isOngoing) 2.dp else 0.5.dp,
                if (isOngoing) Color(0xFF2F6FED) else if (textPalette.isLightSurface) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.26f),
                shape,
            )

        else -> Modifier
            .clip(shape)
            .background(baseColor.copy(alpha = resolvedAlpha))
            .border(
                if (isOngoing) 2.dp else 0.dp,
                if (isOngoing) Color(0xFF2F6FED) else Color.Transparent,
                shape,
            )
    }

    val totalCount = maxOf(block.courses.size, block.clusterCourses.size)

    Box(
        modifier = modifier
            .pressSpringClickable(pressedScale = 0.94f, onClick = onClick)
            .then(surfaceModifier)
            .padding(style.courseBlockInnerPadding),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(if (style.textAlignCenterVertical) Alignment.Center else Alignment.TopStart),
            horizontalAlignment = if (style.textAlignCenterHorizontal) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!isExam && block.isVisualDemoted) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(4.dp))
                        .background(NexioTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    NexioText(
                        text = "非本周",
                        fontSize = (8.5f * style.fontScale).sp,
                        lineHeight = (10f * style.fontScale).sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
            }
            NexioText(
                text = primary.name,
                fontSize = (11.5f * style.fontScale).sp,
                lineHeight = (14f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                textAlign = if (style.textAlignCenterHorizontal) TextAlign.Center else TextAlign.Start,
                maxLines = if (block.isVisualDemoted) 2 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = if (isExam) Modifier.padding(end = 18.dp) else Modifier,
            )
            if (isExam && !primary.customStartTime.isNullOrBlank() && !primary.customEndTime.isNullOrBlank()) {
                NexioText(
                    text = "${primary.customStartTime}-${primary.customEndTime}",
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = (9.5f * style.fontScale).sp,
                    lineHeight = (11.5f * style.fontScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPalette.secondaryText,
                    textAlign = if (style.textAlignCenterHorizontal) TextAlign.Center else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if ((isExam || !style.hideLocation) && primary.position.isNotBlank()) {
                val loc = if (style.removeLocationAt) primary.position.removePrefix("@") else "@${primary.position.removePrefix("@")}"
                NexioText(
                    text = loc,
                    fontSize = (10f * style.fontScale).sp,
                    lineHeight = (12f * style.fontScale).sp,
                    color = textPalette.secondaryText,
                    textAlign = if (style.textAlignCenterHorizontal) TextAlign.Center else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!isExam && !style.hideTeacher && primary.teacher.isNotBlank()) {
                NexioText(
                    text = primary.teacher,
                    fontSize = (9.5f * style.fontScale).sp,
                    color = textPalette.tertiaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (isExam) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(ContinuousRoundedRectangle(4.dp))
                    .background(WeeklyExamBadgeBg)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                NexioText(
                    text = stringResource(R.string.exam_badge_short),
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        // 多课程重叠/非本周叠加时在右下角悬浮清晰数量角标，避免挤压课程正文
        if (totalCount > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(ContinuousRoundedRectangle(5.dp))
                    .background(textPalette.badgeBackground)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                NexioText(
                    text = "${totalCount}门",
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPalette.badgeText,
                    maxLines = 1,
                )
            }
        }
    }
}
