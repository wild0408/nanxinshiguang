package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.overscroll.LocalOverScrollState
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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

    val ambientEdge = LocalScrollEdgeState.current
    val targetEdge = scrollBehavior?.edge ?: ambientEdge
    val overScrollState = LocalOverScrollState.current

    val latestScrollBehavior by rememberUpdatedState(scrollBehavior)
    val latestOnBounceOffsetChanged by rememberUpdatedState(onBounceOffsetChanged)

    val wheelDispatcher = remember { NestedScrollDispatcher() }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun readCurrentBounceOffset(): Float =
        targetEdge?.overScrollPx ?: overScrollState.offset

    fun scheduleSettle(delayMs: Long = 110L) {
        settleJob?.cancel()
        settleJob = scope.launch {
            delay(delayMs)
            wheelDispatcher.dispatchPostFling(Velocity.Zero, Velocity.Zero)
            latestScrollBehavior?.nestedScrollConnection?.onPostFling(Velocity.Zero, Velocity.Zero)
        }
    }

    // 监听子列表快速滚动撞边时派发的剩余 postScroll：
    // Desktop MouseWheelScrollingLogic 撞边取消动画时往往不会派发 onPostFling，
    // 这里接管定时触发原生 OverscrollNode 回弹，杜绝撞顶/撞底卡住。
    val settleWatchConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (abs(available.y) > 0.5f) {
                    scheduleSettle(110L)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                settleJob?.cancel()
                return Velocity.Zero
            }
        }
    }

    // 双保险看门狗：同步回弹偏移给 backdrop 重录；若任意场景下静止停留在非 0 偏移超过 180ms 则自动触发回弹
    LaunchedEffect(targetEdge, overScrollState) {
        snapshotFlow { readCurrentBounceOffset() }.collectLatest { value ->
            latestOnBounceOffsetChanged?.invoke(value)
            if (abs(value) > 0.5f) {
                delay(180L)
                if (abs(readCurrentBounceOffset()) > 0.5f) {
                    wheelDispatcher.dispatchPostFling(Velocity.Zero, Velocity.Zero)
                    latestScrollBehavior?.nestedScrollConnection?.onPostFling(Velocity.Zero, Velocity.Zero)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            settleJob?.cancel()
            latestOnBounceOffsetChanged?.invoke(0f)
        }
    }

    return this
        // 显式开启 NexioUI 原生 OverscrollNode 并绑定目标 ScrollEdgeState：
        // - 主页/二级页同步驱动 scrollBehavior.edge 与 LocalOverScrollState
        // - 底部弹窗同步驱动 LocalScrollEdgeState -> LocalSheetTopBarMaterial（按钮玻璃/阴影）与 contentBackdrop 重录
        .overScrollVertical(
            edge = targetEdge,
            nestedScrollToParent = false,
            isEnabled = { true },
        )
        .nestedScroll(settleWatchConnection, wheelDispatcher)
        // 处于回弹偏移中且反向滚动时，先在 Initial 阶段交由原生 OverscrollNode 平滑收回偏移
        .pointerInput(wheelStepPx, targetEdge) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Scroll) continue
                    val currentOffset = readCurrentBounceOffset()
                    if (abs(currentOffset) <= 0.5f) continue

                    var deltaX = 0f
                    var deltaY = 0f
                    event.changes.forEach {
                        deltaX += it.scrollDelta.x
                        deltaY += it.scrollDelta.y
                    }
                    if (abs(deltaY) < 0.001f || abs(deltaX) > abs(deltaY)) continue

                    val wheelPx = -deltaY * wheelStepPx
                    val opposing = (currentOffset > 0f && wheelPx < 0f) ||
                        (currentOffset < 0f && wheelPx > 0f)
                    if (!opposing) continue

                    settleJob?.cancel()
                    val pre = wheelDispatcher.dispatchPreScroll(
                        available = Offset(0f, wheelPx),
                        source = NestedScrollSource.UserInput,
                    )
                    if (abs(pre.y) > 0.5f) {
                        event.changes.forEach { it.consume() }
                        if (abs(readCurrentBounceOffset()) > 0.5f) {
                            scheduleSettle()
                        }
                    }
                }
            }
        }
        // 在 Final 阶段承接子列表因触顶/触底或短内容页丢弃的滚轮事件
        .pointerInput(wheelStepPx, targetEdge) {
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
                        val pre = wheelDispatcher.dispatchPreScroll(
                            available = Offset(0f, remainingY),
                            source = NestedScrollSource.UserInput,
                        )
                        val left = Offset(0f, remainingY) - pre
                        if (abs(left.y) > 0.5f) {
                            wheelDispatcher.dispatchPostScroll(
                                consumed = pre,
                                available = left,
                                source = NestedScrollSource.UserInput,
                            )
                        }
                    }

                    event.changes.forEach { it.consume() }
                    scheduleSettle()
                }
            }
        }
}
