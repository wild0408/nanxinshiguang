package com.wild0408.nanxinshiguang.app

import com.wild0408.nanxinshiguang.feature.schedule.ui.UpcomingExamBanner
import com.wild0408.nanxinshiguang.feature.booking.ui.LiveBooking
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.LivePocketUni
import com.wild0408.nanxinshiguang.feature.sevenma.ui.LiveSevenMa
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.ListView
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.NexioPopupHost
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCombinedBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveNavigationBar
import com.wild0408.nanxinshiguang.core.ui.components.HorizontalPageSwitch
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberPageSwitchState
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinBaseTheme
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressActions
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContent
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.onboarding.ui.SharedOnboardingHost
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialImportResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.portal.data.resolvedAccountId
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalAccountContent
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalBindSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalPassportCard
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalQrScanSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.mergeScheduleCourseItems
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleUiState
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayStatus
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContentState
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceContent
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubActions
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubTarget
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseSheetContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableConversionContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.ManageCourseTablesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.OpenSourceLicensesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedCourseScheme
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedSystemDiagnostics
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SystemDiagnosticsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsActions
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsUiState
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.nav_course_schedule
import com.wild0408.nanxinshiguang.uishared.resources.nav_service
import com.wild0408.nanxinshiguang.uishared.resources.nav_settings
import com.wild0408.nanxinshiguang.uishared.resources.nav_today_schedule
import com.wild0408.nanxinshiguang.uishared.resources.qr_code_scanner_24px
import com.wild0408.nanxinshiguang.uishared.resources.wb_sunny_24px
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/**
 * 宿主元数据：供 iOS / 鸿蒙 / 桌面端共享入口展示平台标识与版本号。
 */
@Immutable
data class MultiplatformHostInfo(
    val platformLabel: String,
    val versionName: String = "2.17.0",
    val versionCode: Int = 35,
)

private sealed interface SharedRoute {
    data object Shell : SharedRoute
    data object PortalAccount : SharedRoute
    data object Exam : SharedRoute
    data object Classroom : SharedRoute
    data object Library : SharedRoute
    data object Electricity : SharedRoute
    data object Grade : SharedRoute
    data object PocketUni : SharedRoute
    data object Booking : SharedRoute
    data object CampusCard : SharedRoute
    data class SevenMa(val autoOpenScan: Boolean = false) : SharedRoute
    data object Bus : SharedRoute
    data class CampusMap(val initialQuery: String = "") : SharedRoute
    data object Express : SharedRoute
    data object Bulletin : SharedRoute
    data class BulletinDetail(val item: BulletinItem) : SharedRoute
    data object ThemeSettings : SharedRoute
    data object StyleSettings : SharedRoute
    data object MoreOptions : SharedRoute
    data object SystemDiagnostics : SharedRoute
    data object OpenSourceLicenses : SharedRoute
    data object ManageCourseTables : SharedRoute
    data object CourseTableConversion : SharedRoute
    data object CourseManagement : SharedRoute
    data class CourseDetail(val courseName: String) : SharedRoute
}

private fun SharedRoute.routeKey(): String = when (this) {
    SharedRoute.Shell -> "shell"
    SharedRoute.PortalAccount -> "portal_account"
    SharedRoute.Exam -> "exam"
    SharedRoute.Classroom -> "classroom"
    SharedRoute.Library -> "library"
    SharedRoute.Electricity -> "electricity"
    SharedRoute.Grade -> "grade"
    SharedRoute.PocketUni -> "pocketuni"
    SharedRoute.Booking -> "booking"
    SharedRoute.CampusCard -> "campuscard"
    is SharedRoute.SevenMa -> "sevenma:$autoOpenScan"
    SharedRoute.Bus -> "bus"
    is SharedRoute.CampusMap -> "campusmap:$initialQuery"
    SharedRoute.Express -> "express"
    SharedRoute.Bulletin -> "bulletin"
    is SharedRoute.BulletinDetail -> "bulletin_detail:${item.id.ifBlank { item.url }}"
    SharedRoute.ThemeSettings -> "theme_settings"
    SharedRoute.StyleSettings -> "style_settings"
    SharedRoute.MoreOptions -> "more_options"
    SharedRoute.SystemDiagnostics -> "system_diagnostics"
    SharedRoute.OpenSourceLicenses -> "open_source_licenses"
    SharedRoute.ManageCourseTables -> "manage_course_tables"
    SharedRoute.CourseTableConversion -> "course_table_conversion"
    SharedRoute.CourseManagement -> "course_management"
    is SharedRoute.CourseDetail -> "course_detail:$courseName"
}

/** 保持下层路由组合存活但停止绘制与命中测试，返回时滚动位置与页面数据原样保留。 */
private fun Modifier.keepComposedHidden(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {}
}

private fun MultiplatformAppPrefs.toThemeMode(): SharedThemeMode =
    SharedThemeMode.entries.firstOrNull { it.name == themeModeName } ?: SharedThemeMode.LIGHT

private fun MultiplatformAppPrefs.toMaterialLevel(): NexioMaterialLevel =
    NexioMaterialLevel.entries.firstOrNull { it.name == materialLevelName } ?: NexioMaterialLevel.Soft

private fun MultiplatformAppPrefs.toStartScreen(): SharedStartScreen =
    SharedStartScreen.entries.firstOrNull { it.name == startScreenName } ?: SharedStartScreen.COURSE_SCHEDULE

private fun MultiplatformAppPrefs.toScheduleStyle(): ScheduleGridStyleComposed =
    ScheduleGridStyleComposed.DEFAULT.copy(
        sectionHeight = sectionHeightDp.dp,
        courseBlockCornerRadius = courseCornerRadiusDp.dp,
        courseBlockAlpha = courseBlockAlpha,
        fontScale = fontScale,
        hideGridLines = hideGridLines,
        hideSectionTime = hideSectionTime,
        hideDateUnderDay = hideDateUnderDay,
        hideLocation = hideLocation,
        hideTeacher = hideTeacher,
        textAlignCenterHorizontal = textAlignCenterHorizontal,
    )

/**
 * 跨平台统一根 Composable（供 iOS `MainViewController`、鸿蒙 `OhosMain` 及精简宿主直接挂载）：
 * - 注入 [PlatformUiHost] 与 [ToastManager]；
 * - 通过 [MultiplatformRuntime] 接入真实跨平台磁盘持久化（外观设置、课表、Bento 布局、天气缓存、快递包裹、每日一言）；
 * - 完整承载 4 主 Tab（今日 / 课表 / 服务 / 设置）与核心共享二级页。
 */
@Composable
fun NanxinMultiplatformRoot(
    platformHost: PlatformUiHost,
    hostInfo: MultiplatformHostInfo,
    runtime: MultiplatformRuntime? = null,
) {
    val resolvedRuntime = runtime ?: remember { MultiplatformRuntime() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(platformHost) {
        ToastManager.install { message -> platformHost.showToast(message) }
    }
    LaunchedEffect(resolvedRuntime) {
        resolvedRuntime.warmLoad()
    }

    val prefs by resolvedRuntime.prefsRepository.state.collectAsState()
    val prefsLoaded by resolvedRuntime.prefsRepository.isLoaded.collectAsState()
    val scheduleState by resolvedRuntime.scheduleRepository.state.collectAsState()
    val layoutItems by resolvedRuntime.serviceLayoutRepository.items.collectAsState()
    val weatherState by resolvedRuntime.weatherRepository.state.collectAsState()
    val expressState by resolvedRuntime.expressRepository.state.collectAsState()
    val portalState by resolvedRuntime.portalCredentialRepository.state.collectAsState()
    val portalProfile by resolvedRuntime.portalCredentialRepository.profile.collectAsState()
    val portalOwner = (portalState as? PortalBindingState.Bound)?.bundle?.resolvedAccountId()

    // 门户凭据就绪/变更后立即触发校园 VPN 检查与建立，不等待天气等可能联网的预热项。
    LaunchedEffect(portalOwner) {
        val engine = resolvedRuntime.campusVpnEngine ?: return@LaunchedEffect
        if (portalOwner != null) {
            engine.onAppReady()
        } else {
            engine.reset()
        }
    }

    var showPortalBindSheet by remember { mutableStateOf(false) }
    var portalVerifying by remember { mutableStateOf(false) }
    var portalSyncingSchedule by remember { mutableStateOf(false) }
    var portalVerifyBadge by remember { mutableStateOf(SharedVerifyBadgeState.IDLE) }
    var portalVerifyDetail by remember { mutableStateOf<String?>(null) }
    var pendingImportKeyBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showImportKeyPwdDialog by remember { mutableStateOf(false) }
    var onboardingReplay by remember { mutableStateOf(false) }
    var onboardingLoginContinuation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showQrScanSheet by remember { mutableStateOf(false) }

    var showCourseSheet by remember { mutableStateOf(false) }
    var courseSheetToken by remember { mutableIntStateOf(0) }
    var editingOriginalCourseName by remember { mutableStateOf<String?>(null) }
    var draftCourseName by remember { mutableStateOf("") }
    var draftSchemes by remember { mutableStateOf(listOf<SharedCourseScheme>()) }

    val themeMode = prefs.toThemeMode()
    val materialLevel = prefs.toMaterialLevel()
    val startScreen = prefs.toStartScreen()
    val showOnboarding = prefsLoaded && (!prefs.hasCompletedOnboarding || onboardingReplay)
    val scheduleStyle = prefs.toScheduleStyle()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        SharedThemeMode.FOLLOW_SYSTEM -> systemDark
        SharedThemeMode.LIGHT -> false
        SharedThemeMode.DARK -> true
    }

    var routeStack by remember { mutableStateOf(listOf<SharedRoute>(SharedRoute.Shell)) }
    val topRoute = routeStack.last()
    fun push(route: SharedRoute) {
        routeStack = routeStack + route
    }
    fun popRoute() {
        if (routeStack.size > 1) routeStack = routeStack.dropLast(1)
    }
    fun openCourseEditor(courseId: String?) {
        val totalWeeks = (scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
        val target = courseId?.let { id -> scheduleState.activeCourses.firstOrNull { it.id == id } }
        if (target == null) {
            editingOriginalCourseName = null
            draftCourseName = ""
            draftSchemes = listOf(
                SharedCourseScheme(
                    id = "scheme_${randomUuidV4().take(8)}",
                    day = 1,
                    startSection = 1,
                    endSection = 2,
                    weeks = (1..totalWeeks).toSet(),
                ),
            )
        } else {
            editingOriginalCourseName = target.name
            draftCourseName = target.name
            val matched = scheduleState.activeCourses.filter { it.name == target.name }
            draftSchemes = matched.map { c ->
                val start = c.startSection ?: 1
                SharedCourseScheme(
                    id = c.id,
                    teacher = c.teacher,
                    position = c.position,
                    day = c.day,
                    startSection = start,
                    endSection = c.endSection ?: start,
                    weeks = c.weeks.toSet().ifEmpty { (1..totalWeeks).toSet() },
                    colorIndex = c.colorInt.coerceAtLeast(0),
                )
            }
        }
        courseSheetToken += 1
        showCourseSheet = true
    }

    val portalBound = portalState is PortalBindingState.Bound
    val supportsQrScan = platformHost.capabilities.supportsCameraQrScanner
    fun syncPortalSchedule(openPortalOnMissing: Boolean = true) {
        if (resolvedRuntime.portalCredentialRepository.state.value !is PortalBindingState.Bound) {
            ToastManager.show("请先绑定统一门户")
            if (openPortalOnMissing) push(SharedRoute.PortalAccount)
            return
        }
        if (portalSyncingSchedule) return
        scope.launch {
            portalSyncingSchedule = true
            resolvedRuntime.portalSession.fetchCurrentCourseSchedule()
                .onSuccess { synced ->
                    resolvedRuntime.scheduleRepository.importPortalSchedule(
                        semesterName = synced.semesterName,
                        semesterStartDateIso = synced.semesterStartDateIso,
                        totalWeeks = synced.totalWeeks,
                        timeSlots = synced.timeSlots,
                        courses = synced.courses,
                    )
                    ToastManager.show("已同步「${synced.semesterName}」共 ${synced.courses.size} 节课程")
                }
                .onFailure { err ->
                    ToastManager.show(friendlyErrorMessage(err, "同步教务课表失败"))
                }
            portalSyncingSchedule = false
        }
    }
    // 首屏必须跟随“启动主页”设置：今日课表 = Tab 0，周课表 = Tab 1。
    // 等本地设置加载完成后再决定首屏，避免先闪一下默认服务页。
    var activeTab by remember { mutableIntStateOf(-1) }
    LaunchedEffect(prefsLoaded, startScreen) {
        if (prefsLoaded && activeTab < 0) {
            activeTab = when (startScreen) {
                SharedStartScreen.TODAY_SCHEDULE -> 0
                SharedStartScreen.COURSE_SCHEDULE -> 1
            }
        }
    }
    val services = rememberCampusServices(
        resolvedRuntime,
        portalState,
        topRoute == SharedRoute.Shell && (activeTab == 2 || activeTab == 0),
    )
    val bindPortal: () -> Unit = { push(SharedRoute.PortalAccount) }
    var expressUiState by remember { mutableStateOf(ExpressContentUiState()) }

    val fallbackQuote = remember { DailyQuote("明德格物，立己达人。", "——《南信大校训》") }
    var dailyQuote by remember { mutableStateOf(fallbackQuote) }
    LaunchedEffect(resolvedRuntime) {
        resolvedRuntime.dailyQuoteRepository.current()?.let { dailyQuote = it }
    }

    CompositionLocalProvider(LocalPlatformUiHost provides platformHost) {
        NanxinBaseTheme(
            darkTheme = darkTheme,
            materialLevel = materialLevel,
            trueProgressiveBlur = prefs.trueProgressiveBlur,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val saveableStateHolder = rememberSaveableStateHolder()
                routeStack.forEachIndexed { layerIndex, entry ->
                    val isTopLayer = layerIndex == routeStack.lastIndex
                    val layerKey = "$layerIndex:${entry.routeKey()}"
                    key(layerKey) {
                        saveableStateHolder.SaveableStateProvider(layerKey) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (isTopLayer) Modifier else Modifier.keepComposedHidden()),
                            ) {
                                when (entry) {
                    SharedRoute.Shell -> if (activeTab >= 0) SharedMainTabShell(
                        selectedTab = activeTab,
                        onSelectTab = { activeTab = it },
                        isForeground = isTopLayer,
                        darkTheme = darkTheme,
                        themeMode = themeMode,
                        scheduleStyle = scheduleStyle,
                        showWeekends = prefs.showWeekends,
                        showNonCurrentWeek = prefs.showNonCurrentWeek,
                        showExamsInSchedule = prefs.showExamsInSchedule,
                        startScreen = startScreen,
                        scheduleState = scheduleState,
                        layoutItems = layoutItems,
                        weatherState = weatherState,
                        expressState = expressState,
                        portalState = portalState,
                        portalProfile = portalProfile,
                        dailyQuote = dailyQuote,
                        services = services,
                        runtime = resolvedRuntime,
                        onOpenPortalAccount = { push(SharedRoute.PortalAccount) },
                        onOpenQrScan = { showQrScanSheet = true },
                        qrScanSheetOpen = showQrScanSheet,
                        onRefreshDailyQuote = {
                            scope.launch {
                                resolvedRuntime.dailyQuoteRepository.refresh()?.let { dailyQuote = it }
                            }
                        },
                        onToggleDark = { isDark ->
                            val next = if (isDark) SharedThemeMode.DARK else SharedThemeMode.LIGHT
                            scope.launch {
                                resolvedRuntime.prefsRepository.update { it.copy(themeModeName = next.name) }
                            }
                        },
                        onShowWeekendsChanged = { v ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(showWeekends = v) } }
                        },
                        onShowNonCurrentWeekChanged = { v ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(showNonCurrentWeek = v) } }
                        },
                        onShowExamsInScheduleChanged = { v ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(showExamsInSchedule = v) } }
                        },
                        onStartScreenChanged = { s ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(startScreenName = s.name) } }
                        },
                        onOpenAddCourse = { courseId -> openCourseEditor(courseId) },
                        onOpenCampusMap = { query -> push(SharedRoute.CampusMap(query)) },
                        onNavigateSubRoute = { push(it) },
                        onOpenBulletinDetail = { item -> push(SharedRoute.BulletinDetail(item)) },
                    ) else Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NexioTheme.colorScheme.surface),
                    )

                    SharedRoute.PortalAccount -> SharedPortalAccountContent(
                        portalState = portalState,
                        profile = portalProfile,
                        verifying = portalVerifying,
                        syncingSchedule = portalSyncingSchedule,
                        verifyBadge = portalVerifyBadge,
                        verifyDetail = portalVerifyDetail,
                        supportsKeyFileTransfer = platformHost.capabilities.supportsKeyFileTransfer,
                        onVerifyPasskey = {
                            scope.launch {
                                portalVerifying = true
                                portalVerifyDetail = null
                                when (val res = resolvedRuntime.portalSession.verifyCredential()) {
                                    is KtorPortalLoginOutcome.Success -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.VERIFIED
                                        val prof = resolvedRuntime.portalSession.fetchUserProfile(force = false)
                                        portalVerifyDetail = if (prof.isSuccess) {
                                            "免密登录状态正常，已同步最新校园身份资料"
                                        } else {
                                            "通行密钥验证通过"
                                        }
                                    }
                                    is KtorPortalLoginOutcome.CredentialInvalid -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.INVALID
                                        portalVerifyDetail = res.message
                                    }
                                    is KtorPortalLoginOutcome.NetworkError -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.NETWORK_ERROR
                                        portalVerifyDetail = res.message
                                    }
                                    is KtorPortalLoginOutcome.MultiFactorRequired -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.INVALID
                                        portalVerifyDetail = res.message
                                    }
                                    is KtorPortalLoginOutcome.Error -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.INVALID
                                        portalVerifyDetail = res.message
                                    }
                                }
                                portalVerifying = false
                            }
                        },
                        onOpenBind = { showPortalBindSheet = true },
                        onExportKeyWithPassword = { pwd ->
                            val bound = portalState as? PortalBindingState.Bound
                            if (bound == null) {
                                ToastManager.show("尚未绑定统一门户")
                            } else {
                                val bytes = resolvedRuntime.portalCredentialTransfer
                                    .export(bound.bundle, portalProfile, pwd)
                                if (bytes == null) {
                                    ToastManager.show("导出密钥失败")
                                } else {
                                    val started = platformHost.saveFileBytes(
                                        suggestedFileName = resolvedRuntime.portalCredentialTransfer.defaultFileName(),
                                        bytes = bytes,
                                    ) { ok ->
                                        ToastManager.show(if (ok) "加密密钥已导出" else "导出已取消或失败")
                                    }
                                    if (!started) {
                                        ToastManager.show("当前平台暂不支持文件导出")
                                    }
                                }
                            }
                        },
                        onImportKeyFile = {
                            val started = platformHost.pickFileBytes { bytes ->
                                if (bytes != null) {
                                    pendingImportKeyBytes = bytes
                                    showImportKeyPwdDialog = true
                                }
                            }
                            if (!started) {
                                ToastManager.show("当前平台暂不支持文件导入")
                            }
                        },
                        onSyncScheduleFromPortal = { syncPortalSchedule(openPortalOnMissing = false) },
                        onUnbind = {
                            scope.launch {
                                resolvedRuntime.portalSession.clear()
                                resolvedRuntime.portalCredentialRepository.clear()
                                portalVerifyBadge = SharedVerifyBadgeState.IDLE
                                portalVerifyDetail = null
                                ToastManager.show("已解除统一门户绑定")
                            }
                        },
                        portalSessionProvider = { resolvedRuntime.portalSession },
                        onQrLoginConfirmed = {
                            ToastManager.show("已确认电脑端统一身份认证登录")
                        },
                        onBack = { popRoute() },
                    )

                    is SharedRoute.CampusMap -> LiveCampusMap(
                        runtime = resolvedRuntime,
                        initialQuery = entry.initialQuery,
                        onOpenBus = { push(SharedRoute.Bus) },
                        onOpenClassroom = { push(SharedRoute.Classroom) },
                        onOpenSevenMa = { push(SharedRoute.SevenMa()) },
                        onBack = { popRoute() },
                    )
                    SharedRoute.Bus -> LiveBusMap(
                        runtime = resolvedRuntime,
                        onBack = { popRoute() },
                    )
                    SharedRoute.Exam -> LiveExams(services, bindPortal, { popRoute() })
                    SharedRoute.Classroom -> LiveClassrooms(services, bindPortal, { popRoute() })
                    SharedRoute.Library -> LiveLibrary(services, bindPortal, { popRoute() })
                    SharedRoute.Electricity -> LiveDorm(services, bindPortal, { popRoute() })
                    SharedRoute.Grade -> LiveGrades(services, bindPortal, { popRoute() })
                    SharedRoute.CampusCard -> LiveCard(services, bindPortal, { popRoute() })
                    SharedRoute.PocketUni -> LivePocketUni(resolvedRuntime, { popRoute() })
                    SharedRoute.Booking -> LiveBooking(resolvedRuntime, services.bound, bindPortal, { popRoute() })
                    SharedRoute.Express -> ExpressContent(
                        expressState = expressState,
                        uiState = expressUiState,
                        actions = ExpressActions(
                            onBack = { popRoute() },
                            onSelectTab = { tab ->
                                expressUiState = expressUiState.copy(selectedTab = tab, selectedStation = null)
                            },
                            onSelectStation = { station ->
                                expressUiState = expressUiState.copy(selectedStation = station)
                            },
                            onImportSmsText = { raw, onDone ->
                                scope.launch {
                                    val result = resolvedRuntime.expressRepository.importFromSmsText(raw)
                                    if (result.matchedCount == 0) {
                                        ToastManager.show("未识别到取件码")
                                        onDone(false)
                                    } else {
                                        ToastManager.show("已导入 ${result.addedCount} 件（重复 ${result.duplicateCount} 件）")
                                        onDone(true)
                                    }
                                }
                            },
                            onAddManualParcel = { code, station, carrier, onDone ->
                                scope.launch {
                                    val added = resolvedRuntime.expressRepository.addManualParcel(code, station, carrier)
                                    onDone(added != null)
                                }
                            },
                            onUpdateParcel = { id, code, station, carrier ->
                                scope.launch {
                                    resolvedRuntime.expressRepository.updateParcel(id, code, station, carrier)
                                }
                            },
                            onTogglePickedUp = { target ->
                                scope.launch { resolvedRuntime.expressRepository.togglePickedUp(target.id) }
                            },
                            onMarkStationPickedUp = { station ->
                                scope.launch { resolvedRuntime.expressRepository.markStationPickedUp(station) }
                            },
                            onDeleteParcel = { id ->
                                scope.launch { resolvedRuntime.expressRepository.deleteParcel(id) }
                            },
                            onClearPickedUp = {
                                scope.launch { resolvedRuntime.expressRepository.clearPickedUp() }
                            },
                            onOpenCampusMap = { push(SharedRoute.CampusMap(it)) },
                        ),
                    )

                    SharedRoute.Bulletin -> LiveBulletin(
                        services = services,
                        back = { popRoute() },
                        onOpenArticle = { item -> push(SharedRoute.BulletinDetail(item)) },
                    )
                    is SharedRoute.BulletinDetail -> LiveBulletinDetail(
                        services = services,
                        item = entry.item,
                        onBack = { popRoute() },
                    )
                    is SharedRoute.SevenMa -> LiveSevenMa(
                        runtime = resolvedRuntime,
                        onBack = { popRoute() },
                        autoOpenScan = entry.autoOpenScan,
                    )
                    SharedRoute.ThemeSettings -> ThemeSettingsContent(
                        uiState = ThemeSettingsUiState(
                            themeMode = themeMode,
                            materialLevel = materialLevel,
                            trueProgressiveBlur = prefs.trueProgressiveBlur,
                            showInteractionSection = false,
                        ),
                        actions = ThemeSettingsActions(
                            onThemeModeChanged = { mode ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(themeModeName = mode.name) }
                                }
                            },
                            onMaterialLevelChanged = { level ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(materialLevelName = level.name) }
                                }
                            },
                            onTrueProgressiveBlurChanged = { enabled ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(trueProgressiveBlur = enabled) }
                                }
                            },
                        ),
                        onBack = { popRoute() },
                    )

                    SharedRoute.StyleSettings -> StyleSettingsContent(
                        style = scheduleStyle,
                        savedWallpaperDim = 0f,
                        savedWallpaperBlur = 0f,
                        wallpaperBitmap = null,
                        showWallpaperSection = false,
                        actions = StyleSettingsContentActions(
                            onUpdateSectionHeight = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(sectionHeightDp = v) } }
                            },
                            onUpdateCornerRadius = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(courseCornerRadiusDp = v) } }
                            },
                            onUpdateAlpha = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(courseBlockAlpha = v) } }
                            },
                            onUpdateFontScale = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(fontScale = v) } }
                            },
                            onUpdateHideGridLines = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideGridLines = v) } }
                            },
                            onUpdateHideSectionTime = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideSectionTime = v) } }
                            },
                            onUpdateHideDateUnderDay = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideDateUnderDay = v) } }
                            },
                            onUpdateHideLocation = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideLocation = v) } }
                            },
                            onUpdateHideTeacher = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideTeacher = v) } }
                            },
                            onUpdateTextAlignCenterHorizontal = { v ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(textAlignCenterHorizontal = v) }
                                }
                            },
                            onResetStyleSettings = {
                                scope.launch { resolvedRuntime.prefsRepository.resetStyle() }
                            },
                        ),
                        onBack = { popRoute() },
                    )

                    SharedRoute.MoreOptions -> MoreOptionsContent(
                        state = MoreOptionsContentState(
                            versionName = hostInfo.versionName,
                            versionCode = hostInfo.versionCode,
                            platformFooterLabel = hostInfo.platformLabel,
                            diagnosticsText = "南信拾光 · ${hostInfo.platformLabel} v${hostInfo.versionName} (${hostInfo.versionCode})\n数据目录：${resolvedRuntime.filesDir}",
                            showUpdateSection = false,
                            showReplayOnboarding = true,
                            showSystemDiagnostics = true,
                            showOpenSourceLicenses = true,
                        ),
                        actions = MoreOptionsContentActions(
                            onReplayOnboarding = { onboardingReplay = true },
                            onOpenSystemDiagnostics = { push(SharedRoute.SystemDiagnostics) },
                            onOpenSourceLicenses = { push(SharedRoute.OpenSourceLicenses) },
                        ),
                        onBack = { popRoute() },
                    )

                    SharedRoute.SystemDiagnostics -> SystemDiagnosticsContent(
                        state = SharedSystemDiagnostics.createState(
                            versionName = hostInfo.versionName,
                            versionCode = hostInfo.versionCode,
                            platformLabel = hostInfo.platformLabel,
                            dataDirectory = resolvedRuntime.filesDir.toString(),
                            capabilities = platformHost.capabilities,
                            diagnosticsText = "南信拾光 · ${hostInfo.platformLabel} v${hostInfo.versionName} (${hostInfo.versionCode})\n数据目录：${resolvedRuntime.filesDir}",
                        ),
                        onBack = { popRoute() },
                    )

                    SharedRoute.OpenSourceLicenses -> OpenSourceLicensesContent(
                        onBack = { popRoute() },
                    )

                    SharedRoute.ManageCourseTables -> {
                        val tables = remember(scheduleState.tables) {
                            scheduleState.tables.map { CourseTableSummaryItem(it.id, it.name) }
                        }
                        ManageCourseTablesContent(
                            courseTables = tables,
                            currentActiveTableId = scheduleState.activeTableId,
                            onSwitchCourseTable = { id ->
                                scope.launch { resolvedRuntime.scheduleRepository.switchTable(id) }
                            },
                            onCreateNewCourseTable = { name ->
                                scope.launch { resolvedRuntime.scheduleRepository.createTable(name) }
                            },
                            onRenameCourseTable = { id, name ->
                                scope.launch { resolvedRuntime.scheduleRepository.renameTable(id, name) }
                            },
                            onDeleteCourseTable = { id ->
                                scope.launch { resolvedRuntime.scheduleRepository.deleteTable(id) }
                            },
                            onBack = { popRoute() },
                        )
                    }

                    SharedRoute.CourseTableConversion -> {
                        val activeTable = scheduleState.activeTable
                        CourseTableConversionContent(
                            tableName = activeTable?.name ?: "当前学期课表",
                            courseCount = scheduleState.activeCourses.size,
                            portalBound = portalBound,
                            syncing = portalSyncingSchedule,
                            supportsFileTransfer = platformHost.capabilities.supportsKeyFileTransfer,
                            onSyncFromPortal = { syncPortalSchedule(openPortalOnMissing = true) },
                            onOpenPortalAccount = { push(SharedRoute.PortalAccount) },
                            onExportJson = {
                                scope.launch {
                                    val json = resolvedRuntime.scheduleRepository.exportCurrentTableJson()
                                    val fileName = "nanxinshiguang-schedule-${currentTimeMillis()}.json"
                                    val started = platformHost.saveFileBytes(
                                        suggestedFileName = fileName,
                                        bytes = json.encodeToByteArray(),
                                    ) { ok ->
                                        ToastManager.show(if (ok) "课表已导出" else "导出已取消或失败")
                                    }
                                    if (!started) ToastManager.show("当前平台暂不支持文件导出")
                                }
                            },
                            onImportJson = {
                                val started = platformHost.pickFileBytes { bytes ->
                                    if (bytes != null) {
                                        val raw = bytes.decodeToString()
                                        scope.launch {
                                            resolvedRuntime.scheduleRepository
                                                .importTableJson(raw, preferredName = "导入的课表")
                                                .onSuccess { table -> ToastManager.show("已导入「${table.name}」") }
                                                .onFailure { err -> ToastManager.show(friendlyErrorMessage(err, "导入课表失败")) }
                                        }
                                    }
                                }
                                if (!started) ToastManager.show("当前平台暂不支持文件导入")
                            },
                            onBack = { popRoute() },
                        )
                    }

                    SharedRoute.CourseManagement -> {
                        val courses = remember(scheduleState.activeCourses) {
                            scheduleState.activeCourses
                                .groupBy { it.name }
                                .map { (name, list) -> CourseNameSummaryItem(name, list.size) }
                                .sortedBy { it.name }
                        }
                        CourseNameListContent(
                            courses = courses,
                            onAddCourse = { openCourseEditor(null) },
                            onOpenCourseDetail = { name -> push(SharedRoute.CourseDetail(name)) },
                            onBack = { popRoute() },
                        )
                    }

                    is SharedRoute.CourseDetail -> {
                        val courseName = entry.courseName
                        val instances = remember(courseName, scheduleState.activeCourses) {
                            scheduleState.activeCourses
                                .filter { it.name == courseName }
                                .map { c ->
                                    CourseInstanceSummaryItem(
                                        id = c.id,
                                        day = c.day,
                                        startSection = c.startSection,
                                        endSection = c.endSection,
                                        isCustomTime = c.isCustomTime,
                                        customStartTime = c.customStartTime,
                                        customEndTime = c.customEndTime,
                                        teacher = c.teacher,
                                        position = c.position,
                                        weeks = c.weeks,
                                    )
                                }
                        }
                        var selectionMode by remember(courseName) { mutableStateOf(false) }
                        var selectedIds by remember(courseName) { mutableStateOf(emptySet<String>()) }
                        CourseInstanceListContent(
                            courseName = courseName,
                            instances = instances,
                            isSelectionMode = selectionMode,
                            selectedCourseIds = selectedIds,
                            onToggleSelectionMode = {
                                selectionMode = !selectionMode
                                selectedIds = emptySet()
                            },
                            onToggleCourseSelection = { id ->
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            },
                            onDeleteSelected = {
                                val ids = selectedIds
                                scope.launch {
                                    ids.forEach { resolvedRuntime.scheduleRepository.deleteCourseById(it) }
                                    selectedIds = emptySet()
                                    selectionMode = false
                                    ToastManager.show("已删除选中时段")
                                }
                            },
                            onEditCourse = { courseId -> openCourseEditor(courseId) },
                            onBack = { popRoute() },
                        )
                    }
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.zIndex(20f)) {
                    SharedPortalBindSheet(
                        show = showPortalBindSheet,
                        createBinder = { resolvedRuntime.createPortalNativeBinder() },
                        onBound = { bundle ->
                            scope.launch {
                                resolvedRuntime.portalCredentialRepository.save(bundle)
                                portalVerifyBadge = SharedVerifyBadgeState.VERIFIED
                                portalVerifyDetail = null
                                resolvedRuntime.portalSession.fetchUserProfile(force = false)
                                val onboardingContinuation = onboardingLoginContinuation
                                onboardingLoginContinuation = null
                                if (onboardingContinuation != null) {
                                    onboardingContinuation()
                                    syncPortalSchedule(openPortalOnMissing = false)
                                }
                            }
                        },
                        onDismiss = {
                            showPortalBindSheet = false
                            onboardingLoginContinuation = null
                        },
                    )
                }

                AddEditCourseSheetContent(
                    show = showCourseSheet,
                    requestToken = courseSheetToken,
                    state = AddEditCourseContentState(
                        isEditing = !editingOriginalCourseName.isNullOrBlank(),
                        name = draftCourseName,
                        schemes = draftSchemes,
                        courseColorMaps = DEFAULT_SCHEDULE_COLOR_MAPS,
                        maxSlot = scheduleState.timeSlots.size.coerceAtLeast(12),
                        semesterTotalWeeks = (scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1),
                    ),
                    actions = AddEditCourseContentActions(
                        onNameChange = { draftCourseName = it },
                        onUpdateAllSchemesColor = { idx ->
                            draftSchemes = draftSchemes.map { it.copy(colorIndex = idx) }
                        },
                        onUpdateScheme = { id, transform ->
                            draftSchemes = draftSchemes.map { if (it.id == id) transform(it) else it }
                        },
                        onRemoveScheme = { id -> draftSchemes = draftSchemes.filterNot { it.id == id } },
                        onAddScheme = {
                            val totalWeeks = (scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
                            draftSchemes = draftSchemes + SharedCourseScheme(
                                id = "scheme_${randomUuidV4().take(8)}",
                                day = 1,
                                startSection = 1,
                                endSection = 2,
                                weeks = (1..totalWeeks).toSet(),
                                colorIndex = draftSchemes.firstOrNull()?.colorIndex ?: 0,
                            )
                        },
                        onSave = {
                            val cleanName = draftCourseName.trim()
                            if (cleanName.isNotEmpty() && draftSchemes.isNotEmpty()) {
                                val instances = draftSchemes.map { sc ->
                                    ScheduleCourseItem(
                                        id = sc.id.ifBlank { "course_${randomUuidV4().take(8)}" },
                                        name = cleanName,
                                        teacher = sc.teacher,
                                        position = sc.position,
                                        day = sc.day.coerceIn(1, 7),
                                        startSection = sc.startSection,
                                        endSection = sc.endSection,
                                        colorInt = sc.colorIndex.coerceAtLeast(0),
                                        weeks = sc.weeks.sorted(),
                                    )
                                }
                                val originalName = editingOriginalCourseName
                                scope.launch {
                                    resolvedRuntime.scheduleRepository.saveCourseInstances(
                                        originalCourseName = originalName,
                                        newCourseName = cleanName,
                                        instances = instances,
                                    )
                                }
                                ToastManager.show("已保存课程「$cleanName」")
                                showCourseSheet = false
                            }
                        },
                        onDelete = {
                            val target = editingOriginalCourseName ?: draftCourseName.trim()
                            if (target.isNotEmpty()) {
                                scope.launch { resolvedRuntime.scheduleRepository.deleteCoursesByName(target) }
                                ToastManager.show("已删除课程「$target」")
                            }
                            showCourseSheet = false
                        },
                    ),
                    onDismiss = { showCourseSheet = false },
                )

                SharedPortalQrScanSheet(
                    show = showQrScanSheet,
                    portalState = portalState,
                    profile = portalProfile,
                    createSession = { resolvedRuntime.portalSession },
                    onDismiss = { showQrScanSheet = false },
                    onConfirmed = { ToastManager.show("已确认电脑端统一身份认证登录") },
                )

                NexioInputDialog(
                    show = showImportKeyPwdDialog,
                    title = "输入密钥导入口令",
                    label = "请输入导出时设置的加密口令",
                    onConfirm = { pwd ->
                        val bytes = pendingImportKeyBytes
                        pendingImportKeyBytes = null
                        showImportKeyPwdDialog = false
                        if (bytes != null && pwd.isNotBlank()) {
                            when (val result = resolvedRuntime.portalCredentialTransfer.import(bytes, pwd)) {
                                is PortalCredentialImportResult.Success -> {
                                    scope.launch {
                                        resolvedRuntime.portalCredentialRepository.save(result.bundle)
                                        result.profile?.let {
                                            resolvedRuntime.portalCredentialRepository.saveProfile(it)
                                        }
                                        portalVerifyBadge = SharedVerifyBadgeState.IDLE
                                        portalVerifyDetail = null
                                        ToastManager.show("通行密钥导入成功")
                                    }
                                }
                                is PortalCredentialImportResult.WrongPassword ->
                                    ToastManager.show("口令错误或密钥文件已损坏")
                                is PortalCredentialImportResult.Invalid ->
                                    ToastManager.show(result.message)
                            }
                        }
                    },
                    onDismiss = {
                        pendingImportKeyBytes = null
                        showImportKeyPwdDialog = false
                    },
                )

                SharedOnboardingHost(
                    show = showOnboarding,
                    startScreen = startScreen,
                    onStartScreenChanged = { screen ->
                        scope.launch {
                            resolvedRuntime.prefsRepository.update { it.copy(startScreenName = screen.name) }
                        }
                    },
                    onComplete = {
                        onboardingReplay = false
                        scope.launch {
                            resolvedRuntime.prefsRepository.update { it.copy(hasCompletedOnboarding = true) }
                        }
                    },
                    onDismiss = {
                        onboardingReplay = false
                        scope.launch {
                            resolvedRuntime.prefsRepository.update { it.copy(hasCompletedOnboarding = true) }
                        }
                    },
                    isAlreadyBound = portalBound,
                    onRequestPortalLogin = { onSuccess ->
                        onboardingLoginContinuation = onSuccess
                        showPortalBindSheet = true
                    },
                    userName = portalProfile?.name,
                    courseCount = scheduleState.activeCourses.size,
                )
            }
        }
    }
}

@Composable
private fun SharedMainTabShell(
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
    val pageSwitchState = rememberPageSwitchState(initialPage = selectedTab, pageCount = 4)
    var todayReselect by remember { mutableIntStateOf(0) }
    var serviceReselect by remember { mutableIntStateOf(0) }
    var settingsReselect by remember { mutableIntStateOf(0) }
    var serviceEditMode by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTab) {
        if (pageSwitchState.currentPage != selectedTab) {
            pageSwitchState.animateTo(selectedTab)
        }
    }

    val navItems = listOf(
        BottomBarItem(icon = NexioIcons.ListView, label = stringResource(Res.string.nav_today_schedule)),
        BottomBarItem(icon = NexioIcons.Home, label = stringResource(Res.string.nav_course_schedule)),
        BottomBarItem(icon = NexioIcons.GridView, label = stringResource(Res.string.nav_service)),
        BottomBarItem(icon = NexioIcons.Settings, label = stringResource(Res.string.nav_settings)),
    )

    val surfaceColor = NexioTheme.colorScheme.surface
    val surfaceBackdrop = rememberLayerBackdrop()
    val todayBackdrop = rememberLayerBackdrop()
    val scheduleBackdrop = rememberLayerBackdrop()
    val serviceBackdrop = rememberLayerBackdrop()
    val settingsBackdrop = rememberLayerBackdrop()
    val bottomBarSampleBackdrop = rememberLayerBackdrop()
    val mainContentBackdrop = rememberCombinedBackdrop(
        surfaceBackdrop,
        todayBackdrop,
        scheduleBackdrop,
        serviceBackdrop,
        settingsBackdrop,
    )
    val overlayGlassBackdrop = rememberCombinedBackdrop(mainContentBackdrop, bottomBarSampleBackdrop)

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

    CompositionLocalProvider(
        LocalOverlayDialogBackdrop provides if (NexioMaterial.isNone()) null else overlayGlassBackdrop,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = surfaceColor,
            popupHost = { NexioPopupHost() },
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(surfaceColor)
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = surfaceBackdrop,
                                    recordKey = surfaceColor.value,
                                )
                            },
                        ),
                )

                HorizontalPageSwitch(
                    pageCount = 4,
                    state = pageSwitchState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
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
                            contentBackdrop = todayBackdrop,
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
                            contentBackdrop = scheduleBackdrop,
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
                            contentBackdrop = serviceBackdrop,
                            isEditMode = serviceEditMode,
                            onEditModeChange = { serviceEditMode = it },
                            isTabActive = isForeground && selectedTab == 2,
                            reselectCounter = serviceReselect,
                            extraSheetOpen = qrScanSheetOpen,
                            idleEndAction = { backdropAlpha, shadowAlpha, backdrop ->
                                if (portalBound && supportsQrScan) {
                                    IconButton(
                                        onClick = onOpenQrScan,
                                        backdrop = backdrop,
                                        icon = vectorResource(Res.drawable.qr_code_scanner_24px),
                                        contentDescription = "扫码登录电脑端",
                                        backdropAlpha = backdropAlpha,
                                        shadowAlpha = shadowAlpha,
                                    )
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
                                showScheduleToolsEntry = false,
                                showBackupEntry = false,
                                showReminderEntry = false,
                                showWidgetEntry = false,
                                showLanguageSelector = false,
                            ),
                            contentBackdrop = settingsBackdrop,
                            reselectCounter = settingsReselect,
                            endAction = if (portalBound && supportsQrScan) {
                                { backdropAlpha, shadowAlpha, backdrop ->
                                    IconButton(
                                        onClick = onOpenQrScan,
                                        backdrop = backdrop,
                                        icon = vectorResource(Res.drawable.qr_code_scanner_24px),
                                        contentDescription = "扫码登录电脑端",
                                        backdropAlpha = backdropAlpha,
                                        shadowAlpha = shadowAlpha,
                                    )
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

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f)
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = bottomBarSampleBackdrop,
                                    recordKey = Pair(selectedTab, surfaceColor.value),
                                )
                            },
                        ),
                ) {
                    AdaptiveNavigationBar(
                        items = navItems,
                        selectedTab = selectedTab,
                        onTabSelected = { index ->
                            if (index == selectedTab) {
                                if (index == 0) todayReselect++
                                if (index == 2) serviceReselect++
                                if (index == 3) settingsReselect++
                            } else {
                                serviceEditMode = false
                                onSelectTab(index)
                                scope.launch { pageSwitchState.animateTo(index) }
                            }
                        },
                        liquidGlassBackdrop = mainContentBackdrop,
                    )
                }
            }
        }
    }
}
