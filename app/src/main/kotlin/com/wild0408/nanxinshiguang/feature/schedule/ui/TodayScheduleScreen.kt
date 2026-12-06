package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.LocalTabReselectFlow
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.core.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.rememberDropdownMenuColors
import com.wild0408.nanxinshiguang.core.ui.components.withTabularNumbers
import kotlinx.coroutines.delay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

private val OngoingGreen = Color(0xFF2E9E5B)
private val TodayExamAccentLight = Color(0xFFD97706)
private val TodayExamAccentDark = Color(0xFFF59E0B)
private val TodayExamBadgeBg = Color(0xFFE05A47)

private enum class TodayCoursePhase {
    ONGOING,
    UPCOMING,
    FINISHED,
}

@Composable
fun TodayScheduleScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    viewModel: TodayScheduleViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridStyle by viewModel.gridStyle.collectAsStateWithLifecycle()
    val dailyQuote by viewModel.dailyQuote.collectAsStateWithLifecycle()
    val nextSoonExam by viewModel.nextSoonExam.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var showQuickMenu by remember { mutableStateOf(false) }
    var selectedExam by remember { mutableStateOf<ExamRecord?>(null) }

    var nowTime by remember {
        mutableStateOf(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time)
    }

    LaunchedEffect(Unit) {
        viewModel.loadDailyQuoteIfNeeded()
        while (true) {
            delay(30_000L)
            nowTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time
        }
    }

    MainTabScaffold(
        title = stringResource(R.string.nav_today_schedule),
        contentBackdrop = contentBackdrop,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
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
                    text = stringResource(R.string.action_add),
                    onClick = { onNavigate(Destination.AddEditCourse(null)) },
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

            Box {
                IconButton(
                    onClick = { showQuickMenu = true },
                    backdrop = backdrop,
                    icon = NexioIcons.More,
                    contentDescription = stringResource(R.string.action_more),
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
        },
    ) { contentPadding, scrollBehavior, _ ->
        val listState = rememberLazyListState()
        val tabReselectFlow = LocalTabReselectFlow.current
        LaunchedEffect(tabReselectFlow, scrollBehavior, listState) {
            tabReselectFlow.collect { tab ->
                if (tab == Destination.TodaySchedule) {
                    scrollBehavior.state.heightOffset = 0f
                    listState.animateScrollToItem(0)
                }
            }
        }
        when (val state = uiState) {
            TodayUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is TodayUiState.Success -> {
                val isDark = NexioTheme.isDark
                val phases = remember(state.courses, nowTime) {
                    state.courses.map { course -> course.phaseAt(nowTime) }
                }
                val ongoingIdx = phases.indexOfFirst { it == TodayCoursePhase.ONGOING }
                val upcomingIdx = phases.indexOfFirst { it == TodayCoursePhase.UPCOMING }
                val remainingCount = phases.count { it != TodayCoursePhase.FINISHED }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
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
                    // 1. 顶部极简日期抬头（无冗余嵌套盒，保持呼吸感）
                    item(key = "editorial_header") {
                        TodayEditorialHeader(
                            state = state,
                            remainingCount = remainingCount,
                        )
                    }

                    // 1.5 未来 7 天内有考试时显示轻量倒计时提示条（点击直达考试安排页）
                    val soonExam = nextSoonExam
                    if (soonExam != null) {
                        val daysLeft = soonExam.daysLeft
                        item(key = "soon_exam_strip") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {}
                                    .pressSpringClickable(
                                        pressedScale = 0.98f,
                                        hapticOnClick = true,
                                        onClick = { onNavigate(Destination.ExamSchedule) },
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
                                            text = "近期考试 · ${soonExam.courseName}",
                                            style = NexioTheme.textStyles.body2,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        NexioText(
                                            text = "${soonExam.date} ${soonExam.startTime}-${soonExam.endTime}" +
                                                if (soonExam.location.isNotBlank()) " · ${soonExam.location}" else "",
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

                    // 2. 此刻聚焦卡（正在上课 / 下一节）或空态/未配置提示
                    if (state.status == TodayStatus.NoSemesterConfig) {
                        item(key = "no_config") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    NexioText(
                                        text = stringResource(R.string.title_semester_not_set),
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
                                        onClick = { onNavigate(Destination.Settings) },
                                        primary = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    } else if (state.courses.isEmpty()) {
                        item(key = "empty_today") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 28.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    NexioText(
                                        text = when (state.status) {
                                            TodayStatus.Vacation -> stringResource(R.string.title_vacation)
                                            TodayStatus.SemesterEnded -> stringResource(R.string.title_semester_ended)
                                            else -> stringResource(R.string.text_no_courses_today)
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
                                    course = state.courses[focusIdx],
                                    isOngoing = ongoingIdx >= 0,
                                    nowTime = nowTime,
                                    onOpenLocation = { rawPosition ->
                                        onNavigate(
                                            Destination.CampusMap(
                                                initialQuery = extractCampusBuildingQuery(rawPosition),
                                            ),
                                        )
                                    },
                                    onClickExam = { exam -> selectedExam = exam },
                                )
                            }
                        }

                        // 3. 清爽时间轴课程列表（节点承载课程色，卡片精简为高可读两行）
                        itemsIndexed(state.courses, key = { _, it -> it.course.id }) { idx, item ->
                            val phase = phases[idx]
                            val dualColor = gridStyle.courseColorMaps.getOrNull(item.course.colorInt)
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
                                isLast = idx == state.courses.lastIndex,
                                onOpenLocation = { rawPosition ->
                                    onNavigate(
                                        Destination.CampusMap(
                                            initialQuery = extractCampusBuildingQuery(rawPosition),
                                        ),
                                    )
                                },
                                onClickExam = { exam -> selectedExam = exam },
                            )
                        }
                    }

                    // 4. 页尾轻盈每日一言落款（不抢占首屏，点击淡入淡出切换）
                    dailyQuote?.let { quote ->
                        item(key = "daily_quote_footer") {
                            QuietDailyQuoteFooter(
                                quote = quote,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    viewModel.refreshDailyQuote()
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
            onNavigate(Destination.CampusMap(initialQuery = q))
        },
        onOpenAllExams = {
            selectedExam = null
            onNavigate(Destination.ExamSchedule)
        },
    )
}

@Composable
private fun TodayEditorialHeader(
    state: TodayUiState.Success,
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
            stringResource(R.string.status_current_week_format, state.weekIndex)
        } else {
            stringResource(R.string.exam_detail_title)
        }
        TodayStatus.Vacation -> stringResource(R.string.title_vacation)
        TodayStatus.SemesterEnded -> stringResource(R.string.title_semester_ended)
        TodayStatus.NoSemesterConfig -> stringResource(R.string.title_semester_not_set)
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
    course: CourseDisplayModel,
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
    val startMin = course.startTime.toMinutesOfDay()
    val endMin = course.endTime.toMinutesOfDay()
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
    } else 0f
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
                            .clip(CircleShape)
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
                            text = stringResource(R.string.exam_badge_short),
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
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanTimelineCourseItem(
    item: CourseDisplayModel,
    dotColor: Color,
    phase: TodayCoursePhase,
    isFirst: Boolean,
    isLast: Boolean,
    onOpenLocation: (String) -> Unit,
    onClickExam: (ExamRecord) -> Unit,
) {
    val isFinished = phase == TodayCoursePhase.FINISHED
    val isOngoing = phase == TodayCoursePhase.ONGOING
    val examAccent = if (NexioTheme.isDark) TodayExamAccentDark else TodayExamAccentLight
    val ongoingAccent = if (item.isExam) TodayExamBadgeBg else OngoingGreen
    val lineColor = NexioTheme.colorScheme.outline.copy(alpha = 0.18f)
    val nodeColor = when (phase) {
        TodayCoursePhase.ONGOING -> ongoingAccent
        TodayCoursePhase.UPCOMING -> dotColor
        TodayCoursePhase.FINISHED -> NexioTheme.colorScheme.outline.copy(alpha = 0.42f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧时间列
        Column(
            modifier = Modifier
                .widthIn(min = 48.dp)
                .fillMaxHeight()
                .padding(end = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Center,
        ) {
            NexioText(
                text = item.startTime ?: "${item.course.startSection ?: 1}节",
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 13.sp,
                fontWeight = if (isOngoing) FontWeight.Bold else FontWeight.SemiBold,
                color = when (phase) {
                    TodayCoursePhase.ONGOING -> ongoingAccent
                    TodayCoursePhase.UPCOMING -> NexioTheme.colorScheme.onSurface
                    TodayCoursePhase.FINISHED -> NexioTheme.colorScheme.onSurfaceVariantSummary
                },
            )
            item.endTime?.let { end ->
                NexioText(
                    text = end,
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 10.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.72f),
                )
            }
        }

        // 时间轴连线与课程色圆点
        Column(
            modifier = Modifier
                .width(20.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .weight(1f)
                    .background(if (isFirst) Color.Transparent else lineColor),
            )
            Box(
                modifier = Modifier.size(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isOngoing) {
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(ongoingAccent.copy(alpha = 0.2f)),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(if (isOngoing) 8.dp else 7.dp)
                        .clip(CircleShape)
                        .background(nodeColor),
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .weight(1f)
                    .background(if (isLast) Color.Transparent else lineColor),
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        // 右侧纯净课程卡（考试卡点击打开考试详情弹窗）
        val examRecord = item.examRecord
        Card(
            modifier = Modifier
                .weight(1f)
                .alpha(if (isFinished) 0.54f else 1f)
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
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (item.isExam) {
                        Box(
                            modifier = Modifier
                                .clip(ContinuousRoundedRectangle(5.dp))
                                .background(TodayExamBadgeBg)
                                .padding(horizontal = 5.dp, vertical = 1.5.dp),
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
                        text = item.course.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val secStart = item.course.startSection
                    val secEnd = item.course.endSection
                    val trailingText = when {
                        item.isExam && isOngoing -> "考试进行中"
                        item.isExam && phase == TodayCoursePhase.UPCOMING -> "即将开考"
                        item.isExam -> stringResource(R.string.exam_status_finished)
                        isOngoing -> "上课中"
                        secStart != null && secEnd != null -> if (secStart == secEnd) "第${secStart}节" else "${secStart}–${secEnd}节"
                        else -> null
                    }
                    trailingText?.let { tag ->
                        NexioText(
                            text = tag,
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 11.sp,
                            fontWeight = if (isOngoing || (item.isExam && !isFinished)) FontWeight.SemiBold else FontWeight.Normal,
                            color = when {
                                isOngoing -> ongoingAccent
                                item.isExam && !isFinished -> examAccent
                                else -> NexioTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                }

                val position = item.course.position.trim()
                val teacher = item.course.teacher.trim()
                if (position.isNotBlank() || teacher.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (position.isNotBlank()) {
                            ClassroomLocationBadge(
                                position = position,
                                accentColor = when {
                                    isOngoing -> ongoingAccent
                                    item.isExam -> examAccent
                                    else -> NexioTheme.colorScheme.primary
                                },
                                onClick = { onOpenLocation(position) },
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (teacher.isNotBlank()) {
                            NexioText(
                                text = teacher,
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassroomLocationBadge(
    position: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { ContinuousRoundedRectangle(7.dp) }
    Row(
        modifier = modifier
            .clip(shape)
            .background(accentColor.copy(alpha = 0.11f))
            .clickable(
                onClickLabel = "在校园地图中查看",
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "教室位置 $position，点击在校园地图中查看"
            }
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        NexioIcon(
            imageVector = ImageVector.vectorResource(R.drawable.location_on_24px),
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(13.dp),
        )
        NexioText(
            text = position,
            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuietDailyQuoteFooter(
    quote: DailyQuote,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    AnimatedContent(
        targetState = quote,
        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
        label = "dailyQuoteTransition",
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 12.dp),
    ) { q ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.35f)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                NexioText(
                    text = q.text,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                val src = q.source
                if (!src.isNullOrBlank()) {
                    NexioText(
                        text = "— $src",
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.72f),
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        }
    }
}

private fun CourseDisplayModel.phaseAt(now: LocalTime): TodayCoursePhase {
    if (isFinishedAt(now)) return TodayCoursePhase.FINISHED
    val startMin = startTime.toMinutesOfDay() ?: return TodayCoursePhase.UPCOMING
    val endMin = endTime.toMinutesOfDay()
    val nowMin = now.hour * 60 + now.minute
    return if (nowMin >= startMin && (endMin == null || nowMin < endMin)) {
        TodayCoursePhase.ONGOING
    } else {
        TodayCoursePhase.UPCOMING
    }
}

private fun String?.toMinutesOfDay(): Int? {
    if (this.isNullOrBlank()) return null
    val parts = split(":")
    if (parts.size < 2) return null
    val h = parts[0].trim().toIntOrNull() ?: return null
    val m = parts[1].trim().toIntOrNull() ?: return null
    return h * 60 + m
}

internal fun extractCampusBuildingQuery(rawPosition: String): String =
    com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapQueryMatcher
        .extractCampusBuildingQuery(rawPosition)
