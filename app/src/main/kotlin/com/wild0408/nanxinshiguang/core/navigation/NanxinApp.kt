package com.wild0408.nanxinshiguang.core.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.ListView
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.NexioPopupHost
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCombinedBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.settings.data.StartScreen
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateDownloadState
import com.wild0408.nanxinshiguang.core.ui.components.AppBottomBar
import com.wild0408.nanxinshiguang.core.ui.components.HorizontalPageSwitch
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberPageSwitchState
import com.wild0408.nanxinshiguang.feature.onboarding.ui.OnboardingFinaleOverlay
import com.wild0408.nanxinshiguang.feature.onboarding.ui.OnboardingHost
import com.wild0408.nanxinshiguang.feature.onboarding.ui.OnboardingMotion
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleScreen
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleScreen
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseSheet
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.UpdateFoundBottomSheet
import com.wild0408.nanxinshiguang.feature.settings.ui.rememberApkInstallerTrigger
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinTheme
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsViewModel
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

    val needsOnboarding = uiState.isReady && (!uiState.appSettings.hasCompletedOnboarding || replayOnboarding)
    var showOnboardingOverlay by remember { mutableStateOf(false) }
    var onboardingExiting by remember { mutableStateOf(false) }
    var showFinaleOverlay by remember { mutableStateOf(false) }
    // 三段式首页立体进场动画进度：常态恒为 1f（零开销），引导退场/传送门展开时按节拍依次展开
    val homeContentReveal = remember { Animatable(1f) }
    val bottomBarReveal = remember { Animatable(1f) }
    val haptic = LocalHapticFeedback.current
    val onboardingSyncSnap by settingsViewModel.onboardingSyncSnapshot.collectAsStateWithLifecycle()
    val portalProfile by settingsViewModel.portalProfile.collectAsStateWithLifecycle()
    val newExamCount by settingsViewModel.newExamCount.collectAsStateWithLifecycle()

    LaunchedEffect(newExamCount) {
        newExamCount?.let { count ->
            ToastManager.show("最近新增了 $count 场考试")
            settingsViewModel.consumeNewExamNotice()
        }
    }

    LaunchedEffect(needsOnboarding) {
        if (needsOnboarding && !showOnboardingOverlay && !showFinaleOverlay) {
            onboardingExiting = false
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
                    animationSpec = OnboardingMotion.HomeArrivalSpring,
                )
            }
            launch {
                delay(240L)
                bottomBarReveal.animateTo(
                    targetValue = 1f,
                    animationSpec = OnboardingMotion.BottomBarPopSpring,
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

    CompositionLocalProvider(LocalAppRouter provides router) {
        NanxinTheme(settings = uiState.appSettings) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = NexioTheme.colorScheme.surface,
                popupHost = { NexioPopupHost() },
            ) { _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NexioTheme.colorScheme.surface),
                ) {
                    // 第 2 拍：首页内容区以圆角景深卡片形态从下方 +44dp、0.92x 舒展铺满全屏
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = homeContentReveal.value
                                if (showOnboardingOverlay || showFinaleOverlay || p < 0.999f) {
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
                        MainLayerTransition(state = mainTransition) {
                            MainShell(
                                router = router,
                                onNavigate = navigateWithSheet,
                                settingsViewModel = settingsViewModel,
                                hasUpdateBadge = badgeUpdate != null,
                                bottomBarEntranceProgress = { bottomBarReveal.value },
                            )
                        }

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
                        show = autoPromptUpdate != null && !showOnboardingOverlay && !showFinaleOverlay,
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

                    // 一镜到底初次启动引导舞台
                    if (showOnboardingOverlay) {
                        OnboardingHost(
                            settings = uiState.appSettings,
                            isExiting = onboardingExiting,
                            onStartScreenChanged = settingsViewModel::onStartScreenChanged,
                            onMaterialLevelChanged = settingsViewModel::onMaterialLevelChanged,
                            onThemeModeChanged = settingsViewModel::onThemeModeChanged,
                            onEnableReminder = { settingsViewModel.onReminderEnabledChanged(true) },
                            onRequestEnterHome = { playFinale ->
                                if (onboardingExiting || showFinaleOverlay) return@OnboardingHost
                                val targetTab = when (uiState.appSettings.startScreen) {
                                    StartScreen.TODAY_SCHEDULE -> Destination.TodaySchedule
                                    StartScreen.COURSE_SCHEDULE -> Destination.CourseSchedule
                                }
                                router.selectTab(targetTab)
                                onboardingExiting = true
                                if (playFinale) {
                                    // 点「进入南信拾光」：衔接四核归心 + 徽标涟漪 + G2 透明传送门扩幕
                                    showFinaleOverlay = true
                                } else {
                                    // 点「跳过」：保持利落直接进入三段式立体进场
                                    appScope.launch {
                                        delay(70L)
                                        triggerHomeThreeBeatArrival()
                                        delay(300L)
                                        showOnboardingOverlay = false
                                        onboardingExiting = false
                                        settingsViewModel.completeOnboarding()
                                    }
                                }
                            },
                        )
                    }

                    // 终章启幕过场：四核归心 -> 徽标破光双环涟漪 -> G2 真透明传送门扩幕 -> 接力首页立体进场
                    if (showFinaleOverlay) {
                        OnboardingFinaleOverlay(
                            userName = onboardingSyncSnap.userName ?: portalProfile?.name,
                            courseCount = onboardingSyncSnap.courseCount,
                            onCurtainOpaque = {
                                // 终章幕布已完全盖稳，安全卸载静态引导层，为透明传送门直露底层主页让道
                                showOnboardingOverlay = false
                                onboardingExiting = false
                            },
                            onTriggerHomeArrival = {
                                triggerHomeThreeBeatArrival()
                            },
                            onFinaleComplete = {
                                showFinaleOverlay = false
                                settingsViewModel.completeOnboarding()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    router: AppRouter,
    onNavigate: (Destination) -> Unit,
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
    val navItems = listOf(
        BottomBarItem(icon = NexioIcons.ListView, label = stringResource(R.string.nav_today_schedule)),
        BottomBarItem(icon = NexioIcons.Home, label = stringResource(R.string.nav_course_schedule)),
        BottomBarItem(icon = NexioIcons.GridView, label = stringResource(R.string.nav_service)),
        BottomBarItem(icon = NexioIcons.Settings, label = stringResource(R.string.nav_settings)),
    )

    val selectedIndex = tabs.indexOf(router.activeTab).coerceAtLeast(0)
    val pageSwitchState = rememberPageSwitchState(initialPage = selectedIndex)
    val scope = rememberCoroutineScope()
    val tabReselectFlow = remember {
        MutableSharedFlow<Destination.MainDestination>(extraBufferCapacity = 1)
    }

    LaunchedEffect(selectedIndex) {
        if (pageSwitchState.currentPage != selectedIndex) {
            pageSwitchState.animateTo(selectedIndex)
        }
    }

    val surfaceColor = NexioTheme.colorScheme.surface
    val surfaceBackdrop = rememberLayerBackdrop()
    val todayBackdrop = rememberLayerBackdrop()
    val scheduleBackdrop = rememberLayerBackdrop()
    val serviceBackdrop = rememberLayerBackdrop()
    val settingsBackdrop = rememberLayerBackdrop()
    val bottomBarSampleBackdrop = rememberLayerBackdrop()

    // 严格遵循《NexioUI 开发指南与踩坑规范》分层采样防循环：
    // surfaceBackdrop + 4 Tab 内容层 -> mainContentBackdrop（供底栏采样）
    // mainContentBackdrop + bottomBarSampleBackdrop -> overlayGlassBackdrop（供弹层连续采样）
    val mainContentBackdrop = rememberCombinedBackdrop(
        surfaceBackdrop,
        todayBackdrop,
        scheduleBackdrop,
        serviceBackdrop,
        settingsBackdrop,
    )
    val overlayGlassBackdrop = rememberCombinedBackdrop(mainContentBackdrop, bottomBarSampleBackdrop)

    CompositionLocalProvider(
        LocalOverlayDialogBackdrop provides if (NexioMaterial.isNone()) null else overlayGlassBackdrop,
        LocalTabReselectFlow provides tabReselectFlow,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = surfaceColor,
            popupHost = { NexioPopupHost() },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val p = bottomBarEntranceProgress()
                            if (p < 0.999f) {
                                translationY = 64.dp.toPx() * (1f - p)
                                val s = 0.88f + 0.12f * p
                                scaleX = s
                                scaleY = s
                                alpha = (p * 1.4f).coerceIn(0f, 1f)
                            }
                        }
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = bottomBarSampleBackdrop,
                                    recordKey = Triple(selectedIndex, hasUpdateBadge, surfaceColor.value),
                                )
                            },
                        ),
                ) {
                    AppBottomBar(
                        items = navItems,
                        selectedTab = selectedIndex,
                        onTabSelected = { index ->
                            val target = index.coerceIn(0, tabs.lastIndex)
                            if (tabs[target] == router.activeTab && !router.hasOverlay) {
                                tabReselectFlow.tryEmit(tabs[target])
                            } else {
                                router.selectTab(tabs[target])
                                scope.launch { pageSwitchState.animateTo(target) }
                            }
                        },
                        liquidGlassBackdrop = mainContentBackdrop,
                        badgeIndices = if (hasUpdateBadge) setOf(3) else emptySet(),
                    )
                }
            },
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                // 不透明纯色垫底层（background 在 layerBackdrop 之后，保证 coverage 恒为 1）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = surfaceBackdrop,
                                    recordKey = surfaceColor.value.toLong(),
                                )
                            },
                        )
                        .background(surfaceColor),
                )

                // 冷启动只组合当前页；在首屏稳定后分批预热相邻页面，避免启动后一次性触发四个 Tab 的组合与布局。
                var tabBeyondCount by remember { mutableIntStateOf(0) }
                LaunchedEffect(Unit) {
                    delay(700L)
                    tabBeyondCount = 2
                    delay(900L)
                    tabBeyondCount = 3
                    delay(1200L)
                    tabBeyondCount = tabs.size
                }

                HorizontalPageSwitch(
                    state = pageSwitchState,
                    pageCount = tabs.size,
                    beyondPageCount = tabBeyondCount,
                    pageKey = { tabs[it].routeId },
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    when (tabs[pageIndex]) {
                        Destination.TodaySchedule -> TodayScheduleScreen(
                            contentBackdrop = todayBackdrop,
                            onNavigate = onNavigate,
                        )
                        Destination.CourseSchedule -> WeeklyScheduleScreen(
                            contentBackdrop = scheduleBackdrop,
                            onNavigate = onNavigate,
                        )
                        Destination.Service -> ServiceScreen(
                            contentBackdrop = serviceBackdrop,
                            isTabActive = router.activeTab == Destination.Service && !router.hasOverlay,
                            onNavigate = onNavigate,
                        )
                        Destination.Settings -> SettingsScreen(
                            contentBackdrop = settingsBackdrop,
                            onNavigate = onNavigate,
                            viewModel = settingsViewModel,
                        )
                    }
                }
            }
        }
    }
}
