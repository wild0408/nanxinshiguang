package com.wild0408.nanxinshiguang.ui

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
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.StartScreen
import com.wild0408.nanxinshiguang.tool.UpdateDownloadState
import com.wild0408.nanxinshiguang.ui.components.AppBottomBar
import com.wild0408.nanxinshiguang.ui.components.HorizontalPageSwitch
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.rememberPageSwitchState
import com.wild0408.nanxinshiguang.ui.navigation.AppNavHost
import com.wild0408.nanxinshiguang.ui.navigation.AppRouter
import com.wild0408.nanxinshiguang.ui.navigation.LocalAppRouter
import com.wild0408.nanxinshiguang.ui.navigation.MainLayerTransition
import com.wild0408.nanxinshiguang.ui.navigation.rememberAppRouter
import com.wild0408.nanxinshiguang.ui.navigation.rememberNavTransitionState
import com.wild0408.nanxinshiguang.ui.onboarding.OnboardingHost
import com.wild0408.nanxinshiguang.ui.onboarding.OnboardingMotion
import com.wild0408.nanxinshiguang.ui.schedule.TodayScheduleScreen
import com.wild0408.nanxinshiguang.ui.schedule.WeeklyScheduleScreen
import com.wild0408.nanxinshiguang.ui.service.ServiceScreen
import com.wild0408.nanxinshiguang.ui.settings.AddEditCourseSheet
import com.wild0408.nanxinshiguang.ui.settings.SettingsScreen
import com.wild0408.nanxinshiguang.ui.settings.UpdateFoundBottomSheet
import com.wild0408.nanxinshiguang.ui.settings.rememberApkInstallerTrigger
import com.wild0408.nanxinshiguang.ui.theme.NanxinTheme
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.main.SettingsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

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
    // 三段式首页立体进场动画进度：常态恒为 1f（零开销），引导退场时按节拍依次展开
    val homeContentReveal = remember { Animatable(1f) }
    val bottomBarReveal = remember { Animatable(1f) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(needsOnboarding) {
        if (needsOnboarding && !showOnboardingOverlay) {
            onboardingExiting = false
            homeContentReveal.snapTo(0f)
            bottomBarReveal.snapTo(0f)
            showOnboardingOverlay = true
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
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
                            ToastManager.show(toast)
                        },
                        onIgnoreVersion = { version ->
                            settingsViewModel.ignoreUpdateVersion(version)
                            ToastManager.show("已忽略 $version")
                        },
                    )

                    // 一镜到底初次启动引导舞台（位于顶层，完成时执行揭幕转场进入满血主页）
                    if (showOnboardingOverlay) {
                        OnboardingHost(
                            settings = uiState.appSettings,
                            isExiting = onboardingExiting,
                            onStartScreenChanged = settingsViewModel::onStartScreenChanged,
                            onMaterialLevelChanged = settingsViewModel::onMaterialLevelChanged,
                            onThemeModeChanged = settingsViewModel::onThemeModeChanged,
                            onEnableReminder = { settingsViewModel.onReminderEnabledChanged(true) },
                            onRequestEnterHome = {
                                if (onboardingExiting) return@OnboardingHost
                                val targetTab = when (uiState.appSettings.startScreen) {
                                    StartScreen.TODAY_SCHEDULE -> Destination.TodaySchedule
                                    StartScreen.COURSE_SCHEDULE -> Destination.CourseSchedule
                                }
                                router.selectTab(targetTab)
                                onboardingExiting = true
                                appScope.launch {
                                    // 第 1 拍（0ms）：引导层分层上掀消融
                                    // 第 2 拍（70ms）：首页内容以圆角景深卡片舒展铺满
                                    launch {
                                        delay(70L)
                                        homeContentReveal.animateTo(
                                            targetValue = 1f,
                                            animationSpec = OnboardingMotion.HomeArrivalSpring,
                                        )
                                    }
                                    // 第 3 拍（220ms）：悬浮液态玻璃底栏压轴弹性升起并轻触定格
                                    val barJob = launch {
                                        delay(220L)
                                        bottomBarReveal.animateTo(
                                            targetValue = 1f,
                                            animationSpec = OnboardingMotion.BottomBarPopSpring,
                                        )
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    // 引导帷幕完全消融后即可卸载引导层，不影响底层收尾弹簧
                                    delay(360L)
                                    showOnboardingOverlay = false
                                    onboardingExiting = false
                                    settingsViewModel.completeOnboarding()
                                    barJob.join()
                                }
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
                                Modifier.layerBackdrop(backdrop = bottomBarSampleBackdrop)
                            },
                        ),
                ) {
                    AppBottomBar(
                        items = navItems,
                        selectedTab = selectedIndex,
                        onTabSelected = { index ->
                            val target = index.coerceIn(0, tabs.lastIndex)
                            router.selectTab(tabs[target])
                            scope.launch { pageSwitchState.animateTo(target) }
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
