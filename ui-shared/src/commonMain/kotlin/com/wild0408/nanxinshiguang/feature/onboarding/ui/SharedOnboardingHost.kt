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
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import kotlinx.coroutines.launch
import com.haooz.softglass.shape.ContinuousCapsule

private enum class SharedOnboardingStage(val order: Int) {
    WELCOME(0),
    SHOWCASE(1),
}

private const val SHOWCASE_PAGE_COUNT = 2

/**
 * 跨平台共享欢迎引导主舞台（Desktop / iOS / HarmonyOS / Android 共享根均可挂载）。
 *
 * 流程：
 * 1. WELCOME：破晓迎宾页（应用名「南信拾光」、品牌徽标、浮岛动效与「开始体验」按钮）；
 * 2. SHOWCASE：活体功能展示与自定义（2 页 Pager：课表/实况 + 默认启动主页选择、校园 Bento 卡片）；
 * 3. FINALE：点击「进入南信拾光」后播放四核归心 / 徽标重现 / 透明传送门收尾动画；
 *    动画结束后回调 [onComplete]；若 [playFinale] 为 false 则点击完成按钮时立即回调 [onComplete]。
 *
 * 使用约定：
 * - 放在共享根全屏 `Box` 的最上层即可作为全屏覆盖层，状态栏 / 底部安全区自动避让；
 * - 内部使用 `zIndex(10f)`，可覆盖共享根悬浮底栏等高层级内容；
 * - `show = false` 时立即返回、不渲染任何内容，同时释放内部状态；
 * - 需要「重播引导」时只需将 `show` 由 false 置回 true，阶段 / 翻页 / 收尾状态均会自动重置；
 * - 收尾动画的透明传送门会透出宿主底层内容，请确保引导覆盖层下方已挂载共享根主界面。
 *
 * @param show 是否显示引导覆盖层；为 false 时完全不渲染。
 * @param startScreen 当前默认启动主页（周课表 / 今日）。
 * @param onStartScreenChanged 用户在展示页切换默认启动主页时回调，宿主应持久化该偏好。
 * @param onComplete 引导完成回调（点击「跳过」未单独提供 [onDismiss] 时也走此回调）。
 * @param onDismiss 跳过 / 关闭引导回调，默认与 [onComplete] 一致。
 * @param modifier 外部修饰符（默认无，内部会追加 `fillMaxSize`）。
 * @param userName 可选用户名；提供后欢迎页与收尾文案会显示温情问候。
 * @param courseCount 可选已载入课程数；大于 0 时收尾页展示「已为你载入 N 门课程」。
 * @param playFinale 是否播放收尾启幕动画；默认 true。
 */
@Composable
fun SharedOnboardingHost(
    show: Boolean,
    startScreen: SharedStartScreen,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onComplete: () -> Unit,
    onDismiss: () -> Unit = onComplete,
    modifier: Modifier = Modifier,
    isAlreadyBound: Boolean = false,
    onRequestPortalLogin: ((onSuccess: () -> Unit) -> Unit) = {},
    userName: String? = null,
    courseCount: Int = 0,
    playFinale: Boolean = true,
) {
    // 严格保证 show=false 时不渲染任何内容；下次 show=true 时内部状态自然全新初始化（重播重置）
    if (!show) return

    val scope = rememberCoroutineScope()

    var stage by remember { mutableStateOf(SharedOnboardingStage.WELCOME) }
    var navigatingForward by remember { mutableStateOf(true) }
    var finalePlaying by remember { mutableStateOf(false) }
    var finaleCurtainOpaque by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { SHOWCASE_PAGE_COUNT })

    // 安全区避让：Android 取 statusBars / navigationBars，桌面与 iOS 取 safeDrawing（无系统栏时为 0）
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

    val surfaceColor = NexioTheme.colorScheme.surface
    val stageBackdrop = rememberLayerBackdrop()

    fun moveToStage(target: SharedOnboardingStage) {
        navigatingForward = target.order >= stage.order
        stage = target
    }

    fun handleBack() {
        when (stage) {
            SharedOnboardingStage.WELCOME -> Unit
            SharedOnboardingStage.SHOWCASE -> {
                if (pagerState.currentPage > 0) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                } else {
                    moveToStage(SharedOnboardingStage.WELCOME)
                }
            }
        }
    }

    fun beginFinale() {
        if (playFinale) {
            finaleCurtainOpaque = false
            finalePlaying = true
        } else {
            onComplete()
        }
    }

    val isLastShowcasePage = stage == SharedOnboardingStage.SHOWCASE &&
        pagerState.currentPage == SHOWCASE_PAGE_COUNT - 1
    // 迎宾页底部自有操作区、介绍最后一页底部已是「进入南信拾光」，均隐藏顶部跳过，保持画面干净
    val showSubtleSkip = stage == SharedOnboardingStage.SHOWCASE &&
        !isLastShowcasePage &&
        !finalePlaying

    // 外层不绘制背景色：收尾幕布铺满后通过透明传送门透出底层共享根页面
    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(10f),
    ) {
        // 引导舞台层：收尾幕布完全铺满后整体透明隐藏，确保 BlendMode.Clear 可直透宿主底层
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (finaleCurtainOpaque) 0f else 1f
                },
        ) {
            // 1. 底层被采样舞台：严格遵循 NexioUI 规范，background 在 layerBackdrop 之后
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (NexioMaterial.isNone()) {
                            Modifier
                        } else {
                            Modifier.layerBackdrop(
                                backdrop = stageBackdrop,
                                recordKey = (
                                    stage.order * 100 +
                                        pagerState.currentPage * 10 +
                                        if (NexioTheme.isDark) 1 else 0
                                    ).toLong(),
                            )
                        },
                    )
                    .background(surfaceColor)
                    .padding(
                        start = safeStart,
                        end = safeEnd,
                        top = topInset + 54.dp,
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
                            isAlreadyBound = isAlreadyBound,
                            boundUserName = userName,
                            onRequestLogin = {
                                onRequestPortalLogin { moveToStage(SharedOnboardingStage.SHOWCASE) }
                            },
                            onContinueWithoutLogin = { moveToStage(SharedOnboardingStage.SHOWCASE) },
                        )

                        SharedOnboardingStage.SHOWCASE -> SharedOnboardingShowcaseStage(
                            pagerState = pagerState,
                            startScreen = startScreen,
                            onStartScreenChanged = onStartScreenChanged,
                        )
                    }
                }
            }

            // 2. 顶部轻盈状态栏：中间介绍页右侧仅放无框极轻文字「跳过」
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(
                        top = topInset + 12.dp,
                        start = 18.dp + safeStart,
                        end = 18.dp + safeEnd,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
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
                                onClick = onDismiss,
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

            // 3. 底部悬浮操作栏（仅介绍阶段显示；欢迎页自带主按钮）
            AnimatedVisibility(
                visible = stage == SharedOnboardingStage.SHOWCASE && !finalePlaying,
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
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 连续弹性胶囊步骤指示器（对应 2 页展示内容）
                    StepCapsuleIndicator(
                        totalSteps = SHOWCASE_PAGE_COUNT,
                        activeIndex = pagerState.currentPage,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = { handleBack() },
                            backdrop = stageBackdrop,
                            icon = NexioIcons.ChevronBackward,
                            contentDescription = "上一步",
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        val actionLabel = if (isLastShowcasePage) "进入南信拾光" else "下一步"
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
                                        if (pagerState.currentPage < SHOWCASE_PAGE_COUNT - 1) {
                                            scope.launch {
                                                pagerState.animateScrollToPage(
                                                    pagerState.currentPage + 1,
                                                )
                                            }
                                        } else {
                                            beginFinale()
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

        // 4. 终章收尾：四核归心 → 徽标重现 → 透明传送门扩幕，动画结束回调 onComplete
        if (finalePlaying) {
            SharedOnboardingFinaleOverlay(
                userName = userName,
                courseCount = courseCount,
                onCurtainOpaque = { finaleCurtainOpaque = true },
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
                targetValue = if (selected) 22.dp else 6.dp,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                label = "sharedOnboardingStepWidth",
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.onSurface.copy(alpha = 0.18f)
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
