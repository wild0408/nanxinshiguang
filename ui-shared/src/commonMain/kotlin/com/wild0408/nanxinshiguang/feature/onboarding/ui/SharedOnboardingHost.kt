package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.PlatformBackHandler
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * 跨平台统一「苹果发布会 · 一镜到底」引导主舞台（Android / iOS / HarmonyOS / Desktop 唯一真相源）。
 *
 * 彻底摒弃分页面切换，全程在单一连续舞台（`sceneProgress: 0f..4f`）中完成物理形变：
 * - 支持点击推进、左右滑动、桌面端鼠标滚轮翻幕与系统返回回退；
 * - 终章以「四核归心 + 有机液态涟漪 + 棱镜虹膜 G2 真透明传送门」直透底层满血主页；
 * - 由 [OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION] 统一控制重大版本对新老用户的重弹。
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
    val sceneProgress = remember { Animatable(0f) }
    val openingSweep = remember { Animatable(0f) }
    var targetScene by remember { mutableIntStateOf(0) }
    var finalePlaying by remember { mutableStateOf(false) }
    var finaleCurtainOpaque by remember { mutableStateOf(false) }
    var isLensDragging by remember { mutableStateOf(false) }
    var rootWidthPx by remember { mutableFloatStateOf(1f) }
    var rootHeightPx by remember { mutableFloatStateOf(1f) }
    var pointerParallax by remember { mutableStateOf(Offset.Zero) }
    var lastWheelStepAtMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        openingSweep.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1100, easing = CubicBezierEasing(0.22f, 0.85f, 0.30f, 1f)),
        )
    }

    val keynoteSpring = remember {
        spring<Float>(dampingRatio = 0.86f, stiffness = 135f)
    }

    fun goToScene(index: Int) {
        val clamped = index.coerceIn(0, KEYNOTE_SCENE_COUNT - 1)
        if (clamped > 0 && targetScene == 0) {
            onWelcomeContinue()
        }
        targetScene = clamped
        scope.launch {
            sceneProgress.animateTo(clamped.toFloat(), keynoteSpring)
        }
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

    PlatformBackHandler(enabled = targetScene > 0 && !finalePlaying) {
        goToScene(targetScene - 1)
    }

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

    val studioBackdrop = rememberLayerBackdrop()
    val currentProgress = sceneProgress.value
    val isLastScene = targetScene == KEYNOTE_SCENE_COUNT - 1
    val isMajorUpdate = mode == OnboardingExperienceMode.MAJOR_UPDATE
    val needsLoginOnFinal = isLastScene && !isAlreadyBound && !isMajorUpdate

    val infinite = rememberInfiniteTransition(label = "keynoteCtaLoop")
    val ctaSheen by infinite.animateFloat(
        initialValue = -0.45f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, delayMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "keynoteCtaSheen",
    )

    val primary = NexioTheme.colorScheme.primary
    val emerald = Color(0xFF19C79B)

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(10f)
            .onSizeChanged { size ->
                rootWidthPx = size.width.toFloat().coerceAtLeast(1f)
                rootHeightPx = size.height.toFloat().coerceAtLeast(1f)
            }
            // 指针微视差 + 桌面端鼠标滚轮平滑翻幕
            .pointerInput(isLensDragging, finalePlaying) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        if (change != null) {
                            val nx = ((change.position.x / rootWidthPx) * 2f - 1f).coerceIn(-1f, 1f)
                            val ny = ((change.position.y / rootHeightPx) * 2f - 1f).coerceIn(-1f, 1f)
                            pointerParallax = Offset(nx, ny)
                        }
                        if (event.type == PointerEventType.Scroll && !isLensDragging && !finalePlaying) {
                            val deltaY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            val now = currentTimeMillis()
                            if (kotlin.math.abs(deltaY) > 0.05f && now - lastWheelStepAtMs > 420L) {
                                lastWheelStepAtMs = now
                                if (deltaY > 0f && targetScene < KEYNOTE_SCENE_COUNT - 1) {
                                    goToScene(targetScene + 1)
                                } else if (deltaY < 0f && targetScene > 0) {
                                    goToScene(targetScene - 1)
                                }
                            }
                        }
                    }
                }
            }
            // 移动端 / 触控板左右跟手滑动一镜到底
            .pointerInput(isLensDragging, finalePlaying) {
                if (isLensDragging || finalePlaying) return@pointerInput
                var dragAccum = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                        val deltaScene = -dragAmount / (rootWidthPx * 0.72f).coerceAtLeast(240f)
                        val nextVal = (sceneProgress.value + deltaScene).coerceIn(0f, (KEYNOTE_SCENE_COUNT - 1).toFloat())
                        scope.launch { sceneProgress.snapTo(nextVal) }
                    },
                    onDragEnd = {
                        val snapTarget = when {
                            dragAccum < -52f -> (targetScene + 1).coerceAtMost(KEYNOTE_SCENE_COUNT - 1)
                            dragAccum > 52f -> (targetScene - 1).coerceAtLeast(0)
                            else -> sceneProgress.value.roundToInt().coerceIn(0, KEYNOTE_SCENE_COUNT - 1)
                        }
                        goToScene(snapTarget)
                    },
                    onDragCancel = {
                        goToScene(sceneProgress.value.roundToInt().coerceIn(0, KEYNOTE_SCENE_COUNT - 1))
                    },
                )
            },
    ) {
        // 引导主舞台层：终章幕布铺满后透明隐藏，让 BlendMode.Clear 直透底层满血主页
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (finaleCurtainOpaque) 0f else 1f
                },
        ) {
            // 1. 全屏连续动态光域底座（被所有前景 SoftGlass 卡片与可拖动透镜实时采样折射）
            KeynoteContinuousBackdrop(
                sceneProgress = currentProgress,
                pointerParallax = pointerParallax,
                openingSweep = openingSweep.value,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (NexioMaterial.isNone()) {
                            Modifier
                        } else {
                            // 将 sceneProgress 离散化到 0.04 步长触发刷新，保证转场与第 3 幕液态折射实时跟帧
                            val quantized = (currentProgress * 25f).roundToInt().toLong()
                            Modifier.layerBackdrop(
                                backdrop = studioBackdrop,
                                recordKey = (
                                    quantized * 100L +
                                        materialLevel.ordinal * 10L +
                                        if (NexioTheme.isDark) 1L else 0L
                                    ),
                            )
                        },
                    ),
            )

            // 2. 一镜到底五幕连续形变主舞台
            KeynoteOneTakeStage(
                sceneProgress = currentProgress,
                studioBackdrop = studioBackdrop,
                pointerParallax = pointerParallax,
                mode = mode,
                startScreen = startScreen,
                themeMode = themeMode,
                materialLevel = materialLevel,
                isAlreadyBound = isAlreadyBound,
                userName = userName,
                courseCount = courseCount,
                onStartScreenChanged = onStartScreenChanged,
                onThemeModeChanged = onThemeModeChanged,
                onMaterialLevelChanged = onMaterialLevelChanged,
                onLensDraggingChanged = { isLensDragging = it },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = safeStart, end = safeEnd, top = topInset, bottom = bottomInset),
            )

            // 3. 顶部极简状态栏：左侧版本徽章 / 同步胶囊，右侧克制「跳过」
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .padding(
                        top = topInset + 14.dp,
                        start = 20.dp + safeStart,
                        end = 20.dp + safeEnd,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (topLeftStatusSlot != null && targetScene > 0) {
                        topLeftStatusSlot()
                    } else if (isMajorUpdate || mode == OnboardingExperienceMode.MANUAL_REPLAY) {
                        Row(
                            modifier = Modifier
                                .keynoteLiquidGlass(
                                    backdrop = studioBackdrop,
                                    shape = ContinuousCapsule,
                                    borderAlpha = 0.48f,
                                )
                                .padding(horizontal = 13.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(ContinuousCapsule)
                                    .background(emerald),
                            )
                            NexioText(
                                text = OnboardingReleaseConfig.releaseBadge,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !isLastScene && !finalePlaying,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(140)),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousCapsule)
                            .pressSpringClickable(
                                pressedScale = 0.92f,
                                hapticOnClick = true,
                                onClick = {
                                    onTriggerHomeArrival()
                                    onDismiss()
                                },
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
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

            // 4. 底部 Keynote 导航控制台（5 幕弹性进度胶囊 + 返回液态圆钮 + 流辉主按钮）
            AnimatedVisibility(
                visible = !finalePlaying,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 22.dp + safeStart,
                        end = 22.dp + safeEnd,
                        bottom = maxOf(bottomInset + 18.dp, 24.dp),
                    ),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // 5 幕可点击弹性指示胶囊
                        KeynoteStepIndicator(
                            totalSteps = KEYNOTE_SCENE_COUNT,
                            activeIndex = targetScene,
                            onSelectStep = { goToScene(it) },
                        )

                        val backRevealRaw = currentProgress.coerceIn(0f, 1f)
                        val backReveal = backRevealRaw * backRevealRaw * (3f - 2f * backRevealRaw)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (backReveal > 0.005f) {
                                Box(
                                    modifier = Modifier
                                        .width(52.dp * backReveal)
                                        .height(52.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .requiredSize(52.dp)
                                            .graphicsLayer {
                                                alpha = backReveal
                                                val s = 0.72f + 0.28f * backReveal
                                                scaleX = s
                                                scaleY = s
                                                translationX = (-14.dp).toPx() * (1f - backReveal)
                                            }
                                            .keynoteLiquidGlass(
                                                backdrop = studioBackdrop,
                                                shape = ContinuousCapsule,
                                                borderAlpha = 0.50f,
                                            )
                                            .then(
                                                if (backReveal > 0.5f) {
                                                    Modifier.pressSpringClickable(
                                                        pressedScale = 0.92f,
                                                        hapticOnClick = true,
                                                        onClick = { goToScene(targetScene - 1) },
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioIcon(
                                            imageVector = NexioIcons.ChevronBackward,
                                            contentDescription = "上一幕",
                                            tint = NexioTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp * backReveal))
                            }

                            val primaryLabel = when {
                                targetScene == 0 && isMajorUpdate -> "探索本次焕新"
                                targetScene == 0 -> "轻触启幕"
                                !isLastScene -> "继续"
                                needsLoginOnFinal -> "登录统一门户"
                                isMajorUpdate -> "立即开启焕新"
                                else -> "进入南信拾光"
                            }
                            val ctaShape = remember { ContinuousRoundedRectangle(26.dp) }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .clip(ctaShape)
                                    .background(Brush.horizontalGradient(listOf(primary, Color(0xFF2B9BFF))))
                                    .border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.36f),
                                        shape = ctaShape,
                                    )
                                    .pressSpringClickable(
                                        pressedScale = 0.96f,
                                        hapticOnClick = true,
                                        onClick = {
                                            when {
                                                !isLastScene -> goToScene(targetScene + 1)
                                                needsLoginOnFinal -> onRequestPortalLogin { beginFinale() }
                                                else -> beginFinale()
                                            }
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val sx = size.width * ctaSheen
                                    val band = size.width * 0.34f
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color.White.copy(alpha = 0.28f),
                                                Color.Transparent,
                                            ),
                                            start = Offset(sx - band, 0f),
                                            end = Offset(sx + band, size.height),
                                        ),
                                    )
                                }
                                AnimatedContent(
                                    targetState = primaryLabel,
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                                    modifier = Modifier.padding(horizontal = 28.dp),
                                    label = "keynoteCtaLabel",
                                ) { text ->
                                    NexioText(
                                        text = text,
                                        style = NexioTheme.textStyles.button,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        // 末幕未登录用户保留克制的「先体验一下」入口
                        if (needsLoginOnFinal) {
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousCapsule)
                                    .pressSpringClickable(
                                        pressedScale = 0.94f,
                                        hapticOnClick = true,
                                        onClick = { beginFinale() },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                            ) {
                                NexioText(
                                    text = "暂不登录，直接进入主页",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }

            // 5. 平台内嵌弹窗插槽（例如 Android 端 PortalBindScreen Sheet）
            overlaySheetSlot?.invoke()
        }

        // 6. 终章：四核归心 + 双层有机液态涟漪 + 棱镜虹膜 G2 真透明传送门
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
private fun KeynoteStepIndicator(
    totalSteps: Int,
    activeIndex: Int,
    onSelectStep: (Int) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until totalSteps) {
            val selected = index == activeIndex
            val width by animateDpAsState(
                targetValue = if (selected) 26.dp else 7.dp,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                label = "keynoteStepWidth$index",
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "keynoteStepColor$index",
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(7.dp)
                    .clip(ContinuousCapsule)
                    .background(color)
                    .pressSpringClickable(
                        pressedScale = 0.9f,
                        onClick = { onSelectStep(index) },
                    ),
            )
        }
    }
}
