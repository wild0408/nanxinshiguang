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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalAccountContent
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalBindSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalPassportCard
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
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
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContentState
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceContent
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubActions
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubTarget
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.OpenSourceLicensesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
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

private enum class SharedHostRoute {
    SHELL,
    PORTAL_ACCOUNT,
    EXAM, CLASSROOM, LIBRARY, ELECTRICITY, GRADE, POCKETUNI, BOOKING, CAMPUSCARD, SEVENMA, BUS, CAMPUSMAP,
    EXPRESS,
    BULLETIN,
    BULLETIN_DETAIL,
    THEME_SETTINGS,
    STYLE_SETTINGS,
    MORE_OPTIONS,
    SYSTEM_DIAGNOSTICS,
    OPEN_SOURCE_LICENSES,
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

    var showPortalBindSheet by remember { mutableStateOf(false) }
    var portalVerifying by remember { mutableStateOf(false) }
    var portalSyncingSchedule by remember { mutableStateOf(false) }
    var portalVerifyBadge by remember { mutableStateOf(SharedVerifyBadgeState.IDLE) }
    var portalVerifyDetail by remember { mutableStateOf<String?>(null) }
    var pendingImportKeyBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showImportKeyPwdDialog by remember { mutableStateOf(false) }
    var bulletinDetailItem by remember { mutableStateOf<BulletinItem?>(null) }
    var bulletinReturnRoute by remember { mutableStateOf(SharedHostRoute.BULLETIN) }
    var onboardingReplay by remember { mutableStateOf(false) }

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

    var route by remember { mutableStateOf(SharedHostRoute.SHELL) }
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
    val services = rememberCampusServices(resolvedRuntime, portalState, activeTab == 2 || activeTab == 0)
    val bindPortal: () -> Unit = { route = SharedHostRoute.PORTAL_ACCOUNT }
    val backToShell: () -> Unit = { route = SharedHostRoute.SHELL }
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
                when (route) {
                    SharedHostRoute.SHELL -> if (activeTab >= 0) SharedMainTabShell(
                        selectedTab = activeTab,
                        onSelectTab = { activeTab = it },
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
                        onOpenPortalAccount = { route = SharedHostRoute.PORTAL_ACCOUNT },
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
                        onNavigateSubRoute = { route = it },
                        onOpenBulletinDetail = { item ->
                            bulletinDetailItem = item
                            bulletinReturnRoute = SharedHostRoute.SHELL
                            route = SharedHostRoute.BULLETIN_DETAIL
                        },
                    ) else Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NexioTheme.colorScheme.surface),
                    )

                    SharedHostRoute.PORTAL_ACCOUNT -> SharedPortalAccountContent(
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
                        onSyncScheduleFromPortal = {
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
                                        ToastManager.show(err.message ?: "同步教务课表失败")
                                    }
                                portalSyncingSchedule = false
                            }
                        },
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
                        onBack = { route = SharedHostRoute.SHELL },
                    )

                    SharedHostRoute.CAMPUSMAP -> LiveCampusMap(
                        runtime = resolvedRuntime,
                        initialQuery = services.mapQuery,
                        onOpenBus = { route = SharedHostRoute.BUS },
                        onOpenClassroom = { route = SharedHostRoute.CLASSROOM },
                        onOpenSevenMa = { route = SharedHostRoute.SEVENMA },
                        onBack = { route = SharedHostRoute.SHELL },
                    )
                    SharedHostRoute.BUS -> LiveBusMap(
                        busRepo = resolvedRuntime.busRepository,
                        mapClient = resolvedRuntime.campusMapClient,
                        onBack = { route = SharedHostRoute.SHELL },
                    )
                    SharedHostRoute.EXAM -> LiveExams(services, bindPortal, backToShell)
                    SharedHostRoute.CLASSROOM -> LiveClassrooms(services, bindPortal, backToShell)
                    SharedHostRoute.LIBRARY -> LiveLibrary(services, bindPortal, backToShell)
                    SharedHostRoute.ELECTRICITY -> LiveDorm(services, bindPortal, backToShell)
                    SharedHostRoute.GRADE -> LiveGrades(services, bindPortal, backToShell)
                    SharedHostRoute.CAMPUSCARD -> LiveCard(services, bindPortal, backToShell)
                    SharedHostRoute.POCKETUNI -> LivePocketUni(resolvedRuntime, backToShell)
                    SharedHostRoute.BOOKING -> LiveBooking(resolvedRuntime, services.bound, bindPortal, backToShell)
                    SharedHostRoute.EXPRESS -> ExpressContent(
                        expressState = expressState,
                        uiState = expressUiState,
                        actions = ExpressActions(
                            onBack = { route = SharedHostRoute.SHELL },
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
                            onOpenCampusMap = { services.mapQuery = it; route = SharedHostRoute.CAMPUSMAP },
                        ),
                    )

                    SharedHostRoute.BULLETIN -> LiveBulletin(
                        services = services,
                        back = backToShell,
                        onOpenArticle = { item ->
                            bulletinDetailItem = item
                            bulletinReturnRoute = SharedHostRoute.BULLETIN
                            route = SharedHostRoute.BULLETIN_DETAIL
                        },
                    )
                    SharedHostRoute.BULLETIN_DETAIL -> {
                        val detailItem = bulletinDetailItem
                        if (detailItem != null) {
                            LiveBulletinDetail(
                                services = services,
                                item = detailItem,
                                onBack = {
                                    bulletinDetailItem = null
                                    route = bulletinReturnRoute
                                },
                            )
                        } else {
                            LiveBulletin(services, back = backToShell)
                        }
                    }
                    SharedHostRoute.SEVENMA -> LiveSevenMa(resolvedRuntime, backToShell)
                    SharedHostRoute.THEME_SETTINGS -> ThemeSettingsContent(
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
                        onBack = { route = SharedHostRoute.SHELL },
                    )

                    SharedHostRoute.STYLE_SETTINGS -> StyleSettingsContent(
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
                        onBack = { route = SharedHostRoute.SHELL },
                    )

                    SharedHostRoute.MORE_OPTIONS -> MoreOptionsContent(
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
                            onOpenSystemDiagnostics = { route = SharedHostRoute.SYSTEM_DIAGNOSTICS },
                            onOpenSourceLicenses = { route = SharedHostRoute.OPEN_SOURCE_LICENSES },
                        ),
                        onBack = { route = SharedHostRoute.SHELL },
                    )

                    SharedHostRoute.SYSTEM_DIAGNOSTICS -> SystemDiagnosticsContent(
                        state = SharedSystemDiagnostics.createState(
                            versionName = hostInfo.versionName,
                            versionCode = hostInfo.versionCode,
                            platformLabel = hostInfo.platformLabel,
                            dataDirectory = resolvedRuntime.filesDir.toString(),
                            capabilities = platformHost.capabilities,
                            diagnosticsText = "南信拾光 · ${hostInfo.platformLabel} v${hostInfo.versionName} (${hostInfo.versionCode})\n数据目录：${resolvedRuntime.filesDir}",
                        ),
                        onBack = { route = SharedHostRoute.MORE_OPTIONS },
                    )

                    SharedHostRoute.OPEN_SOURCE_LICENSES -> OpenSourceLicensesContent(
                        onBack = { route = SharedHostRoute.MORE_OPTIONS },
                    )
                }

                SharedPortalBindSheet(
                    show = showPortalBindSheet,
                    createBinder = { resolvedRuntime.createPortalNativeBinder() },
                    onBound = { bundle ->
                        scope.launch {
                            resolvedRuntime.portalCredentialRepository.save(bundle)
                            portalVerifyBadge = SharedVerifyBadgeState.VERIFIED
                            portalVerifyDetail = "通行密钥已加密保存"
                            resolvedRuntime.portalSession.fetchUserProfile(force = false)
                        }
                    },
                    onDismiss = { showPortalBindSheet = false },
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
                                        portalVerifyDetail = "已从加密文件恢复通行密钥"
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
    onRefreshDailyQuote: () -> Unit,
    onToggleDark: (Boolean) -> Unit,
    onShowWeekendsChanged: (Boolean) -> Unit,
    onShowNonCurrentWeekChanged: (Boolean) -> Unit,
    onShowExamsInScheduleChanged: (Boolean) -> Unit,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onNavigateSubRoute: (SharedHostRoute) -> Unit,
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
                                onOpenStyleSettings = { onNavigateSubRoute(SharedHostRoute.STYLE_SETTINGS) },
                                onOpenExamSchedule = { onNavigateSubRoute(SharedHostRoute.EXAM) },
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
                                onOpenStyleSettings = { onNavigateSubRoute(SharedHostRoute.STYLE_SETTINGS) },
                                onOpenExamSchedule = { onNavigateSubRoute(SharedHostRoute.EXAM) },
                            ),
                        )

                        2 -> ServiceContent(
                            layoutItems = layoutItems,
                            renderData = renderData,
                            lastAddedCardEvent = lastAddedCardEvent,
                            contentBackdrop = serviceBackdrop,
                            isEditMode = serviceEditMode,
                            onEditModeChange = { serviceEditMode = it },
                            isTabActive = selectedTab == 2,
                            reselectCounter = serviceReselect,
                            idleEndAction = { backdropAlpha, shadowAlpha, backdrop ->
                                IconButton(
                                    onClick = { onToggleDark(!darkTheme) },
                                    backdrop = backdrop,
                                    icon = vectorResource(Res.drawable.wb_sunny_24px),
                                    contentDescription = "切换深浅色模式",
                                    backdropAlpha = backdropAlpha,
                                    shadowAlpha = shadowAlpha,
                                )
                            },
                            actions = ServiceHubActions(
                                onNavigate = { target ->
                                    when (target) {
                                        ServiceHubTarget.CampusCard -> onNavigateSubRoute(SharedHostRoute.CAMPUSCARD)
                                        ServiceHubTarget.ElectricityCenter -> onNavigateSubRoute(SharedHostRoute.ELECTRICITY)
                                        ServiceHubTarget.GradeCenter -> onNavigateSubRoute(SharedHostRoute.GRADE)
                                        ServiceHubTarget.ExamSchedule -> onNavigateSubRoute(SharedHostRoute.EXAM)
                                        ServiceHubTarget.FreeClassroom -> onNavigateSubRoute(SharedHostRoute.CLASSROOM)
                                        ServiceHubTarget.PocketUni -> onNavigateSubRoute(SharedHostRoute.POCKETUNI)
                                        is ServiceHubTarget.SevenMa -> onNavigateSubRoute(SharedHostRoute.SEVENMA)
                                        ServiceHubTarget.ExpressDelivery -> onNavigateSubRoute(SharedHostRoute.EXPRESS)
                                        is ServiceHubTarget.CampusMap -> { services.mapQuery = target.initialQuery.orEmpty(); onNavigateSubRoute(SharedHostRoute.CAMPUSMAP) }
                                        ServiceHubTarget.BusMap -> onNavigateSubRoute(SharedHostRoute.BUS)
                                        ServiceHubTarget.CampusBooking -> onNavigateSubRoute(SharedHostRoute.BOOKING)
                                        ServiceHubTarget.Library -> onNavigateSubRoute(SharedHostRoute.LIBRARY)
                                        ServiceHubTarget.TodaySchedule -> onSelectTab(0)
                                        ServiceHubTarget.ServiceHome -> onSelectTab(2)
                                        is ServiceHubTarget.Bulletin -> { services.openSubscribed = target.initialSubscribedTab; onNavigateSubRoute(SharedHostRoute.BULLETIN) }
                                    }
                                },
                                    onBulletinItemClick = { item -> onOpenBulletinDetail(item) },
                                onBulletinRetry = { scope.launch { services.loadBulletin() } },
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
                                showCourseTableConversionEntry = false,
                                showReminderEntry = false,
                                showWidgetEntry = false,
                                showLanguageSelector = false,
                            ),
                            contentBackdrop = settingsBackdrop,
                            reselectCounter = settingsReselect,
                            headerCard = {
                                SharedPortalPassportCard(
                                    portalState = portalState,
                                    profile = portalProfile,
                                    onClick = onOpenPortalAccount,
                                )
                            },
                            actions = SettingsContentActions(
                                onOpenStyleSettings = { onNavigateSubRoute(SharedHostRoute.STYLE_SETTINGS) },
                                onShowWeekendsChanged = onShowWeekendsChanged,
                                onShowNonCurrentWeekChanged = onShowNonCurrentWeekChanged,
                                onShowExamsInScheduleChanged = onShowExamsInScheduleChanged,
                                onOpenThemeSettings = { onNavigateSubRoute(SharedHostRoute.THEME_SETTINGS) },
                                onStartScreenChanged = onStartScreenChanged,
                                onOpenMoreOptions = { onNavigateSubRoute(SharedHostRoute.MORE_OPTIONS) },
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
