package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.theme.NexioTheme
import kotlinx.coroutines.launch
import kotlin.math.exp
import com.haooz.softglass.shape.ContinuousCapsule

private val RefreshThreshold = 72.dp
private val MaxPullDistance = 128.dp
private val PillSize = 38.dp
private val PillRevealClearance = 8.dp
private val PillRestingTopMargin = 6.dp

private fun dampedPull(raw: Float, maxPx: Float): Float =
    if (raw <= 0f) 0f else maxPx * (1f - exp(-raw / (maxPx * 1.45f)))

/**
 * Pure Compose Foundation pull-to-refresh container cooperating with
 * `LazyColumn` + `overScrollVertical()` + `CollapsibleTopAppBar`'s `nestedScrollConnection`.
 *
 * Uses asymptotic rubber-band damping, translates content 1:1 with the floating indicator while
 * dragging, consumes all downward overscroll so child overscroll never fights, and springs
 * content back immediately on release without ever suspending in `onPreFling`.
 */
@Composable
fun NexioPullRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    indicatorTopPadding: Dp = 0.dp,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val thresholdPx = with(density) { RefreshThreshold.toPx() }
    val maxPullPx = with(density) { MaxPullDistance.toPx() }
    val pillSizePx = with(density) { PillSize.toPx() }
    val pillRevealDistancePx = with(density) { (PillSize + PillRevealClearance).toPx() }
    val restingTopMarginPx = with(density) { PillRestingTopMargin.toPx() }

    val currentRefreshing by rememberUpdatedState(isRefreshing)
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentEnabled by rememberUpdatedState(enabled)

    val contentOffset = remember { Animatable(0f) }
    val indicatorOffset = remember { Animatable(restingTopMarginPx) }
    val refreshReveal = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var thresholdHapticFired by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing, enabled) {
        if (!enabled) {
            rawPullPx = 0f
            isDragging = false
            thresholdHapticFired = false
            launch {
                if (contentOffset.value > 0f) {
                    contentOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }
            if (refreshReveal.value > 0f) {
                refreshReveal.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        } else if (isRefreshing) {
            if (contentOffset.value > 0.5f) {
                // Transitioning from an active user pull: keep full reveal without shrinking.
                refreshReveal.snapTo((contentOffset.value / pillRevealDistancePx).coerceIn(0f, 1f))
            } else {
                // Programmatic refresh without a pull: reveal in place at the resting margin.
                indicatorOffset.snapTo(restingTopMarginPx)
            }
            if (!isDragging && contentOffset.value > 0f) {
                launch {
                    contentOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }
            launch {
                indicatorOffset.animateTo(
                    targetValue = restingTopMarginPx,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            refreshReveal.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        } else if (!isDragging) {
            rawPullPx = 0f
            thresholdHapticFired = false
            launch {
                if (contentOffset.value > 0f) {
                    contentOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }
            refreshReveal.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    val nestedScrollConnection = remember(thresholdPx, maxPullPx, pillSizePx, restingTopMarginPx, haptic) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!currentEnabled || source != NestedScrollSource.UserInput || currentRefreshing) {
                    return Offset.Zero
                }
                if (available.y < 0f && rawPullPx > 0f) {
                    isDragging = true
                    val prevRaw = rawPullPx
                    val nextRaw = (rawPullPx + available.y).coerceAtLeast(0f)
                    val consumedY = nextRaw - prevRaw
                    rawPullPx = nextRaw
                    val damped = dampedPull(nextRaw, maxPullPx)
                    if (nextRaw == 0f) {
                        thresholdHapticFired = false
                    }
                    scope.launch {
                        contentOffset.snapTo(damped)
                        indicatorOffset.snapTo((damped - pillSizePx) * 0.5f)
                    }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!currentEnabled || source != NestedScrollSource.UserInput || currentRefreshing) {
                    return Offset.Zero
                }
                if (available.y > 0f) {
                    isDragging = true
                    rawPullPx += available.y
                    val damped = dampedPull(rawPullPx, maxPullPx)
                    if (!thresholdHapticFired && damped >= thresholdPx) {
                        thresholdHapticFired = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    scope.launch {
                        if (refreshReveal.value > 0f) {
                            refreshReveal.snapTo(0f)
                        }
                        contentOffset.snapTo(damped)
                        indicatorOffset.snapTo((damped - pillSizePx) * 0.5f)
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawPullPx > 0f || isDragging) {
                    val damped = dampedPull(rawPullPx, maxPullPx)
                    val shouldRefresh = currentEnabled && !currentRefreshing && damped >= thresholdPx
                    rawPullPx = 0f
                    isDragging = false
                    thresholdHapticFired = false

                    if (shouldRefresh) {
                        currentOnRefresh()
                    }
                    scope.launch {
                        launch {
                            contentOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                        if (shouldRefresh || currentRefreshing) {
                            launch {
                                indicatorOffset.snapTo((damped - pillSizePx) * 0.5f)
                                indicatorOffset.animateTo(
                                    targetValue = restingTopMarginPx,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    val gapPx = contentOffset.value
    val isPulling = isDragging || (!isRefreshing && gapPx > 0.5f)
    val progress = (gapPx / thresholdPx).coerceIn(0f, 1.25f)
    val pullReveal = (gapPx / pillRevealDistancePx).coerceIn(0f, 1f)
    val pillTranslationY = if (isPulling) {
        (gapPx - pillSizePx) * 0.5f
    } else {
        indicatorOffset.value
    }
    val revealScale = if (isPulling) pullReveal else refreshReveal.value
    val revealAlpha = if (isPulling) pullReveal else refreshReveal.value
    val showIndicator = isRefreshing || (isPulling && gapPx > 1f) || refreshReveal.value > 0.01f

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = gapPx },
        ) {
            content()
        }

        if (showIndicator) {
            val pillSurface = NexioTheme.colorScheme.surfaceContainerHigh
            val pillBorder = NexioTheme.colorScheme.outline.copy(alpha = 0.22f)
            val activeColor = NexioTheme.colorScheme.primary
            val idleColor = NexioTheme.colorScheme.onSurfaceVariantSummary
            val indicatorColor = if (isRefreshing || progress >= 1f) activeColor else idleColor

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = indicatorTopPadding)
                    .graphicsLayer {
                        translationY = pillTranslationY
                        scaleX = revealScale
                        scaleY = revealScale
                        alpha = revealAlpha
                    }
                    .size(PillSize)
                    .shadow(elevation = 6.dp, shape = ContinuousCapsule, clip = false)
                    .background(pillSurface, ContinuousCapsule)
                    .border(0.75.dp, pillBorder, ContinuousCapsule),
                contentAlignment = Alignment.Center,
            ) {
                if (isRefreshing || !isPulling) {
                    CircularProgressIndicator(size = 18.dp)
                } else {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val strokeWidth = 2.2.dp.toPx()
                        val clamped = progress.coerceIn(0f, 1f)
                        drawArc(
                            color = indicatorColor,
                            startAngle = -90f + clamped * 240f,
                            sweepAngle = 40f + clamped * 240f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }
    }
}
