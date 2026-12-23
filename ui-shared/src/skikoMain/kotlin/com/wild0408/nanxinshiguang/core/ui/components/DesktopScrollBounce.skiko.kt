package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.overscroll.OverscrollMath
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
actual fun Modifier.desktopWheelScrollAndBounce(
    scrollBehavior: SharedScrollBehavior?,
    onBounceOffsetChanged: ((Float) -> Unit)?,
): Modifier {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val wheelStepPx = with(density) { 64.dp.toPx() }
    val minRangePx = with(density) { 420.dp.toPx() }

    val latestScrollBehavior by rememberUpdatedState(scrollBehavior)
    val latestOnBounceOffsetChanged by rememberUpdatedState(onBounceOffsetChanged)

    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var overscrollOffset by remember { mutableFloatStateOf(0f) }
    var rawAccumulation by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun applyOffset(value: Float) {
        overscrollOffset = value
        latestOnBounceOffsetChanged?.invoke(value)
    }

    fun scheduleSettle() {
        settleJob?.cancel()
        settleJob = scope.launch {
            delay(110L)
            val start = overscrollOffset
            if (abs(start) > 0.5f) {
                OverscrollMath.settle(from = start, initialVelocity = 0f) { current ->
                    applyOffset(current)
                }
            }
            applyOffset(0f)
            rawAccumulation = 0f
            latestScrollBehavior?.nestedScrollConnection?.onPostFling(Velocity.Zero, Velocity.Zero)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            settleJob?.cancel()
            if (overscrollOffset != 0f) {
                latestOnBounceOffsetChanged?.invoke(0f)
            }
        }
    }

    return this
        .onSizeChanged { size ->
            if (size.height > 0) {
                containerHeightPx = size.height.toFloat()
            }
        }
        // 处于回弹偏移中且反向滚动时，先在 Initial 阶段平滑收回偏移，避免子列表跳变
        .pointerInput(wheelStepPx, minRangePx) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Scroll) continue
                    if (abs(overscrollOffset) <= 0.5f) continue

                    var deltaX = 0f
                    var deltaY = 0f
                    event.changes.forEach {
                        deltaX += it.scrollDelta.x
                        deltaY += it.scrollDelta.y
                    }
                    if (abs(deltaY) < 0.001f || abs(deltaX) > abs(deltaY)) continue

                    val wheelPx = -deltaY * wheelStepPx
                    val opposing = (overscrollOffset > 0f && wheelPx < 0f) ||
                        (overscrollOffset < 0f && wheelPx > 0f)
                    if (!opposing) continue

                    settleJob?.cancel()
                    val range = containerHeightPx.coerceAtLeast(minRangePx)
                    val currentRaw = if (abs(rawAccumulation) > 0.5f) {
                        rawAccumulation
                    } else {
                        OverscrollMath.rawDistance(overscrollOffset, range)
                    }
                    val nextRaw = currentRaw + wheelPx
                    if ((overscrollOffset > 0f && nextRaw <= 0f) || (overscrollOffset < 0f && nextRaw >= 0f)) {
                        rawAccumulation = 0f
                        applyOffset(0f)
                    } else {
                        rawAccumulation = nextRaw.coerceIn(-range, range)
                        applyOffset(OverscrollMath.dampedDistance(rawAccumulation, range))
                        scheduleSettle()
                    }
                    event.changes.forEach { it.consume() }
                }
            }
        }
        // 在 Final 阶段承接子列表因触顶/触底或短内容页丢弃的滚轮事件
        .pointerInput(wheelStepPx, minRangePx) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    if (event.type != PointerEventType.Scroll) continue
                    if (event.changes.any { it.isConsumed }) continue

                    var deltaX = 0f
                    var deltaY = 0f
                    event.changes.forEach {
                        deltaX += it.scrollDelta.x
                        deltaY += it.scrollDelta.y
                    }
                    if (abs(deltaY) < 0.001f || abs(deltaX) > abs(deltaY)) continue

                    var remainingY = -deltaY * wheelStepPx
                    settleJob?.cancel()

                    val sb = latestScrollBehavior
                    if (sb != null) {
                        if (remainingY < 0f) {
                            val consumed = sb.nestedScrollConnection.onPreScroll(
                                available = Offset(0f, remainingY),
                                source = NestedScrollSource.UserInput,
                            )
                            remainingY -= consumed.y
                        } else if (remainingY > 0f) {
                            val consumed = sb.nestedScrollConnection.onPostScroll(
                                consumed = Offset.Zero,
                                available = Offset(0f, remainingY),
                                source = NestedScrollSource.UserInput,
                            )
                            remainingY -= consumed.y
                        }
                    }

                    if (abs(remainingY) > 0.5f) {
                        val range = containerHeightPx.coerceAtLeast(minRangePx)
                        if (abs(overscrollOffset) > 0.5f && abs(rawAccumulation) <= 0.5f) {
                            rawAccumulation = OverscrollMath.rawDistance(overscrollOffset, range)
                        }
                        rawAccumulation = (rawAccumulation + remainingY).coerceIn(-range, range)
                        applyOffset(OverscrollMath.dampedDistance(rawAccumulation, range))
                    }

                    event.changes.forEach { it.consume() }
                    scheduleSettle()
                }
            }
        }
        .graphicsLayer {
            translationY = overscrollOffset
        }
}
