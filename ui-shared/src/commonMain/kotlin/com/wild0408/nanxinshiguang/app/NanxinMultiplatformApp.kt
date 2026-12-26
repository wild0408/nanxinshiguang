package com.wild0408.nanxinshiguang.app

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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.motion.LiveMirroredMorphBackdrop
import com.haooz.nexioui.motion.LocalMorphSourceExclusions
import com.haooz.nexioui.motion.morphDimAlpha
import com.haooz.nexioui.motion.rememberMorphSourceExclusions
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.navstack.skipDrawWhen
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.ui.components.ConcurrentMorphOverlayHost
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberConcurrentMorphController
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinBaseTheme
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.resolvedAccountId
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedCourseScheme
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.SYSTEM

/**
 * 宿主元数据：供 iOS / 鸿蒙 / 桌面端共享入口展示平台标识与版本号。
 */
@Immutable
data class MultiplatformHostInfo(
    val platformLabel: String,
    val versionName: String = "2.19.0",
    val versionCode: Int = 37,
)

private fun MultiplatformAppPrefs.toThemeMode(): SharedThemeMode =
    SharedThemeMode.entries.firstOrNull { it.name == themeModeName } ?: SharedThemeMode.LIGHT

private fun MultiplatformAppPrefs.toMaterialLevel(): NexioMaterialLevel =
    NexioMaterialLevel.entries.firstOrNull { it.name == materialLevelName } ?: NexioMaterialLevel.Liquid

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
 * 跨平台统一根 Composable（供 iOS `MainViewController`、鸿蒙 `OhosMain` 及桌面端宿主直接挂载）：
 * - 注入 [PlatformUiHost] 与 [ToastManager]；
 * - 通过 [MultiplatformRuntime] 接入真实跨平台磁盘持久化（外观设置、课表、Bento 布局、天气缓存、快递包裹、每日一言）；
 * - 完整承载 4 主 Tab（今日 / 课表 / 服务 / 设置）、多卡并发形变容器与统一二级路由栈。
 */
@OptIn(ExperimentalComposeUiApi::class)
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
    val showOnboarding = prefsLoaded && OnboardingReleaseConfig.shouldShowOnboarding(
        hasCompletedLegacy = prefs.hasCompletedOnboarding,
        completedOnboardingVersion = prefs.completedOnboardingVersion,
        forceReplay = onboardingReplay,
    )
    val onboardingMode = OnboardingReleaseConfig.resolveMode(
        hasCompletedLegacy = prefs.hasCompletedOnboarding,
        completedOnboardingVersion = prefs.completedOnboardingVersion,
        forceReplay = onboardingReplay,
    )
    val scheduleStyle = prefs.toScheduleStyle()
    var wallpaperBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(prefs.wallpaperFileName) {
        val fileName = prefs.wallpaperFileName
        if (fileName.isBlank()) {
            wallpaperBitmap = null
        } else {
            wallpaperBitmap = withContext(resolvedRuntime.dispatchers.io) {
                runCatching {
                    val path = resolvedRuntime.filesDir / "wallpaper" / fileName
                    if (!FileSystem.SYSTEM.exists(path)) return@runCatching null
                    val bytes = FileSystem.SYSTEM.read(path) { readByteArray() }
                    decodeImageBitmap(bytes)
                }.getOrNull()
            }
        }
    }
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        SharedThemeMode.FOLLOW_SYSTEM -> systemDark
        SharedThemeMode.LIGHT -> false
        SharedThemeMode.DARK -> true
    }

    var subRoutes by remember { mutableStateOf(emptyList<SharedRoute>()) }
    var navDirection by remember { mutableStateOf(NavStackDirection.Push) }
    var lastPoppedRoute by remember { mutableStateOf<SharedRoute?>(null) }
    val morphController = rememberConcurrentMorphController<SharedRoute>()
    val topRoute = subRoutes.lastOrNull() ?: morphController.topRoute ?: SharedRoute.Shell

    fun push(route: SharedRoute) {
        navDirection = NavStackDirection.Push
        lastPoppedRoute = null
        subRoutes = subRoutes + route
    }
    fun popRoute() {
        if (subRoutes.isNotEmpty()) {
            navDirection = NavStackDirection.Pop
            lastPoppedRoute = subRoutes.last()
            subRoutes = subRoutes.dropLast(1)
        } else if (morphController.hasOpenEntry) {
            morphController.closeTop()
        }
    }

    MultiplatformInboundSharedTextEffect(
        platformHost = platformHost,
        runtime = resolvedRuntime,
        scope = scope,
        currentTopRoute = { topRoute },
        onNavigateExpress = { push(SharedRoute.Express) },
    )

    BackHandler(
        enabled = showImportKeyPwdDialog ||
            showPortalBindSheet ||
            showQrScanSheet ||
            showCourseSheet ||
            subRoutes.isNotEmpty() ||
            morphController.hasOpenEntry,
    ) {
        when {
            showImportKeyPwdDialog -> showImportKeyPwdDialog = false
            showPortalBindSheet -> showPortalBindSheet = false
            showQrScanSheet -> showQrScanSheet = false
            showCourseSheet -> showCourseSheet = false
            else -> popRoute()
        }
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
        scheduleActive = topRoute == SharedRoute.Shell && activeTab == 1 && prefs.showExamsInSchedule,
    )
    var expressUiState by remember { mutableStateOf(ExpressContentUiState()) }

    val fallbackQuote = remember { DailyQuote("明德格物，立己达人。", "——《南信大校训》") }
    var dailyQuote by remember { mutableStateOf(fallbackQuote) }
    LaunchedEffect(resolvedRuntime) {
        resolvedRuntime.dailyQuoteRepository.current()?.let { dailyQuote = it }
    }

    MultiplatformDailyAutoSyncEffect(
        prefsLoaded = prefsLoaded,
        prefs = prefs,
        portalBound = portalBound,
        runtime = resolvedRuntime,
        services = services,
        platformHost = platformHost,
    )

    val bulletinSubscription by resolvedRuntime.bulletinRepository.subscription.collectAsState()
    var scheduledReminderCount by remember { mutableStateOf(0) }
    MultiplatformCourseReminderEffect(
        prefs = prefs,
        scheduleState = scheduleState,
        services = services,
        platformHost = platformHost,
        onScheduledCountChanged = { scheduledReminderCount = it },
    )

    val morphExclusions = rememberMorphSourceExclusions()
    val mainTransition = rememberNavTransitionState(initialValue = 0f)
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }

    CompositionLocalProvider(
        LocalPlatformUiHost provides platformHost,
        LocalMorphSourceExclusions provides morphExclusions,
    ) {
        NanxinBaseTheme(
            darkTheme = darkTheme,
            materialLevel = materialLevel,
            trueProgressiveBlur = prefs.trueProgressiveBlur,
        ) {
            @Composable
            fun renderSubRoute(entry: SharedRoute) {
                SharedSecondaryRouteHost(
                    entry = entry,
                    runtime = resolvedRuntime,
                    platformHost = platformHost,
                    hostInfo = hostInfo,
                    scope = scope,
                    services = services,
                    prefs = prefs,
                    themeMode = themeMode,
                    materialLevel = materialLevel,
                    scheduleStyle = scheduleStyle,
                    scheduleState = scheduleState,
                    wallpaperBitmap = wallpaperBitmap,
                    onWallpaperBitmapChanged = { wallpaperBitmap = it },
                    bulletinSubscription = bulletinSubscription,
                    scheduledReminderCount = scheduledReminderCount,
                    portalState = portalState,
                    portalProfile = portalProfile,
                    portalVerifying = portalVerifying,
                    portalSyncingSchedule = portalSyncingSchedule,
                    portalVerifyBadge = portalVerifyBadge,
                    portalVerifyDetail = portalVerifyDetail,
                    onPortalVerifyStateChanged = { verifying, badge, detail ->
                        portalVerifying = verifying
                        portalVerifyBadge = badge
                        portalVerifyDetail = detail
                    },
                    onOpenPortalBindSheet = { showPortalBindSheet = true },
                    onPickImportKeyBytes = { bytes ->
                        pendingImportKeyBytes = bytes
                        showImportKeyPwdDialog = true
                    },
                    onSyncPortalSchedule = ::syncPortalSchedule,
                    expressState = expressState,
                    expressUiState = expressUiState,
                    onExpressUiStateChanged = { expressUiState = it },
                    onOpenCourseEditor = ::openCourseEditor,
                    onReplayOnboarding = { onboardingReplay = true },
                    onPush = ::push,
                    onBack = ::popRoute,
                )
            }

            val backdropBlurPx = with(LocalDensity.current) { 12.dp.toPx() }
            val isDarkSurface = NexioTheme.isDark
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        rootWidthPx = size.width.toFloat()
                        rootHeightPx = size.height.toFloat()
                    },
            ) {
                // 1. 常驻底座：4 主 Tab Shell，由 LiveMirroredMorphBackdrop 承载多卡并发形变背景
                LiveMirroredMorphBackdrop(
                    shrink = { morphController.backdropShrink() },
                    blurRadiusPx = { morphController.backdropBlurProgress() * backdropBlurPx },
                    dimAlpha = { morphController.backdropDimRaw().morphDimAlpha(isDarkSurface) },
                    covered = { morphController.isOpaqueCovered() },
                    backgroundColor = NexioTheme.colorScheme.surface,
                    dimColor = if (isDarkSurface) Color(0xFF2C2C2C) else Color.Black,
                    modifier = Modifier
                        .fillMaxSize()
                        .skipDrawWhen { subRoutes.isNotEmpty() && mainTransition.value >= 1f },
                ) {
                    if (activeTab >= 0) SharedMainTabShell(
                        selectedTab = activeTab,
                        onSelectTab = { activeTab = it },
                        isForeground = subRoutes.isEmpty() && !morphController.hasOpenEntry,
                        darkTheme = darkTheme,
                        themeMode = themeMode,
                        scheduleStyle = scheduleStyle,
                        wallpaperBitmap = wallpaperBitmap,
                        wallpaperBlurDp = prefs.wallpaperBlurDp,
                        wallpaperDimAlpha = prefs.wallpaperDimAlpha,
                        showWeekends = prefs.showWeekends,
                        showNonCurrentWeek = prefs.showNonCurrentWeek,
                        showExamsInSchedule = prefs.showExamsInSchedule,
                        dailyAutoSyncSchedule = prefs.dailyAutoSyncSchedule,
                        lastScheduleAutoSyncDate = prefs.lastScheduleAutoSyncDate,
                        exams = services.exams.snapshot?.exams.orEmpty(),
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
                        onDailyAutoSyncChanged = { v ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(dailyAutoSyncSchedule = v) } }
                        },
                        onStartScreenChanged = { s ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(startScreenName = s.name) } }
                        },
                        onOpenAddCourse = { courseId -> openCourseEditor(courseId) },
                        onOpenCampusMap = { query -> push(SharedRoute.CampusMap(query)) },
                        onNavigateSubRoute = {
                            if (morphController.hasOpenEntry || subRoutes.isNotEmpty()) return@SharedMainTabShell
                            push(it)
                        },
                        onOpenServiceMorph = { route, sourceId, rect, snapshot ->
                            val handled = morphController.open(
                                route = route,
                                sourceId = sourceId,
                                cardRect = rect,
                                snapshot = snapshot,
                                rootWidthPx = rootWidthPx,
                                rootHeightPx = rootHeightPx,
                                hasHigherOverlay = subRoutes.isNotEmpty(),
                            )
                            if (!handled) push(route)
                        },
                        onOpenBulletinDetail = { item -> push(SharedRoute.BulletinDetail(item)) },
                    ) else Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NexioTheme.colorScheme.surface),
                    )
                }

                // 2. 四端共享并发多卡形变容器（独立隔离内部 zIndex，永不遮挡上方 NexioNavStack）
                ConcurrentMorphOverlayHost(
                    controller = morphController,
                    rootWidthPx = rootWidthPx,
                    rootHeightPx = rootHeightPx,
                    screenCornerRadius = ScreenCornerRadiiPx.Zero,
                    hasHigherOverlay = subRoutes.isNotEmpty(),
                ) { route, _ ->
                    renderSubRoute(route)
                }

                // 3. NexioNavStack 统一二级页面返回栈（zIndex 50f 确保从形变页跳转的子页始终位于最顶层）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(50f),
                ) {
                    NexioNavStack(
                        routes = subRoutes,
                        current = subRoutes.lastOrNull(),
                        direction = navDirection,
                        lastPopped = lastPoppedRoute,
                        routeKey = { it.routeKey() },
                        mainTransition = mainTransition,
                        onBack = { popRoute() },
                    ) { _, entry ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NexioTheme.colorScheme.surface),
                        ) {
                            renderSubRoute(entry)
                        }
                    }
                }

                SharedRootOverlays(
                    runtime = resolvedRuntime,
                    scope = scope,
                    portalState = portalState,
                    portalProfile = portalProfile,
                    scheduleState = scheduleState,
                    showPortalBindSheet = showPortalBindSheet,
                    onDismissPortalBindSheet = {
                        showPortalBindSheet = false
                        onboardingLoginContinuation = null
                    },
                    onPortalBoundSuccess = {
                        val onboardingContinuation = onboardingLoginContinuation
                        onboardingLoginContinuation = null
                        if (onboardingContinuation != null) {
                            onboardingContinuation()
                            syncPortalSchedule(openPortalOnMissing = false)
                        }
                    },
                    showCourseSheet = showCourseSheet,
                    courseSheetToken = courseSheetToken,
                    editingOriginalCourseName = editingOriginalCourseName,
                    draftCourseName = draftCourseName,
                    draftSchemes = draftSchemes,
                    onDraftCourseNameChange = { draftCourseName = it },
                    onDraftSchemesChange = { draftSchemes = it },
                    onDismissCourseSheet = { showCourseSheet = false },
                    showQrScanSheet = showQrScanSheet,
                    onDismissQrScanSheet = { showQrScanSheet = false },
                    showImportKeyPwdDialog = showImportKeyPwdDialog,
                    pendingImportKeyBytes = pendingImportKeyBytes,
                    onClearPendingImportKey = {
                        pendingImportKeyBytes = null
                        showImportKeyPwdDialog = false
                    },
                    onResetPortalVerifyBadge = { badge ->
                        portalVerifyBadge = badge
                        portalVerifyDetail = null
                    },
                    showOnboarding = showOnboarding,
                    onboardingMode = onboardingMode,
                    startScreen = startScreen,
                    themeMode = themeMode,
                    materialLevel = materialLevel,
                    onFinishOnboarding = { onboardingReplay = false },
                    onRequestOnboardingPortalLogin = { onSuccess ->
                        onboardingLoginContinuation = onSuccess
                        showPortalBindSheet = true
                    },
                )
            }
        }
    }
}
