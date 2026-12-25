package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import kotlinx.coroutines.launch

private enum class SharedOnboardingStage(val order: Int) {
    WELCOME(0),
    PERMISSIONS(1),
    SHOWCASE(2),
}

/**
 * 跨平台统一「液态光域 · Liquid Aura」欢迎与版本焕新引导主舞台（Android / iOS / HarmonyOS / Desktop 唯一真相源）。
 *
 * 架构：
 * - 底层 `auroraBackdrop` 承载全屏动态极光丝绸光域，响应指针/触控微视差并随阶段自动切换色域；
 * - 前景所有液态玻璃浮卡、3D 扇形 Bento 卡与底部胶囊均实时采样 `auroraBackdrop`，呈现真实 GPU 光学折射；
 * - 终章以「四核归心 + 双层有机液态涟漪 + 棱镜虹膜 G2 真透明传送门」直透底层满血主页。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SharedOnboardingHost(
    show: Boolean,
    startScreen: SharedStartScreen,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onComplete: () -> Unit,
    onDismiss: () -> Unit = onComplete,
    modifier: Modifier = Modifier,
    mode: OnboardingExperienceMode = OnboardingExperienceMode.FIRST_RUN,
    themeMode: SharedThemeMode = SharedThemeMode.FOLLOW_SYSTEM,
    onThemeModeChanged: (SharedThemeMode) -> Unit = {},
    materialLevel: NexioMaterialLevel = NexioMaterialLevel.Liquid,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit = {},
    isAlreadyBound: Boolean = false,
    onRequestPortalLogin: ((onSuccess: () -> Unit) -> Unit) = {},
    onWelcomeContinue: () -> Unit = {},
    topLeftStatusSlot: (@Composable () -> Unit)? = null,
    permissionStageSlot: (@Composable () -> Unit)? = null,
    overlaySheetSlot: (@Composable () -> Unit)? = null,
    userName: String? = null,
    courseCount: Int = 0,
    playFinale: Boolean = true,
    onTriggerHomeArrival: () -> Unit = {},
) {
    if (!show) return

    val scope = rememberCoroutineScope()
    val includePermissionStage = permissionStageSlot != null && mode != OnboardingExperienceMode.MAJOR_UPDATE

    var stage by remember { mutableStateOf(SharedOnboardingStage.WELCOME) }
    var navigatingForward by remember { mutableStateOf(true) }
    var finalePlaying by remember { mutableStateOf(false) }
    var finaleCurtainOpaque by remember { mutableStateOf(false) }
    var rootWidthPx by remember { mutableFloatStateOf(1f) }
    var rootHeightPx by remember { mutableFloatStateOf(1f) }
    var pointerParallax by remember { mutableStateOf(Offset.Zero) }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { SHARED_SHOWCASE_PAGE_COUNT })

    val safePadding = WindowInsets.safeDrawing.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeEnd = safePadding.calculateEndPadding(layoutDirection)
    val topInset = maxOf(
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        safePadding.calculateTopPadding(),
    )
    val bottomInset = maxOf(
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        safePadding.calculateBottomPadding(),
    )

    val auroraBackdrop = rememberLayerBackdrop()

    val auraMood = when (stage) {
        SharedOnboardingStage.WELCOME -> OnboardingAuraMood.WELCOME
        SharedOnboardingStage.PERMISSIONS -> OnboardingAuraMood.SCHEDULE
        SharedOnboardingStage.SHOWCASE -> when (pagerState.currentPage) {
            0 -> OnboardingAuraMood.SCHEDULE
            1 -> OnboardingAuraMood.BENTO
            else -> OnboardingAuraMood.MATERIAL_LAB
        }
    }

    fun moveToStage(target: SharedOnboardingStage) {
        navigatingForward = target.order >= stage.order
        stage = target
    }

    fun advanceFromWelcome() {
        onWelcomeContinue()
        moveToStage(
            if (includePermissionStage) SharedOnboardingStage.PERMISSIONS else SharedOnboardingStage.SHOWCASE,
        )
    }

    fun handleBack() {
        when (stage) {
            SharedOnboardingStage.WELCOME -> Unit
            SharedOnboardingStage.PERMISSIONS -> moveToStage(SharedOnboardingStage.WELCOME)
            SharedOnboardingStage.SHOWCASE -> {
                if (pagerState.currentPage > 0) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                } else {
                    moveToStage(
                        if (includePermissionStage) SharedOnboardingStage.PERMISSIONS else SharedOnboardingStage.WELCOME,
                    )
                }
            }
        }
    }

    BackHandler(enabled = stage != SharedOnboardingStage.WELCOME && !finalePlaying) {
        handleBack()
    }

    fun beginFinale() {
        if (playFinale) {
            finaleCurtainOpaque = false
            finalePlaying = true
        } else {
            onTriggerHomeArrival()
            onComplete()
        }
    }

    val isLastShowcasePage = stage == SharedOnboardingStage.SHOWCASE &&
        pagerState.currentPage == SHARED_SHOWCASE_PAGE_COUNT - 1
    val showSubtleSkip = stage != SharedOnboardingStage.WELCOME &&
        !isLastShowcasePage &&
        !finalePlaying

    val totalSteps = (if (includePermissionStage) 1 else 0) + SHARED_SHOWCASE_PAGE_COUNT
    val activeStepIndex = when (stage) {
        SharedOnboardingStage.WELCOME -> 0
        SharedOnboardingStage.PERMISSIONS -> 0
        SharedOnboardingStage.SHOWCASE -> (if (includePermissionStage) 1 else 0) + pagerState.currentPage
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(10f)
            .onSizeChanged { size ->
                rootWidthPx = size.width.toFloat().coerceAtLeast(1f)
                rootHeightPx = size.height.toFloat().coerceAtLeast(1f)
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pos = event.changes.firstOrNull()?.position
                        if (pos != null) {
                            val nx = ((pos.x / rootWidthPx) * 2f - 1f).coerceIn(-1f, 1f)
                            val ny = ((pos.y / rootHeightPx) * 2f - 1f).coerceIn(-1f, 1f)
                            pointerParallax = Offset(nx, ny)
                        }
                    }
                }
            },
    ) {
        // 引导舞台层：收尾幕布完全铺满后整体透明隐藏，确保 BlendMode.Clear 可直透宿主底层
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (finaleCurtainOpaque) 0f else 1f
                },
        ) {
            // 1. 全屏动态极光丝绸光域底座（被所有前景 SoftGlass 液态玻璃卡片实时采样折射）
            OnboardingKineticAuroraField(
                mood = auraMood,
                pointerParallax = pointerParallax,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (NexioMaterial.isNone()) {
                            Modifier
                        } else {
                            Modifier.layerBackdrop(
                                backdrop = auroraBackdrop,
                                recordKey = (
                                    auraMood.ordinal * 100 +
                                        materialLevel.ordinal * 10 +
                                        if (NexioTheme.isDark) 1 else 0
                                    ).toLong(),
                            )
                        },
                    ),
            )

            // 2. 前景引导内容舞台
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = safeStart,
                        end = safeEnd,
                        top = topInset + 52.dp,
                        bottom = bottomInset,
                    ),
            ) {
                AnimatedContent(
                    targetState = stage,
                    transitionSpec = {
                        SharedOnboardingMotion.sharedAxisTransition(forward = navigatingForward)
                    },
                    label = "sharedOnboardingStageSwitch",
                    modifier = Modifier.fillMaxSize(),
                ) { currentStage ->
                    when (currentStage) {
                        SharedOnboardingStage.WELCOME -> SharedOnboardingWelcomeStage(
                            mode = mode,
                            auroraBackdrop = auroraBackdrop,
                            pointerParallax = pointerParallax,
                            isAlreadyBound = isAlreadyBound,
                            boundUserName = userName,
                            onRequestLogin = {
                                onRequestPortalLogin { advanceFromWelcome() }
                            },
                            onContinueWithoutLogin = { advanceFromWelcome() },
                            onSkipDirectToHome = {
                                onTriggerHomeArrival()
                                onDismiss()
                            },
                        )

                        SharedOnboardingStage.PERMISSIONS -> {
                            permissionStageSlot?.invoke()
                        }

                        SharedOnboardingStage.SHOWCASE -> SharedOnboardingShowcaseStage(
                            pagerState = pagerState,
                            auroraBackdrop = auroraBackdrop,
                            startScreen = startScreen,
                            themeMode = themeMode,
                            materialLevel = materialLevel,
                            courseCount = courseCount,
                            onStartScreenChanged = onStartScreenChanged,
                            onThemeModeChanged = onThemeModeChanged,
                            onMaterialLevelChanged = onMaterialLevelChanged,
                        )
                    }
                }
            }

            // 3. 顶部轻盈状态栏（左侧可选平台同步状态胶囊，右侧中间页显示「跳过」）
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(
                        top = topInset + 12.dp,
                        start = 18.dp + safeStart,
                        end = 18.dp + safeEnd,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (stage != SharedOnboardingStage.WELCOME) {
                        topLeftStatusSlot?.invoke()
                    }
                }

                AnimatedVisibility(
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
                                    onTriggerHomeArrival()
                                    onDismiss()
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = "跳过",
                            style = NexioTheme.textStyles.footnote1,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.82f),
                        )
                    }
                }
            }

            // 4. 底部悬浮操作栏（权限页与介绍页显示；宽屏自动居中约束 520dp）
            AnimatedVisibility(
                visible = stage != SharedOnboardingStage.WELCOME && !finalePlaying,
                enter = fadeIn(tween(260)) + slideInVertically(
                    animationSpec = SharedOnboardingMotion.StageSlideSpring,
                    initialOffsetY = { it / 2 },
                ),
                exit = fadeOut(tween(180)) + slideOutVertically(
                    animationSpec = SharedOnboardingMotion.StageSlideSpring,
                    targetOffsetY = { it / 2 },
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp + safeStart,
                        end = 20.dp + safeEnd,
                        bottom = maxOf(bottomInset + 16.dp, 24.dp),
                    ),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 480.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        StepCapsuleIndicator(
                            totalSteps = totalSteps,
                            activeIndex = activeStepIndex,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(
                                onClick = { handleBack() },
                                backdrop = auroraBackdrop,
                                icon = NexioIcons.ChevronBackward,
                                contentDescription = "上一步",
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            val actionLabel = when {
                                isLastShowcasePage && mode == OnboardingExperienceMode.MAJOR_UPDATE -> "立即开启焕新"
                                isLastShowcasePage -> "进入南信拾光"
                                else -> "下一步"
                            }
                            val primaryShape = remember { ContinuousRoundedRectangle(24.dp) }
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
                                            when (stage) {
                                                SharedOnboardingStage.WELCOME -> advanceFromWelcome()
                                                SharedOnboardingStage.PERMISSIONS -> moveToStage(SharedOnboardingStage.SHOWCASE)
                                                SharedOnboardingStage.SHOWCASE -> {
                                                    if (pagerState.currentPage < SHARED_SHOWCASE_PAGE_COUNT - 1) {
                                                        scope.launch {
                                                            pagerState.animateScrollToPage(
                                                                pagerState.currentPage + 1,
                                                            )
                                                        }
                                                    } else {
                                                        beginFinale()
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
                                    label = "sharedPrimaryActionLabel",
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
            }

            // 5. 可选平台内嵌弹窗插槽（例如 Android 端 PortalBindScreen Sheet）
            overlaySheetSlot?.invoke()
        }

        // 6. 终章收尾：四核归心 → 徽标重现 → 棱镜虹膜透明传送门扩幕，动画结束回调 onComplete
        if (finalePlaying) {
            SharedOnboardingFinaleOverlay(
                userName = userName,
                courseCount = courseCount,
                mode = mode,
                onCurtainOpaque = { finaleCurtainOpaque = true },
                onTriggerHomeArrival = onTriggerHomeArrival,
                onFinaleComplete = onComplete,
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
                targetValue = if (selected) 24.dp else 6.dp,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                label = "sharedOnboardingStepWidth",
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "sharedOnboardingStepColor",
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(6.dp)
                    .clip(ContinuousCapsule)
                    .background(color),
            )
        }
    }
}
