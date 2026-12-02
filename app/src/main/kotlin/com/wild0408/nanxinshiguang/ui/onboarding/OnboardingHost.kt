package com.wild0408.nanxinshiguang.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.data.model.AppSettingsModel
import com.wild0408.nanxinshiguang.data.model.AppThemeMode
import com.wild0408.nanxinshiguang.data.model.StartScreen
import com.wild0408.nanxinshiguang.data.portal.OnboardingBackgroundSyncer
import com.wild0408.nanxinshiguang.data.portal.OnboardingSyncSnapshot
import com.wild0408.nanxinshiguang.data.repository.PortalBindingState
import com.wild0408.nanxinshiguang.data.repository.PortalCredentialRepository
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.portal.PortalBindPresentation
import com.wild0408.nanxinshiguang.ui.portal.PortalBindScreen
import com.haooz.nexioui.material.NexioMaterialLevel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private enum class OnboardingStage(val order: Int) {
    WELCOME(0),
    PERMISSIONS(1),
    SHOWCASE(2),
}

private const val SHOWCASE_PAGE_COUNT = 3

/**
 * 一镜到底初次启动引导主舞台。
 *
 * 完整编排：
 * 1. WELCOME（破晓迎宾页）：点击底部「登录统一门户」后再弹出原生 `PortalBindScreen(Sheet)`；
 * 2. 登录成功 → 关闭 Sheet → 立刻点火 `OnboardingBackgroundSyncer` 并发预拉全量校园数据 →
 *    顶部滑出 SoftGlass 实时同步胶囊 → 水平共享轴无缝滑入 PERMISSIONS（核心权限页）；
 * 3. SHOWCASE（3 页活体介绍 + 真实课表注入 + SoftGlass 材质实验室）；
 * 4. 点击「进入南信拾光」→ 通知根壳预挂载满血首页 → 执行液态玻璃帷幕揭开转场退出。
 */
@Composable
fun OnboardingHost(
    settings: AppSettingsModel,
    isExiting: Boolean,
    onStartScreenChanged: (StartScreen) -> Unit,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onEnableReminder: () -> Unit,
    onRequestEnterHome: (playFinale: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val syncer: OnboardingBackgroundSyncer = koinInject()
    val credentialRepo: PortalCredentialRepository = koinInject()
    val syncSnapshot by syncer.snapshot.collectAsStateWithLifecycle()
    val portalState by credentialRepo.state.collectAsStateWithLifecycle()
    val portalProfile by credentialRepo.profile.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var stage by remember { mutableStateOf(OnboardingStage.WELCOME) }
    var navigatingForward by remember { mutableStateOf(true) }
    var showLoginSheet by remember { mutableStateOf(false) }

    val showcasePagerState = rememberPagerState(initialPage = 0, pageCount = { SHOWCASE_PAGE_COUNT })

    LaunchedEffect(Unit) {
        credentialRepo.load()
    }

    fun moveToStage(target: OnboardingStage) {
        navigatingForward = target.order >= stage.order
        stage = target
    }

    fun handleBackNavigation() {
        if (showLoginSheet) {
            showLoginSheet = false
            return
        }
        when (stage) {
            OnboardingStage.WELCOME -> Unit
            OnboardingStage.PERMISSIONS -> moveToStage(OnboardingStage.WELCOME)
            OnboardingStage.SHOWCASE -> {
                if (showcasePagerState.currentPage > 0) {
                    scope.launch { showcasePagerState.animateScrollToPage(showcasePagerState.currentPage - 1) }
                } else {
                    moveToStage(OnboardingStage.PERMISSIONS)
                }
            }
        }
    }

    BackHandler(enabled = stage != OnboardingStage.WELCOME || showLoginSheet) {
        handleBackNavigation()
    }

    // 第 1 拍退场进度：分层上掀消融（内容层上推微缩、顶底栏反向优雅滑出）
    val exitProgress by animateFloatAsState(
        targetValue = if (isExiting) 1f else 0f,
        animationSpec = OnboardingMotion.RevealHomeSpring,
        label = "onboardingCurtainExit",
    )

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val surfaceColor = NexioTheme.colorScheme.surface
    val stageBackdrop = rememberLayerBackdrop()

    val isAlreadyBound = portalState is PortalBindingState.Bound
    val displayUserName = syncSnapshot.userName ?: portalProfile?.name
    val isLastShowcasePage = stage == OnboardingStage.SHOWCASE &&
        showcasePagerState.currentPage == SHOWCASE_PAGE_COUNT - 1
    // 迎宾页（底部已有“暂不登录”）与介绍最后一页（底部已是“进入南信拾光”）均隐藏跳过，保持顶部极致干净
    val showSubtleSkip = stage != OnboardingStage.WELCOME && !isLastShowcasePage && !isExiting

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (1f - exitProgress * 1.25f).coerceIn(0f, 1f)
            },
    ) {
        // 1. 底层被采样舞台：严格遵循 NexioUI 规范，background 在 layerBackdrop 之后
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (NexioMaterial.isNone()) Modifier
                    else Modifier.layerBackdrop(
                        backdrop = stageBackdrop,
                        recordKey = (stage.order * 100 + showcasePagerState.currentPage * 10 + settings.materialLevel.ordinal).toLong(),
                    ),
                )
                .background(surfaceColor)
                .graphicsLayer {
                    translationY = -exitProgress * 96f
                    val s = 1f - exitProgress * 0.08f
                    scaleX = s
                    scaleY = s
                }
                .padding(top = statusBarTop + 54.dp, bottom = navBarBottom),
        ) {
            AnimatedContent(
                targetState = stage,
                transitionSpec = { OnboardingMotion.sharedAxisTransition(forward = navigatingForward) },
                label = "onboardingStageSwitch",
                modifier = Modifier.fillMaxSize(),
            ) { currentStage ->
                when (currentStage) {
                    OnboardingStage.WELCOME -> OnboardingWelcomeStage(
                        isAlreadyBound = isAlreadyBound,
                        boundUserName = displayUserName,
                        onRequestLogin = { showLoginSheet = true },
                        onContinueWithoutLogin = {
                            if (isAlreadyBound) {
                                syncer.startFullSync(forceRestart = false)
                            } else {
                                syncer.warmupPublicOnly()
                            }
                            moveToStage(OnboardingStage.PERMISSIONS)
                        },
                    )

                    OnboardingStage.PERMISSIONS -> OnboardingPermissionStage(
                        userName = displayUserName,
                        onEnableReminder = onEnableReminder,
                    )

                    OnboardingStage.SHOWCASE -> OnboardingShowcaseStage(
                        pagerState = showcasePagerState,
                        settings = settings,
                        syncSnapshot = syncSnapshot,
                        onStartScreenChanged = onStartScreenChanged,
                        onMaterialLevelChanged = onMaterialLevelChanged,
                        onThemeModeChanged = onThemeModeChanged,
                    )
                }
            }
        }

        // 2. 顶部轻盈状态栏（迎宾页零按钮保持极致纯粹；中间页右侧仅放无框极轻文字「跳过」）
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = -exitProgress * 56f
                    alpha = (1f - exitProgress * 1.4f).coerceIn(0f, 1f)
                }
                .padding(top = statusBarTop + 12.dp, start = 18.dp, end = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // 左侧同步状态实时胶囊（仅登录同步时出现）
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = syncSnapshot.started && stage != OnboardingStage.WELCOME,
                    enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { -it / 2 }),
                    exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { -it / 2 }),
                ) {
                    LiveSyncStatusPill(snapshot = syncSnapshot)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // 极轻无框次要文字「跳过」，无阴影无厚重外壳，不打断呼吸感
            androidx.compose.animation.AnimatedVisibility(
                visible = showSubtleSkip,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(160)),
            ) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .pressSpringClickable(
                            pressedScale = 0.92f,
                            hapticOnClick = true,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onRequestEnterHome(false)
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = "跳过",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.78f),
                    )
                }
            }
        }

        // 3. 底部悬浮玻璃操作栏（退场时向下轻盈撤出，为首页底栏弹性升起让出舞台）
        AnimatedVisibility(
            visible = stage != OnboardingStage.WELCOME,
            enter = fadeIn(tween(260)) + slideInVertically(
                animationSpec = OnboardingMotion.StageSlideSpring,
                initialOffsetY = { it / 2 },
            ),
            exit = fadeOut(tween(180)) + slideOutVertically(
                animationSpec = OnboardingMotion.StageSlideSpring,
                targetOffsetY = { it / 2 },
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = exitProgress * 84f
                    alpha = (1f - exitProgress * 1.5f).coerceIn(0f, 1f)
                }
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    bottom = maxOf(navBarBottom + 16.dp, 24.dp),
                ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 4 步连续弹性胶囊指示器（权限页=0, 介绍页=1..3）
                val activeStepIndex = when (stage) {
                    OnboardingStage.WELCOME -> 0
                    OnboardingStage.PERMISSIONS -> 0
                    OnboardingStage.SHOWCASE -> 1 + showcasePagerState.currentPage
                }
                StepCapsuleIndicator(
                    totalSteps = 1 + SHOWCASE_PAGE_COUNT,
                    activeIndex = activeStepIndex,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            handleBackNavigation()
                        },
                        backdrop = stageBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "上一步",
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    val actionLabel = when {
                        stage == OnboardingStage.PERMISSIONS -> "继续"
                        !isLastShowcasePage -> "下一步"
                        else -> "进入南信拾光"
                    }

                    val primaryShape = ContinuousRoundedRectangle(24.dp)
                    Box(
                        modifier = Modifier
                            .animateContentSize(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
                            )
                            .then(
                                if (isLastShowcasePage) Modifier.weight(1f) else Modifier,
                            )
                            .height(50.dp)
                            .clip(primaryShape)
                            .background(NexioTheme.colorScheme.primary)
                            .pressSpringClickable(
                                pressedScale = 0.95f,
                                hapticOnClick = true,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    when (stage) {
                                        OnboardingStage.WELCOME -> moveToStage(OnboardingStage.PERMISSIONS)
                                        OnboardingStage.PERMISSIONS -> moveToStage(OnboardingStage.SHOWCASE)
                                        OnboardingStage.SHOWCASE -> {
                                            if (showcasePagerState.currentPage < SHOWCASE_PAGE_COUNT - 1) {
                                                scope.launch {
                                                    showcasePagerState.animateScrollToPage(
                                                        showcasePagerState.currentPage + 1,
                                                    )
                                                }
                                            } else {
                                                onRequestEnterHome(true)
                                            }
                                        }
                                    }
                                },
                            )
                            .padding(horizontal = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = actionLabel,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            label = "primaryActionLabel",
                        ) { label ->
                            NexioText(
                                text = label,
                                style = NexioTheme.textStyles.button,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 4. 原生统一门户登录弹窗（点击「登录统一门户」后再优雅弹出，复用完整绑定流）
        PortalBindScreen(
            onBack = { showLoginSheet = false },
            onCompleted = {
                showLoginSheet = false
                // 绑定成功瞬间点火后台全量预拉，并丝滑推进至权限配置阶段
                syncer.startFullSync(forceRestart = true)
                scope.launch {
                    delay(180L)
                    moveToStage(OnboardingStage.PERMISSIONS)
                }
            },
            presentation = PortalBindPresentation.Sheet,
            show = showLoginSheet,
        )
    }
}

@Composable
private fun LiveSyncStatusPill(snapshot: OnboardingSyncSnapshot) {
    val finished = snapshot.isFinished
    val pillBg by animateColorAsState(
        targetValue = if (finished) {
            Color(0xFF2E9E5B).copy(alpha = if (NexioTheme.isDark) 0.24f else 0.14f)
        } else {
            NexioTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "syncPillBg",
    )
    val accentColor by animateColorAsState(
        targetValue = if (finished) Color(0xFF2E9E5B) else NexioTheme.colorScheme.primary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "syncPillAccent",
    )

    val shape = CircleShape
    Row(
        modifier = Modifier
            .clip(shape)
            .background(pillBg)
            .border(
                width = 0.8.dp,
                color = accentColor.copy(alpha = 0.28f),
                shape = shape,
            )
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (finished) {
            Icon(
                imageVector = NexioIcons.Ok,
                contentDescription = "已同步",
                tint = accentColor,
                modifier = Modifier.size(13.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }

        AnimatedContent(
            targetState = snapshot.activeLabel.ifBlank { "后台同步中…" },
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "syncStatusLabel",
        ) { text ->
            NexioText(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (finished) accentColor else NexioTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StepCapsuleIndicator(
    totalSteps: Int,
    activeIndex: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until totalSteps) {
            val selected = index == activeIndex
            val width by animateDpAsState(
                targetValue = if (selected) 22.dp else 6.dp,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                label = "stepWidth",
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "stepColor",
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
