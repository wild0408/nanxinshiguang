package com.wild0408.nanxinshiguang.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.motion.TransitionLayerSnapshot
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.PlatformBackHandler
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.vpn.VpnNetworkState
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalScanButton
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalPassportCard
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamDateUtils
import com.wild0408.nanxinshiguang.feature.schedule.data.buildScheduleWeekCache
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
import com.wild0408.nanxinshiguang.uishared.resources.service_net_off_campus
import com.wild0408.nanxinshiguang.uishared.resources.service_net_on_campus
import com.wild0408.nanxinshiguang.uishared.resources.service_net_probing
import com.wild0408.nanxinshiguang.uishared.resources.service_net_vpn_connecting
import com.wild0408.nanxinshiguang.uishared.resources.service_net_vpn_ready
import com.wild0408.nanxinshiguang.uishared.resources.service_net_vpn_established
import com.wild0408.nanxinshiguang.uishared.resources.wb_sunny_24px
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun SharedMainTabShell(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isForeground: Boolean,
    darkTheme: Boolean,
    themeMode: SharedThemeMode,
    scheduleStyle: ScheduleGridStyleComposed,
    wallpaperBitmap: ImageBitmap?,
    wallpaperBlurDp: Float,
    wallpaperDimAlpha: Float,
    showWeekends: Boolean,
    showNonCurrentWeek: Boolean,
    showExamsInSchedule: Boolean,
    dailyAutoSyncSchedule: Boolean,
    lastScheduleAutoSyncDate: String,
    exams: List<ExamRecord>,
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
    onDailyAutoSyncChanged: (Boolean) -> Unit,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onOpenAddCourse: (String?) -> Unit,
    onOpenCampusMap: (String) -> Unit,
    onNavigateSubRoute: (SharedRoute) -> Unit,
    onOpenServiceMorph: ((SharedRoute, sourceId: String, cardRect: Rect, snapshot: TransitionLayerSnapshot?) -> Unit)? = null,
    onOpenBulletinDetail: (BulletinItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var todayReselect by remember { mutableIntStateOf(0) }
    var serviceReselect by remember { mutableIntStateOf(0) }
    var settingsReselect by remember { mutableIntStateOf(0) }
    var serviceEditMode by remember { mutableStateOf(false) }

    PlatformBackHandler(enabled = isForeground && selectedTab == 2 && serviceEditMode) {
        serviceEditMode = false
    }

    val now = rememberCampusTime()
    val todayDate = now.date
    val activeTable = scheduleState.activeTable
    val firstDay = DayOfWeek(activeTable?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber)
    val mondayDate = ScheduleExamDateUtils.weekMondayOf(todayDate, firstDay)
    var pagerMonday by remember(firstDay) { mutableStateOf(mondayDate) }
    val totalWeeks = (activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
    val semesterStart = remember(activeTable?.semesterStartDateIso, mondayDate, firstDay) {
        val start = runCatching { LocalDate.parse(activeTable?.semesterStartDateIso.orEmpty()) }.getOrNull()
        start?.let { ScheduleExamDateUtils.weekMondayOf(it, firstDay) } ?: mondayDate
    }
    val currentWeekNumber = (((mondayDate.toEpochDays() - semesterStart.toEpochDays()) / 7).toInt() + 1)
        .coerceIn(1, totalWeeks)
    val timeSlots = scheduleState.timeSlots
    val activeCourses = scheduleState.activeCourses
    val visibleExams = if (showExamsInSchedule) exams else emptyList()
    val weekCache = remember(
        activeCourses, visibleExams, timeSlots, semesterStart, totalWeeks, firstDay,
        showNonCurrentWeek, scheduleStyle.scheduleMode,
    ) {
        buildScheduleWeekCache(
            activeCourses, visibleExams, timeSlots, semesterStart, totalWeeks, firstDay,
            showNonCurrentWeek, scheduleStyle.scheduleMode,
        )
    }
    val todayCourses = remember(activeCourses, todayDate, currentWeekNumber, timeSlots, visibleExams) {
        val courses = activeCourses
            .filter { it.day == todayDate.dayOfWeek.isoDayNumber && (it.weeks.isEmpty() || currentWeekNumber in it.weeks) }
            .map { c ->
                TodayCourseItem(
                    course = c,
                    startTime = c.customStartTime ?: timeSlots.firstOrNull { it.number == c.startSection }?.startTime,
                    endTime = c.customEndTime ?: timeSlots.firstOrNull { it.number == c.endSection }?.endTime,
                )
            }
        val examItems = ScheduleExamDateUtils.examsOnDate(visibleExams, todayDate).mapNotNull { exam ->
            val item = ScheduleExamDateUtils.toVirtualScheduleCourseItem(exam, currentWeekNumber) ?: return@mapNotNull null
            TodayCourseItem(item, item.customStartTime, item.customEndTime, exam)
        }
        (courses + examItems).sortedBy { it.startTime }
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
                    courseCache = weekCache.weeks,
                    examRecordsByCourseId = weekCache.examRecords,
                    currentMergedCourses = weekCache.weeks[pagerMonday.toString()].orEmpty(),
                    isSemesterSet = true,
                    semesterStartDate = semesterStart,
                    firstDayOfWeek = activeTable?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber,
                    currentWeekNumber = currentWeekNumber,
                    pagerMondayDate = pagerMonday,
                    currentSectionIndex = 1,
                ),
                contentBackdrop = backdrop,
                hasWallpaper = wallpaperBitmap != null,
                wallpaperContentKey = listOf(wallpaperBitmap, wallpaperBlurDp, wallpaperDimAlpha),
                wallpaperBackground = if (wallpaperBitmap != null) {
                    {
                        Image(
                            bitmap = wallpaperBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (wallpaperBlurDp > 0.5f) Modifier.blur(wallpaperBlurDp.dp) else Modifier),
                        )
                        if (wallpaperDimAlpha > 0.005f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = wallpaperDimAlpha.coerceIn(0f, 0.85f))),
                            )
                        }
                    }
                } else {
                    null
                },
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
                isRefreshing = renderData.bulletinLoading || renderData.weatherState.isRefreshing,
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
                    onNavigateWithMorph = if (onOpenServiceMorph != null) {
                        { target, sourceId, rect, snapshot ->
                            when (target) {
                                ServiceHubTarget.TodaySchedule -> onSelectTab(0)
                                ServiceHubTarget.ServiceHome -> onSelectTab(2)
                                else -> {
                                    val route = when (target) {
                                        ServiceHubTarget.CampusCard -> SharedRoute.CampusCard
                                        ServiceHubTarget.ElectricityCenter -> SharedRoute.Electricity
                                        ServiceHubTarget.GradeCenter -> SharedRoute.Grade
                                        ServiceHubTarget.ExamSchedule -> SharedRoute.Exam
                                        ServiceHubTarget.FreeClassroom -> SharedRoute.Classroom
                                        ServiceHubTarget.PocketUni -> SharedRoute.PocketUni
                                        is ServiceHubTarget.SevenMa -> SharedRoute.SevenMa(target.autoOpenScan)
                                        ServiceHubTarget.ExpressDelivery -> SharedRoute.Express
                                        is ServiceHubTarget.CampusMap -> SharedRoute.CampusMap(target.initialQuery.orEmpty())
                                        ServiceHubTarget.BusMap -> SharedRoute.Bus
                                        ServiceHubTarget.CampusBooking -> SharedRoute.Booking
                                        ServiceHubTarget.Library -> SharedRoute.Library
                                        is ServiceHubTarget.Bulletin -> {
                                            services.openSubscribed = target.initialSubscribedTab
                                            SharedRoute.Bulletin
                                        }
                                        ServiceHubTarget.TodaySchedule, ServiceHubTarget.ServiceHome -> SharedRoute.Shell
                                    }
                                    onOpenServiceMorph(route, sourceId, rect, snapshot)
                                }
                            }
                        }
                    } else {
                        null
                    },
                        onBulletinItemClick = { item -> onOpenBulletinDetail(item) },
                    onBulletinRetry = { scope.launch { runtime.bulletinRepository.refreshPreview() } },
                    onMarkExpressPickedUp = { id ->
                        scope.launch { runtime.expressRepository.markParcelPickedUp(id) }
                    },
                    onRefreshWeather = {
                        scope.launch { runtime.weatherRepository.refresh(force = true) }
                    },
                    onRefreshAll = {
                        scope.launch {
                            runtime.weatherRepository.refresh(force = true)
                            runtime.bulletinRepository.refreshPreview()
                        }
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

            else -> {
                val vpnState by services.vpnState.collectAsState()
                val detector = runtime.campusVpnEngine?.detector
                var networkState by remember { mutableStateOf(VpnNetworkState.Unknown) }
                var networkProbing by remember { mutableStateOf(false) }
                val networkChangeVersion = if (detector != null) {
                    detector.networkChangeVersion.collectAsState().value
                } else {
                    0L
                }

                fun triggerNetworkProbe(force: Boolean) {
                    val d = detector ?: return
                    scope.launch {
                        networkProbing = true
                        networkState = runCatching {
                            if (force) d.refresh() else d.detect()
                        }.getOrDefault(VpnNetworkState.Unknown)
                        networkProbing = false
                    }
                }

                LaunchedEffect(portalBound, detector, networkChangeVersion) {
                    if (portalBound && detector != null) {
                        triggerNetworkProbe(force = false)
                    }
                }

                SettingsContent(
                    uiState = SettingsContentUiState(
                        dailyAutoSyncSchedule = dailyAutoSyncSchedule,
                        lastScheduleAutoSyncDate = lastScheduleAutoSyncDate,
                        showWeekends = showWeekends,
                        showNonCurrentWeekCourses = showNonCurrentWeek,
                        showExamsInSchedule = showExamsInSchedule,
                        themeMode = themeMode,
                        startScreen = startScreen,
                        showCourseTableConversionEntry = true,
                        showManageCourseTablesEntry = true,
                        showCourseManagementEntry = true,
                        showScheduleToolsEntry = true,
                        showBackupEntry = true,
                        showReminderEntry = LocalPlatformUiHost.current.capabilities.supportsLocalNotifications,
                        showWidgetEntry = false,
                        showLanguageSelector = false,
                    ),
                    contentBackdrop = backdrop,
                    reselectCounter = settingsReselect,
                    extraBackdropKey = listOf(portalState, portalProfile, networkState, networkProbing, vpnState),
                    endAction = if (portalBound && supportsQrScan) {
                        { backdropAlpha, shadowAlpha, backdrop ->
                            PortalScanButton(backdropAlpha, shadowAlpha, backdrop, onOpenQrScan)
                        }
                    } else {
                        null
                    },
                    headerCard = {
                        val showNetworkPill = portalBound && detector != null && (
                            networkProbing ||
                                networkState != VpnNetworkState.Unknown ||
                                vpnState !is CampusVpnGateway.State.Disconnected
                            )
                        val isOnCampus = networkState == VpnNetworkState.OnCampus
                        val verified = (vpnState as? CampusVpnGateway.State.Ready)?.reachedTarget == true
                        val pillText = if (showNetworkPill) {
                            when {
                                vpnState is CampusVpnGateway.State.Connecting ->
                                    stringResource(Res.string.service_net_vpn_connecting)
                                vpnState is CampusVpnGateway.State.Ready && !isOnCampus ->
                                    stringResource(if (verified) Res.string.service_net_vpn_ready else Res.string.service_net_vpn_established)
                                networkProbing && networkState == VpnNetworkState.Unknown ->
                                    stringResource(Res.string.service_net_probing)
                                isOnCampus -> stringResource(Res.string.service_net_on_campus)
                                else -> stringResource(Res.string.service_net_off_campus)
                            }
                        } else {
                            null
                        }
                        val passportGreen = Color(0xFF2E9E5B)
                        val pillColor = when {
                            vpnState is CampusVpnGateway.State.Connecting -> NexioTheme.colorScheme.primary
                            verified && !isOnCampus -> passportGreen
                            networkProbing && networkState == VpnNetworkState.Unknown ->
                                NexioTheme.colorScheme.onSurfaceVariantSummary
                            isOnCampus -> passportGreen
                            else -> NexioTheme.colorScheme.primary
                        }
                        SharedPortalPassportCard(
                            portalState = portalState,
                            profile = portalProfile,
                            statusPillText = pillText,
                            statusPillColor = pillColor,
                            onStatusPillClick = { triggerNetworkProbe(force = true) },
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
                        onDailyAutoSyncChanged = onDailyAutoSyncChanged,
                        onOpenThemeSettings = { onNavigateSubRoute(SharedRoute.ThemeSettings) },
                        onStartScreenChanged = onStartScreenChanged,
                        onOpenNotificationSettings = { onNavigateSubRoute(SharedRoute.NotificationSettings) },
                        onOpenBackupAndRestore = { onNavigateSubRoute(SharedRoute.Backup) },
                        onOpenMoreOptions = { onNavigateSubRoute(SharedRoute.MoreOptions) },
                        onOpenSemesterReport = { onNavigateSubRoute(SharedRoute.SemesterReport) },
                    ),
                )
            }
        }
    }
}
