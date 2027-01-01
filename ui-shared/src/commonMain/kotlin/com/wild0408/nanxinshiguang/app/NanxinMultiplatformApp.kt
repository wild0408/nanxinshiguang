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
import com.wild0408.nanxinshiguang.core.ui.components.PlatformBackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.motion.LiveMirroredMorphBackdrop
import com.haooz.nexioui.motion.LocalMorphSourceExclusions
import com.haooz.nexioui.motion.morphDimAlpha
import com.haooz.nexioui.motion.rememberMorphSourceExclusions
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.navstack.skipDrawWhen
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.ui.components.ConcurrentMorphOverlayHost
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberConcurrentMorphController
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinBaseTheme
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.resolvedAccountId
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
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
    val versionName: String = "2.21.0",
    val versionCode: Int = 40,
)

/**
 * 跨平台统一根 Composable（供 iOS `MainViewController`、鸿蒙 `OhosMain` 及桌面端宿主直接挂载）：
 * - 通过 [LocalMultiplatformApp] 装配应用图，彻底消除二级路由与根级弹窗的参数透传；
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
    val morphController = rememberConcurrentMorphController<SharedRoute>()
    val app = remember(resolvedRuntime, platformHost, hostInfo, scope, morphController) {
        MultiplatformAppGraph(
            runtime = resolvedRuntime,
            platformHost = platformHost,
            hostInfo = hostInfo,
            scope = scope,
            morphController = morphController,
        )
    }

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
    val bulletinSubscription by resolvedRuntime.bulletinRepository.subscription.collectAsState()

    app.prefs = prefs
    app.prefsLoaded = prefsLoaded
    app.scheduleState = scheduleState
    app.expressState = expressState
    app.portalState = portalState
    app.portalProfile = portalProfile
    app.bulletinSubscription = bulletinSubscription

    val portalOwner = (portalState as? PortalBindingState.Bound)?.bundle?.resolvedAccountId()
    LaunchedEffect(portalOwner) {
        val engine = resolvedRuntime.campusVpnEngine ?: return@LaunchedEffect
        if (portalOwner != null) engine.onAppReady() else engine.reset()
    }

    LaunchedEffect(prefs.wallpaperFileName) {
        val fileName = prefs.wallpaperFileName
        app.wallpaperBitmap = if (fileName.isBlank()) {
            null
        } else {
            withContext(resolvedRuntime.dispatchers.io) {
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
    val darkTheme = when (app.themeMode) {
        SharedThemeMode.FOLLOW_SYSTEM -> systemDark
        SharedThemeMode.LIGHT -> false
        SharedThemeMode.DARK -> true
    }

    MultiplatformInboundSharedTextEffect(
        platformHost = platformHost,
        runtime = resolvedRuntime,
        scope = scope,
        currentTopRoute = { app.topRoute },
        onNavigateExpress = { app.push(SharedRoute.Express) },
    )

    PlatformBackHandler(
        enabled = app.showImportKeyPwdDialog ||
            app.showPortalBindSheet ||
            app.showQrScanSheet ||
            app.showCourseSheet ||
            app.subRoutes.isNotEmpty() ||
            morphController.hasOpenEntry,
    ) {
        when {
            app.showImportKeyPwdDialog -> app.showImportKeyPwdDialog = false
            app.showPortalBindSheet -> app.showPortalBindSheet = false
            app.showQrScanSheet -> app.showQrScanSheet = false
            app.showCourseSheet -> app.showCourseSheet = false
            else -> app.pop()
        }
    }

    // 首屏必须跟随“启动主页”设置：今日课表 = Tab 0，周课表 = Tab 1。
    var activeTab by remember { mutableIntStateOf(-1) }
    LaunchedEffect(prefsLoaded, app.startScreen) {
        if (prefsLoaded && activeTab < 0) {
            activeTab = when (app.startScreen) {
                SharedStartScreen.TODAY_SCHEDULE -> 0
                SharedStartScreen.COURSE_SCHEDULE -> 1
            }
        }
    }
    val services = rememberCampusServices(
        resolvedRuntime,
        portalState,
        app.topRoute == SharedRoute.Shell && (activeTab == 2 || activeTab == 0),
        scheduleActive = app.topRoute == SharedRoute.Shell && activeTab == 1 && prefs.showExamsInSchedule,
    )
    app.services = services

    val fallbackQuote = remember { DailyQuote("明德格物，立己达人。", "——《南信大校训》") }
    var dailyQuote by remember { mutableStateOf(fallbackQuote) }
    LaunchedEffect(resolvedRuntime) {
        resolvedRuntime.dailyQuoteRepository.current()?.let { dailyQuote = it }
    }

    MultiplatformDailyAutoSyncEffect(
        prefsLoaded = prefsLoaded,
        prefs = prefs,
        portalBound = app.portalBound,
        runtime = resolvedRuntime,
        services = services,
        platformHost = platformHost,
    )

    MultiplatformCourseReminderEffect(
        prefs = prefs,
        scheduleState = scheduleState,
        services = services,
        platformHost = platformHost,
        onScheduledCountChanged = { app.scheduledReminderCount = it },
    )

    val morphExclusions = rememberMorphSourceExclusions()
    val mainTransition = rememberNavTransitionState(initialValue = 0f)
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }

    CompositionLocalProvider(
        LocalPlatformUiHost provides platformHost,
        LocalMorphSourceExclusions provides morphExclusions,
        LocalMultiplatformApp provides app,
    ) {
        NanxinBaseTheme(
            darkTheme = darkTheme,
            materialLevel = app.materialLevel,
            trueProgressiveBlur = prefs.trueProgressiveBlur,
        ) {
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
                LiveMirroredMorphBackdrop(
                    shrink = { morphController.backdropShrink() },
                    blurRadiusPx = { morphController.backdropBlurProgress() * backdropBlurPx },
                    dimAlpha = { morphController.backdropDimRaw().morphDimAlpha(isDarkSurface) },
                    covered = { morphController.isOpaqueCovered() },
                    backgroundColor = NexioTheme.colorScheme.surface,
                    dimColor = if (isDarkSurface) Color(0xFF2C2C2C) else Color.Black,
                    modifier = Modifier
                        .fillMaxSize()
                        .skipDrawWhen { app.subRoutes.isNotEmpty() && mainTransition.value >= 1f },
                ) {
                    if (activeTab >= 0) SharedMainTabShell(
                        selectedTab = activeTab,
                        onSelectTab = { activeTab = it },
                        isForeground = app.subRoutes.isEmpty() && !morphController.hasOpenEntry,
                        darkTheme = darkTheme,
                        themeMode = app.themeMode,
                        scheduleStyle = app.scheduleStyle,
                        wallpaperBitmap = app.wallpaperBitmap,
                        wallpaperBlurDp = prefs.wallpaperBlurDp,
                        wallpaperDimAlpha = prefs.wallpaperDimAlpha,
                        showWeekends = prefs.showWeekends,
                        showNonCurrentWeek = prefs.showNonCurrentWeek,
                        showExamsInSchedule = prefs.showExamsInSchedule,
                        dailyAutoSyncSchedule = prefs.dailyAutoSyncSchedule,
                        lastScheduleAutoSyncDate = prefs.lastScheduleAutoSyncDate,
                        exams = services.exams.snapshot?.exams.orEmpty(),
                        startScreen = app.startScreen,
                        scheduleState = scheduleState,
                        layoutItems = layoutItems,
                        weatherState = weatherState,
                        expressState = expressState,
                        portalState = portalState,
                        portalProfile = portalProfile,
                        dailyQuote = dailyQuote,
                        services = services,
                        runtime = resolvedRuntime,
                        onOpenPortalAccount = { app.push(SharedRoute.PortalAccount) },
                        onOpenQrScan = { app.showQrScanSheet = true },
                        qrScanSheetOpen = app.showQrScanSheet,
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
                        onOpenAddCourse = { courseId -> app.openCourseEditor(courseId) },
                        onOpenCampusMap = { query -> app.push(SharedRoute.CampusMap(query)) },
                        onNavigateSubRoute = {
                            if (morphController.hasOpenEntry || app.subRoutes.isNotEmpty()) return@SharedMainTabShell
                            app.push(it)
                        },
                        onOpenServiceMorph = { route, sourceId, rect, snapshot ->
                            if (!platformHost.capabilities.supportsCardMorphTransition) {
                                if (app.subRoutes.isEmpty()) app.push(route)
                                return@SharedMainTabShell
                            }
                            val handled = morphController.open(
                                route = route,
                                sourceId = sourceId,
                                cardRect = rect,
                                snapshot = snapshot,
                                rootWidthPx = rootWidthPx,
                                rootHeightPx = rootHeightPx,
                                hasHigherOverlay = app.subRoutes.isNotEmpty(),
                            )
                            if (!handled) app.push(route)
                        },
                        onOpenBulletinDetail = { item -> app.push(SharedRoute.BulletinDetail(item)) },
                    ) else Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NexioTheme.colorScheme.surface),
                    )
                }

                if (platformHost.capabilities.supportsCardMorphTransition) {
                    ConcurrentMorphOverlayHost(
                        controller = morphController,
                        rootWidthPx = rootWidthPx,
                        rootHeightPx = rootHeightPx,
                        screenCornerRadius = ScreenCornerRadiiPx.Zero,
                        hasHigherOverlay = app.subRoutes.isNotEmpty(),
                    ) { route, _ ->
                        SharedSecondaryRouteHost(route)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(50f),
                ) {
                    NexioNavStack(
                        routes = app.subRoutes,
                        current = app.subRoutes.lastOrNull(),
                        direction = app.navDirection,
                        lastPopped = app.lastPoppedRoute,
                        routeKey = { it.routeKey() },
                        mainTransition = mainTransition,
                        onBack = app::pop,
                    ) { _, entry ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NexioTheme.colorScheme.surface),
                        ) {
                            SharedSecondaryRouteHost(entry)
                        }
                    }
                }

                // 根级弹窗、扫码、统一门户登录与引导页必须高于二级路由栈（zIndex = 50f），
                // 避免在二级页面中触发登录弹窗或重温引导时被当前页面遮挡。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(100f),
                ) {
                    SharedRootOverlays()
                }
            }
        }
    }
}
