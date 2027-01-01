package com.wild0408.nanxinshiguang.core.navigation

import android.content.Intent
import android.net.Uri
import com.wild0408.nanxinshiguang.core.ui.components.PlatformBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.motion.LiveMirroredMorphBackdrop
import com.haooz.nexioui.motion.LocalMorphSourceExclusions
import com.haooz.nexioui.motion.TransitionLayerSnapshot
import com.haooz.nexioui.motion.morphDimAlpha
import com.haooz.nexioui.motion.rememberMorphSourceExclusions
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.overlaydialog.NexioPopupHost
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.app.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.ConcurrentMorphOverlayHost
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberConcurrentMorphController
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinTheme
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.feature.onboarding.ui.OnboardingHost
import com.wild0408.nanxinshiguang.feature.onboarding.ui.SharedOnboardingMotion
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleScreen
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleScreen
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceScreen
import com.wild0408.nanxinshiguang.feature.settings.data.StartScreen
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateDownloadState
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseSheet
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.UpdateFoundBottomSheet
import com.wild0408.nanxinshiguang.feature.settings.ui.rememberApkInstallerTrigger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

val LocalTabReselectFlow = compositionLocalOf<SharedFlow<Destination.MainDestination>> {
    MutableSharedFlow()
}

@Composable
fun NanxinApp(
    targetDestinationFlow: MutableStateFlow<Destination?>? = null,
    settingsViewModel: SettingsViewModel = koinViewModel(),
) {
    val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val replayOnboarding by settingsViewModel.replayOnboarding.collectAsStateWithLifecycle()
    val autoPromptUpdate by settingsViewModel.autoPromptUpdate.collectAsStateWithLifecycle()
    val badgeUpdate by settingsViewModel.badgeUpdate.collectAsStateWithLifecycle()
    val updateDownloadState by settingsViewModel.updateDownloadState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val triggerApkInstall = rememberApkInstallerTrigger()
    val appScope = rememberCoroutineScope()
    var autoInstallOnReady by remember { mutableStateOf(false) }

    val needsOnboarding = uiState.isReady && OnboardingReleaseConfig.shouldShowOnboarding(
        hasCompletedLegacy = uiState.appSettings.hasCompletedOnboarding,
        completedOnboardingVersion = uiState.appSettings.completedOnboardingVersion,
        forceReplay = replayOnboarding,
    )
    val onboardingMode = OnboardingReleaseConfig.resolveMode(
        hasCompletedLegacy = uiState.appSettings.hasCompletedOnboarding,
        completedOnboardingVersion = uiState.appSettings.completedOnboardingVersion,
        forceReplay = replayOnboarding,
    )
    var showOnboardingOverlay by remember { mutableStateOf(false) }
    // 三段式首页立体进场动画进度：常态恒为 1f（零开销），引导退场/传送门展开时按节拍依次展开
    val homeContentReveal = remember { Animatable(1f) }
    val bottomBarReveal = remember { Animatable(1f) }
    val haptic = LocalHapticFeedback.current
    val newExamCount by settingsViewModel.newExamCount.collectAsStateWithLifecycle()

    LaunchedEffect(newExamCount) {
        newExamCount?.let { count ->
            ToastManager.show("最近新增了 $count 场考试")
            settingsViewModel.consumeNewExamNotice()
        }
    }

    LaunchedEffect(needsOnboarding) {
        if (needsOnboarding && !showOnboardingOverlay) {
            homeContentReveal.snapTo(0f)
            bottomBarReveal.snapTo(0f)
            showOnboardingOverlay = true
        }
    }

    fun triggerHomeThreeBeatArrival() {
        appScope.launch {
            launch {
                homeContentReveal.animateTo(
                    targetValue = 1f,
                    animationSpec = SharedOnboardingMotion.HomeArrivalSpring,
                )
            }
            launch {
                delay(240L)
                bottomBarReveal.animateTo(
                    targetValue = 1f,
                    animationSpec = SharedOnboardingMotion.BottomBarPopSpring,
                )
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    LaunchedEffect(updateDownloadState) {
        val ready = updateDownloadState as? UpdateDownloadState.ReadyToInstall
        if (ready != null && autoInstallOnReady) {
            autoInstallOnReady = false
            triggerApkInstall(ready.apkFilePath)
        } else if (updateDownloadState is UpdateDownloadState.Failed) {
            autoInstallOnReady = false
        }
    }

    val initialTab = remember(uiState.isReady) {
        when (uiState.appSettings.startScreen) {
            StartScreen.TODAY_SCHEDULE -> Destination.TodaySchedule
            StartScreen.COURSE_SCHEDULE -> Destination.CourseSchedule
        }
    }
    val router = rememberAppRouter(initialTab = initialTab)
    val mainTransition = rememberNavTransitionState(initialValue = if (router.hasOverlay) 1f else 0f)
    val morphExclusions = rememberMorphSourceExclusions()
    val morphController = rememberConcurrentMorphController<Destination>()
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }

    val pendingDestination by (targetDestinationFlow?.collectAsStateWithLifecycle()
        ?: remember { MutableStateFlow<Destination?>(null) }.collectAsStateWithLifecycle())

    var showCourseSheet by remember { mutableStateOf(false) }
    var courseSheetId by remember { mutableStateOf<String?>(null) }
    var courseSheetToken by remember { mutableIntStateOf(0) }

    val navigateWithSheet: (Destination) -> Unit = remember(router) {
        { dest ->
            if (dest is Destination.AddEditCourse) {
                courseSheetId = dest.courseId
                courseSheetToken++
                showCourseSheet = true
            } else {
                router.navigate(dest)
            }
        }
    }

    LaunchedEffect(pendingDestination) {
        pendingDestination?.let { dest ->
            navigateWithSheet(dest)
            targetDestinationFlow?.value = null
        }
    }

    CompositionLocalProvider(
        LocalAppRouter provides router,
        LocalMorphSourceExclusions provides morphExclusions,
    ) {
        NanxinTheme(settings = uiState.appSettings) {
            val density = LocalDensity.current
            val screenCornerPx = with(density) { 32.dp.toPx() }
            val backdropBlurPx = with(density) { 12.dp.toPx() }
            val isDarkTheme = NexioTheme.isDark

            PlatformBackHandler(enabled = morphController.hasOpenEntry && !router.hasOverlay) {
                morphController.closeTop()
            }

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = NexioTheme.colorScheme.surface,
                popupHost = { NexioPopupHost() },
            ) { _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NexioTheme.colorScheme.surface)
                        .onSizeChanged { size ->
                            rootWidthPx = size.width.toFloat()
                            rootHeightPx = size.height.toFloat()
                        },
                ) {
                    // 第 2 拍：首页内容区以圆角景深卡片形态从下方 +44dp、0.92x 舒展铺满全屏
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = homeContentReveal.value
                                if (showOnboardingOverlay || p < 0.999f) {
                                    val s = 0.92f + 0.08f * p
                                    scaleX = s
                                    scaleY = s
                                    translationY = 44.dp.toPx() * (1f - p)
                                    alpha = (p * 1.25f).coerceIn(0f, 1f)
                                    val radius = (34f * (1f - p)).coerceAtLeast(0f)
                                    if (radius > 0.5f) {
                                        shape = ContinuousRoundedRectangle(radius.dp)
                                        clip = true
                                    } else {
                                        clip = false
                                    }
                                }
                            },
                    ) {
                        LiveMirroredMorphBackdrop(
                            shrink = { morphController.backdropShrink() },
                            blurRadiusPx = { morphController.backdropBlurProgress() * backdropBlurPx },
                            dimAlpha = { morphController.backdropDimRaw().morphDimAlpha(isDarkTheme) },
                            covered = { morphController.isOpaqueCovered() },
                            backgroundColor = NexioTheme.colorScheme.surface,
                            dimColor = if (isDarkTheme) Color(0xFF2C2C2C) else Color.Black,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            MainLayerTransition(state = mainTransition) {
                                MainShell(
                                    router = router,
                                    isMorphOpen = morphController.hasOpenEntry,
                                    onNavigate = { dest ->
                                        // 底层主界面在已有展开中的形变页或上层页面栈时禁止再发起跳转，避免双页同时打开
                                        if (morphController.hasOpenEntry || router.hasOverlay) {
                                            return@MainShell
                                        }
                                        navigateWithSheet(dest)
                                    },
                                    onNavigateWithMorph = { dest, sourceId, rect, snapshot ->
                                        val handled = morphController.open(
                                            route = dest,
                                            sourceId = sourceId,
                                            cardRect = rect,
                                            snapshot = snapshot,
                                            rootWidthPx = rootWidthPx,
                                            rootHeightPx = rootHeightPx,
                                            hasHigherOverlay = router.hasOverlay,
                                        )
                                        if (!handled) navigateWithSheet(dest)
                                    },
                                    settingsViewModel = settingsViewModel,
                                    hasUpdateBadge = badgeUpdate != null,
                                    bottomBarEntranceProgress = { bottomBarReveal.value },
                                )
                            }
                        }

                        // 四端共享并发形变容器（独立隔离内部 zIndex，永不遮挡上层 AppNavHost）
                        ConcurrentMorphOverlayHost(
                            controller = morphController,
                            rootWidthPx = rootWidthPx,
                            rootHeightPx = rootHeightPx,
                            screenCornerRadius = ScreenCornerRadiiPx(
                                topLeft = screenCornerPx,
                                topRight = screenCornerPx,
                                bottomRight = screenCornerPx,
                                bottomLeft = screenCornerPx,
                            ),
                            hasHigherOverlay = router.hasOverlay,
                        ) { destination, onMorphBack ->
                            SecondaryScreenHost(
                                destination = destination,
                                onNavigate = navigateWithSheet,
                                onBack = onMorphBack,
                                settingsViewModel = settingsViewModel,
                            )
                        }

                        // 独立绘制在形变容器之后，确保从 MorphOverlayPage 内跳转的三级页面（如成绩中心 -> 明细/双创/劳动）
                        // 始终在最上层，永不被形变层的 layerOrder 遮挡
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(50f),
                        ) {
                            AppNavHost(
                                router = router,
                                mainTransition = mainTransition,
                            ) { _, destination ->
                                SecondaryScreenHost(
                                    destination = destination,
                                    onNavigate = navigateWithSheet,
                                    onBack = { router.popBack() },
                                    settingsViewModel = settingsViewModel,
                                )
                            }
                        }
                    }

                    // 全局添加/编辑课程底部弹窗（在当前页上方平滑弹出）
                    AddEditCourseSheet(
                        show = showCourseSheet,
                        courseId = courseSheetId,
                        requestToken = courseSheetToken,
                        onDismiss = { showCourseSheet = false },
                    )

                    // 启动静默检查发现新版本时的全局悬浮更新面板（初次引导期间暂缓弹出，避免打断沉浸感）
                    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    UpdateFoundBottomSheet(
                        show = autoPromptUpdate != null && !showOnboardingOverlay,
                        update = autoPromptUpdate,
                        downloadState = updateDownloadState,
                        statusBarTop = statusBarTop,
                        navBarBottom = navBarBottom,
                        onDismiss = { settingsViewModel.dismissAutoPromptUpdate() },
                        onStartDownload = { forceRedownload ->
                            autoPromptUpdate?.let { found ->
                                autoInstallOnReady = true
                                settingsViewModel.startUpdateDownload(found, forceRedownload = forceRedownload)
                            }
                        },
                        onCancelDownload = {
                            autoInstallOnReady = false
                            settingsViewModel.cancelUpdateDownload()
                        },
                        onInstallApk = { triggerApkInstall(it) },
                        onOpenUrl = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure {
                                ToastManager.show("无法打开链接")
                            }
                        },
                        onCopyText = { label, text, toast ->
                            com.wild0408.nanxinshiguang.core.platform.oem.SystemShareAndClipboard.copyText(
                                context = context,
                                label = label,
                                text = text,
                                sensitive = false,
                            )
                            ToastManager.show(toast)
                        },
                        onIgnoreVersion = { version ->
                            settingsViewModel.ignoreUpdateVersion(version)
                            ToastManager.show("已忽略 $version")
                        },
                    )

                    // 统一跨端一镜到底欢迎与版本焕新引导舞台（内置终章四核归心 + G2 真透明传送门）
                    OnboardingHost(
                        show = showOnboardingOverlay,
                        mode = onboardingMode,
                        settings = uiState.appSettings,
                        onStartScreenChanged = settingsViewModel::onStartScreenChanged,
                        onMaterialLevelChanged = settingsViewModel::onMaterialLevelChanged,
                        onThemeModeChanged = settingsViewModel::onThemeModeChanged,
                        onEnableReminder = { settingsViewModel.onReminderEnabledChanged(true) },
                        onTriggerHomeArrival = {
                            val targetTab = when (uiState.appSettings.startScreen) {
                                StartScreen.TODAY_SCHEDULE -> Destination.TodaySchedule
                                StartScreen.COURSE_SCHEDULE -> Destination.CourseSchedule
                            }
                            router.selectTab(targetTab)
                            triggerHomeThreeBeatArrival()
                        },
                        onComplete = {
                            showOnboardingOverlay = false
                            settingsViewModel.completeOnboarding()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    router: AppRouter,
    isMorphOpen: Boolean,
    onNavigate: (Destination) -> Unit,
    onNavigateWithMorph: (Destination, String, Rect, TransitionLayerSnapshot?) -> Unit,
    settingsViewModel: SettingsViewModel,
    hasUpdateBadge: Boolean,
    bottomBarEntranceProgress: () -> Float = { 1f },
) {
    val tabs = remember {
        listOf<Destination.MainDestination>(
            Destination.TodaySchedule,
            Destination.CourseSchedule,
            Destination.Service,
            Destination.Settings,
        )
    }
    val tabReselectFlow = remember {
        MutableSharedFlow<Destination.MainDestination>(extraBufferCapacity = 1)
    }
    CompositionLocalProvider(LocalTabReselectFlow provides tabReselectFlow) {
        MainTabScaffold(
            selectedTab = tabs.indexOf(router.activeTab).coerceAtLeast(0),
            hasUpdateBadge = hasUpdateBadge,
            bottomBarEntranceProgress = bottomBarEntranceProgress,
            pageKey = { tabs[it].routeId },
            onTabSelected = { index ->
                val target = tabs[index]
                if (target == router.activeTab && !router.hasOverlay) {
                    tabReselectFlow.tryEmit(target)
                } else {
                    router.selectTab(target)
                }
            },
        ) { pageIndex, backdrop ->
            when (tabs[pageIndex]) {
                Destination.TodaySchedule -> TodayScheduleScreen(
                    contentBackdrop = backdrop,
                    onNavigate = onNavigate,
                )
                Destination.CourseSchedule -> WeeklyScheduleScreen(
                    contentBackdrop = backdrop,
                    onNavigate = onNavigate,
                )
                Destination.Service -> ServiceScreen(
                    contentBackdrop = backdrop,
                    isTabActive = router.activeTab == Destination.Service && !router.hasOverlay && !isMorphOpen,
                    onNavigate = onNavigate,
                    onNavigateWithMorph = onNavigateWithMorph,
                )
                Destination.Settings -> SettingsScreen(
                    contentBackdrop = backdrop,
                    onNavigate = onNavigate,
                    viewModel = settingsViewModel,
                )
            }
        }
    }
}
