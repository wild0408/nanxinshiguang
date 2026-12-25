package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.haooz.nexioui.iconbutton.IconButton
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalScanButton
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalPassportCard
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.schedule.data.mergeScheduleCourseItems
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleUiState
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayStatus
import com.wild0408.nanxinshiguang.feature.schedule.ui.UpcomingExamBanner
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContentState
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceContent
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubActions
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubTarget
import com.wild0408.nanxinshiguang.feature.servicehub.ui.rememberCampusTime
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.wb_sunny_24px
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun SharedMainTabShell(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isForeground: Boolean,
    darkTheme: Boolean,
    themeMode: SharedThemeMode,
    scheduleStyle: ScheduleGridStyleComposed,
    showWeekends: Boolean,
    showNonCurrentWeek: Boolean,
    showExamsInSchedule: Boolean,
    startScreen: SharedStartScreen,
    scheduleState: MultiplatformScheduleState,
    layoutItems: List<ServiceLayoutItem>,
    weatherState: CampusWeatherState,
    expressState: ExpressState,
    portalState: PortalBindingState,
    portalProfile: PortalUserProfile?,
    dailyQuote: DailyQuote,
    services: CampusServices,
    runtime: MultiplatformRuntime,
    onOpenPortalAccount: () -> Unit,
    onOpenQrScan: () -> Unit,
    qrScanSheetOpen: Boolean,
    onRefreshDailyQuote: () -> Unit,
    onToggleDark: (Boolean) -> Unit,
    onShowWeekendsChanged: (Boolean) -> Unit,
    onShowNonCurrentWeekChanged: (Boolean) -> Unit,
    onShowExamsInScheduleChanged: (Boolean) -> Unit,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onOpenAddCourse: (String?) -> Unit,
    onOpenCampusMap: (String) -> Unit,
    onNavigateSubRoute: (SharedRoute) -> Unit,
    onOpenBulletinDetail: (BulletinItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var todayReselect by remember { mutableIntStateOf(0) }
    var serviceReselect by remember { mutableIntStateOf(0) }
    var settingsReselect by remember { mutableIntStateOf(0) }
    var serviceEditMode by remember { mutableStateOf(false) }

    val now = rememberCampusTime()
    val todayDate = now.date
    val mondayDate = remember(todayDate) {
        todayDate.minus(todayDate.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
    }
    var pagerMonday by remember { mutableStateOf(mondayDate) }

    val activeTable = scheduleState.activeTable
    val totalWeeks = (activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
    val semesterStart = remember(activeTable?.semesterStartDateIso, mondayDate) {
        runCatching { LocalDate.parse(activeTable?.semesterStartDateIso.orEmpty()) }.getOrNull()
            ?: mondayDate
    }
    val currentWeekNumber = remember(todayDate, semesterStart, totalWeeks) {
        ((((todayDate.toEpochDays() - semesterStart.toEpochDays()) / 7L).toInt()) + 1).coerceIn(1, totalWeeks)
    }
    val pagerWeekNumber = remember(pagerMonday, semesterStart, totalWeeks) {
        ((((pagerMonday.toEpochDays() - semesterStart.toEpochDays()) / 7L).toInt()) + 1).coerceIn(1, totalWeeks)
    }

    val timeSlots = scheduleState.timeSlots
    val activeCourses = scheduleState.activeCourses
    val mergedWeek = remember(activeCourses, timeSlots, pagerWeekNumber, showNonCurrentWeek) {
        val visible = if (showNonCurrentWeek) activeCourses else activeCourses.filter { pagerWeekNumber in it.weeks }
        mergeScheduleCourseItems(courses = visible, timeSlots = timeSlots, currentWeek = pagerWeekNumber)
    }
    val todayCourses = remember(activeCourses, todayDate, currentWeekNumber, timeSlots) {
        val day = todayDate.dayOfWeek.isoDayNumber
        activeCourses
            .filter { it.day == day && (it.weeks.isEmpty() || currentWeekNumber in it.weeks) }
            .sortedBy { it.startSection ?: 0 }
            .map { c ->
                TodayCourseItem(
                    course = c,
                    startTime = timeSlots.firstOrNull { it.number == c.startSection }?.startTime,
                    endTime = timeSlots.firstOrNull { it.number == c.endSection }?.endTime,
                )
            }
    }

    var lastAddedCardEvent by remember { mutableStateOf<Pair<String, Long>?>(null) }

    val host = LocalPlatformUiHost.current
    val portalBound = portalState is PortalBindingState.Bound
    val supportsQrScan = host.capabilities.supportsCameraQrScanner
    val renderData = serviceDashboard(
        services, now, scheduleState, semesterStart, weatherState, expressState,
    )

    MainTabScaffold(
        selectedTab = selectedTab,
        onTabSelected = { index ->
            if (index == selectedTab) {
                if (index == 0) todayReselect++
                if (index == 2) serviceReselect++
                if (index == 3) settingsReselect++
            } else {
                serviceEditMode = false
                onSelectTab(index)
            }
        },
    ) { page, backdrop ->
        when (page) {
            0 -> TodayScheduleContent(
                uiState = TodayScheduleUiState.Success(
                    courses = todayCourses,
                    weekIndex = currentWeekNumber,
                    today = todayDate,
                    status = TodayStatus.Normal,
                    startDate = semesterStart,
                    totalWeeks = totalWeeks,
                    firstDayOfWeek = activeTable?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber,
                ),
                courseColorMaps = DEFAULT_SCHEDULE_COLOR_MAPS,
                dailyQuote = dailyQuote,
                nextSoonExam = renderData.upcomingExams.firstOrNull()?.let { exam ->
                    UpcomingExamBanner(
                        courseName = exam.record.courseName,
                        date = exam.record.date,
                        startTime = exam.record.startTime,
                        endTime = exam.record.endTime,
                        location = exam.record.location,
                        daysLeft = exam.daysUntil,
                    )
                },
                contentBackdrop = backdrop,
                tabReselectTrigger = todayReselect,
                actions = TodayScheduleActions(
                    onOpenAddCourse = { onOpenAddCourse(null) },
                    onOpenConversion = { onNavigateSubRoute(SharedRoute.CourseTableConversion) },
                    onOpenStyleSettings = { onNavigateSubRoute(SharedRoute.StyleSettings) },
                    onOpenManageTables = { onNavigateSubRoute(SharedRoute.ManageCourseTables) },
                    onOpenSettings = { onSelectTab(3) },
                    onOpenExamSchedule = { onNavigateSubRoute(SharedRoute.Exam) },
                    onOpenCampusMap = onOpenCampusMap,
                    onRefreshDailyQuote = onRefreshDailyQuote,
                ),
            )

            1 -> WeeklyScheduleContent(
                uiState = WeeklyScheduleContentState(
                    style = scheduleStyle,
                    showWeekends = showWeekends,
                    totalWeeks = totalWeeks,
                    timeSlots = timeSlots,
                    courseCache = mapOf(pagerMonday.toString() to mergedWeek),
                    currentMergedCourses = mergedWeek,
                    isSemesterSet = true,
                    semesterStartDate = semesterStart,
                    firstDayOfWeek = activeTable?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber,
                    currentWeekNumber = currentWeekNumber,
                    pagerMondayDate = pagerMonday,
                    currentSectionIndex = 1,
                ),
                contentBackdrop = backdrop,
                actions = WeeklyScheduleActions(
                    onUpdatePagerDate = { pagerMonday = it },
                    onOpenAddCourse = { onOpenAddCourse(it) },
                    onOpenConversion = { onNavigateSubRoute(SharedRoute.CourseTableConversion) },
                    onOpenStyleSettings = { onNavigateSubRoute(SharedRoute.StyleSettings) },
                    onOpenManageTables = { onNavigateSubRoute(SharedRoute.ManageCourseTables) },
                    onOpenCampusMap = onOpenCampusMap,
                    onOpenExamSchedule = { onNavigateSubRoute(SharedRoute.Exam) },
                ),
            )

            2 -> ServiceContent(
                layoutItems = layoutItems,
                renderData = renderData,
                lastAddedCardEvent = lastAddedCardEvent,
                contentBackdrop = backdrop,
                isEditMode = serviceEditMode,
                onEditModeChange = { serviceEditMode = it },
                isTabActive = isForeground && selectedTab == 2,
                reselectCounter = serviceReselect,
                extraSheetOpen = qrScanSheetOpen,
                idleEndAction = { backdropAlpha, shadowAlpha, backdrop ->
                    if (portalBound && supportsQrScan) {
                        PortalScanButton(backdropAlpha, shadowAlpha, backdrop, onOpenQrScan)
                    } else {
                        IconButton(
                            onClick = { onToggleDark(!darkTheme) },
                            backdrop = backdrop,
                            icon = vectorResource(Res.drawable.wb_sunny_24px),
                            contentDescription = "切换深浅色模式",
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    }
                },
                actions = ServiceHubActions(
                    onNavigate = { target ->
                        when (target) {
                            ServiceHubTarget.CampusCard -> onNavigateSubRoute(SharedRoute.CampusCard)
                            ServiceHubTarget.ElectricityCenter -> onNavigateSubRoute(SharedRoute.Electricity)
                            ServiceHubTarget.GradeCenter -> onNavigateSubRoute(SharedRoute.Grade)
                            ServiceHubTarget.ExamSchedule -> onNavigateSubRoute(SharedRoute.Exam)
                            ServiceHubTarget.FreeClassroom -> onNavigateSubRoute(SharedRoute.Classroom)
                            ServiceHubTarget.PocketUni -> onNavigateSubRoute(SharedRoute.PocketUni)
                            is ServiceHubTarget.SevenMa -> onNavigateSubRoute(SharedRoute.SevenMa(target.autoOpenScan))
                            ServiceHubTarget.ExpressDelivery -> onNavigateSubRoute(SharedRoute.Express)
                            is ServiceHubTarget.CampusMap -> onOpenCampusMap(target.initialQuery.orEmpty())
                            ServiceHubTarget.BusMap -> onNavigateSubRoute(SharedRoute.Bus)
                            ServiceHubTarget.CampusBooking -> onNavigateSubRoute(SharedRoute.Booking)
                            ServiceHubTarget.Library -> onNavigateSubRoute(SharedRoute.Library)
                            ServiceHubTarget.TodaySchedule -> onSelectTab(0)
                            ServiceHubTarget.ServiceHome -> onSelectTab(2)
                            is ServiceHubTarget.Bulletin -> { services.openSubscribed = target.initialSubscribedTab; onNavigateSubRoute(SharedRoute.Bulletin) }
                        }
                    },
                        onBulletinItemClick = { item -> onOpenBulletinDetail(item) },
                    onBulletinRetry = { scope.launch { runtime.bulletinRepository.refreshPreview() } },
                    onMarkExpressPickedUp = { id ->
                        scope.launch { runtime.expressRepository.markParcelPickedUp(id) }
                    },
                    onRefreshWeather = {
                        scope.launch { runtime.weatherRepository.refresh(force = true) }
                    },
                    onEnsureWeatherRadarLoaded = {
                        scope.launch { runtime.weatherRepository.ensureRadarLoaded() }
                    },
                    onFetchRadarTileBytes = { url ->
                        runtime.weatherRepository.fetchCachedTileBytes(url)
                    },
                    onConsumeLastAddedCardEvent = { lastAddedCardEvent = null },
                    onSaveLayoutOrder = { items ->
                        scope.launch { runtime.serviceLayoutRepository.saveOrder(items) }
                    },
                    onResizeLayoutItem = { id, span ->
                        scope.launch { runtime.serviceLayoutRepository.resizeItem(id, span) }
                    },
                    onRemoveLayoutItem = { id ->
                        scope.launch { runtime.serviceLayoutRepository.removeItem(id) }
                    },
                    onAddFunctionalCard = { type, span ->
                        scope.launch {
                            val created = runtime.serviceLayoutRepository.addFunctionalCard(type, span)
                            if (created != null) {
                                lastAddedCardEvent = created.id to currentTimeMillis()
                            }
                        }
                    },
                    onAddSectionHeader = { presetKey, customTitle ->
                        scope.launch {
                            val created = runtime.serviceLayoutRepository.addSectionHeader(presetKey, customTitle)
                            lastAddedCardEvent = created.id to currentTimeMillis()
                        }
                    },
                    onRenameSectionHeader = { id, newTitle ->
                        scope.launch { runtime.serviceLayoutRepository.renameSectionHeader(id, newTitle) }
                    },
                    onApplyLayoutPreset = { preset ->
                        scope.launch { runtime.serviceLayoutRepository.applyPreset(preset) }
                    },
                    onExportLayoutShareCode = { runtime.serviceLayoutRepository.exportShareCode() },
                    onImportLayoutShareCode = { raw, cb ->
                        scope.launch {
                            val ok = runtime.serviceLayoutRepository.importShareCode(raw)
                            cb(ok)
                        }
                    },
                    onResetLayoutToDefault = {
                        scope.launch { runtime.serviceLayoutRepository.resetToDefault() }
                    },
                ),
            )

            else -> SettingsContent(
                uiState = SettingsContentUiState(
                    dailyAutoSyncSchedule = false,
                    showWeekends = showWeekends,
                    showNonCurrentWeekCourses = showNonCurrentWeek,
                    showExamsInSchedule = showExamsInSchedule,
                    themeMode = themeMode,
                    startScreen = startScreen,
                    showCourseTableConversionEntry = true,
                    showManageCourseTablesEntry = true,
                    showCourseManagementEntry = true,
                    showScheduleToolsEntry = true,
                    showBackupEntry = false,
                    showReminderEntry = false,
                    showWidgetEntry = false,
                    showLanguageSelector = false,
                ),
                contentBackdrop = backdrop,
                reselectCounter = settingsReselect,
                endAction = if (portalBound && supportsQrScan) {
                    { backdropAlpha, shadowAlpha, backdrop ->
                        PortalScanButton(backdropAlpha, shadowAlpha, backdrop, onOpenQrScan)
                    }
                } else {
                    null
                },
                headerCard = {
                    SharedPortalPassportCard(
                        portalState = portalState,
                        profile = portalProfile,
                        onClick = onOpenPortalAccount,
                    )
                },
                actions = SettingsContentActions(
                    onOpenCourseTableConversion = { onNavigateSubRoute(SharedRoute.CourseTableConversion) },
                    onOpenManageCourseTables = { onNavigateSubRoute(SharedRoute.ManageCourseTables) },
                    onOpenCourseManagement = { onNavigateSubRoute(SharedRoute.CourseManagement) },
                    onOpenQuickActions = { onNavigateSubRoute(SharedRoute.QuickActions) },
                    onOpenStyleSettings = { onNavigateSubRoute(SharedRoute.StyleSettings) },
                    onShowWeekendsChanged = onShowWeekendsChanged,
                    onShowNonCurrentWeekChanged = onShowNonCurrentWeekChanged,
                    onShowExamsInScheduleChanged = onShowExamsInScheduleChanged,
                    onOpenThemeSettings = { onNavigateSubRoute(SharedRoute.ThemeSettings) },
                    onStartScreenChanged = onStartScreenChanged,
                    onOpenMoreOptions = { onNavigateSubRoute(SharedRoute.MoreOptions) },
                ),
            )
        }
    }
}
