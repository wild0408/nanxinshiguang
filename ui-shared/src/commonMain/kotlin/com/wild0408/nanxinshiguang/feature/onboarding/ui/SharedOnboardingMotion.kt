package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 共享引导页全流程统一物理曲线与转场参数（移植自 Android `OnboardingMotion`）。
 *
 * 仅依赖 Compose Multiplatform 公共 API，可在 Android / iOS / 鸿蒙 / 桌面端共用，
 * 保证「迎宾 → 功能展示 → 收尾启幕」的手感与 Android 端一致。
 */
object SharedOnboardingMotion {
    val StageSlideSpring = spring<IntOffset>(
        dampingRatio = 0.86f,
        stiffness = 320f,
    )

    val StageScaleSpring = spring<Float>(
        dampingRatio = 0.84f,
        stiffness = 300f,
    )

    val HeroPopSpring = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = 240f,
    )

    val RevealHomeSpring = spring<Float>(
        dampingRatio = 0.84f,
        stiffness = 280f,
    )

    /** 首页主体由远及近舒展铺满的从容弹簧。 */
    val HomeArrivalSpring = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = 140f,
    )

    /** 首页悬浮液态玻璃底栏压轴升起的优雅弹簧。 */
    val BottomBarPopSpring = spring<Float>(
        dampingRatio = 0.76f,
        stiffness = 175f,
    )

    /**
     * 共享轴水平景深转场：
     * 前进时旧阶段向左退 22% 并微缩淡出，新阶段从右 22% 放大滑入；回退完全镜像。
     */
    fun sharedAxisTransition(forward: Boolean): ContentTransform {
        val dir = if (forward) 1 else -1
        return (
            slideInHorizontally(
                animationSpec = StageSlideSpring,
                initialOffsetX = { fullWidth -> (fullWidth * 0.22f * dir).toInt() },
            ) + scaleIn(
                animationSpec = StageScaleSpring,
                initialScale = 0.96f,
            ) + fadeIn(
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            )
            ) togetherWith (
            slideOutHorizontally(
                animationSpec = StageSlideSpring,
                targetOffsetX = { fullWidth -> (-fullWidth * 0.22f * dir).toInt() },
            ) + scaleOut(
                animationSpec = StageScaleSpring,
                targetScale = 0.94f,
            ) + fadeOut(
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            )
            )
    }
}

/**
 * 阶梯弹簧入场修饰符：仅在 `graphicsLayer` 期消费进度，组合期零逐帧重组。
 */
internal fun Modifier.onboardingStaggeredEntrance(
    delayMillis: Int = 0,
    offsetY: Dp = 20.dp,
    initialScale: Float = 0.96f,
): Modifier = composed {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 270f,
        ),
        label = "sharedOnboardingStaggeredProgress",
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "sharedOnboardingStaggeredAlpha",
    )
    val offsetYPx = with(LocalDensity.current) { offsetY.toPx() }
    this.graphicsLayer {
        translationY = offsetYPx * (1f - progress)
        val s = initialScale + (1f - initialScale) * progress
        scaleX = s
        scaleY = s
        this.alpha = alpha
    }
}

/**
 * 极克制的缓慢呼吸漂浮修饰符（纯 `graphicsLayer` 驱动，120Hz 零重组开销）。
 */
internal fun Modifier.onboardingGentleFloating(
    amplitude: Dp = 4.dp,
    durationMillis: Int = 3400,
    initialDirection: Float = 1f,
): Modifier = composed {
    val infinite = rememberInfiniteTransition(label = "sharedOnboardingGentleFloat")
    val phase by infinite.animateFloat(
        initialValue = -initialDirection,
        targetValue = initialDirection,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sharedOnboardingFloatPhase",
    )
    val ampPx = with(LocalDensity.current) { amplitude.toPx() }
    this.graphicsLayer {
        translationY = phase * ampPx
    }
}

/**
 * 循环进度脉冲（用于实况胶囊拟真进度条展示）。
 */
@Composable
internal fun rememberSimulatedClassProgress(): Float {
    val infinite = rememberInfiniteTransition(label = "sharedOnboardingLiveClassProgress")
    val progress by infinite.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.82f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sharedOnboardingProgressFrac",
    )
    return progress
}
