package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.haooz.nexioui.motion.TransitionLayerSnapshot
import com.haooz.nexioui.motion.morphSourceExclusion
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.servicehub.data.PixelRect
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutEngine
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_add_card
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_reset
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_empty_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_empty_title
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import com.haooz.softglass.shape.ContinuousCapsule

private const val EDIT_HOLD_TO_DRAG_MS = 135L
private const val DRAG_REORDER_COOLDOWN_MS = 85L
private const val JIGGLE_CYCLE_MS = 280
private val GRID_GAP_DP = 10.dp
private val CARD_CORNER_DP = 18.dp

private data class ExitingCardEntry(
    val token: Long,
    val item: ServiceLayoutItem,
    val rect: PixelRect,
)

@Composable
internal fun ServiceBentoGrid(
    items: List<ServiceLayoutItem>,
    columns: Int,
    isEditMode: Boolean,
    pauseAnimations: Boolean = false,
    selectedEditItemId: String?,
    scrollState: ScrollState,
    viewportHeightPx: Float,
    lastAddedCardEvent: Pair<String, Long>?,
    onConsumeAddedCardEvent: () -> Unit,
    onEnterEditMode: () -> Unit,
    onSelectEditItem: (String?) -> Unit,
    onCardClick: (ServiceLayoutItem) -> Unit,
    onCardClickWithBounds: ((ServiceLayoutItem, Rect, TransitionLayerSnapshot?) -> Unit)? = null,
    onSectionRenameRequest: (ServiceLayoutItem) -> Unit,
    onOrderChange: (List<ServiceLayoutItem>) -> Unit,
    onResizeItem: (id: String, span: ServiceCardSpan) -> Unit,
    onRemoveItem: (ServiceLayoutItem) -> Unit,
    cardContent: @Composable (item: ServiceLayoutItem, isEditMode: Boolean, isDragging: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val viewConfig = LocalViewConfiguration.current
    val scope = rememberCoroutineScope()
    val cardBoundsById = remember { mutableMapOf<String, Rect>() }
    val cardLayersById = remember { mutableMapOf<String, GraphicsLayer>() }

    val gapPx = with(density) { GRID_GAP_DP.toPx() }
    val dividerHeightTargetPx = with(density) { (if (isEditMode) 44.dp else 32.dp).toPx() }
    val dividerRowHeightPx by animateFloatAsState(
        targetValue = dividerHeightTargetPx,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
        label = "dividerRowHeight",
    )

    // 全网格共享唯一一个抖动相位时钟，弹窗覆盖时自动暂停以彻底释放后台毛玻璃重绘开销
    val idlePhaseState = remember { mutableFloatStateOf(0f) }
    val sharedJigglePhaseState: State<Float> = if (isEditMode && !pauseAnimations) {
        val transition = rememberInfiniteTransition(label = "bentoSharedJiggle")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = JIGGLE_CYCLE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "bentoSharedJigglePhase",
        )
    } else {
        idlePhaseState
    }

    // 拖拽态（偏移量存于 State，在 offset lambda 中延迟读取避免重组卡片子树）
    var liveItems by remember { mutableStateOf(items) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    val dragVisualOffsetState = remember { mutableStateOf(Offset.Zero) }
    var dragPointerInGridY by remember { mutableFloatStateOf(0f) }
    var lastReorderAtMs by remember { mutableLongStateOf(0L) }

    // 缩放手柄态
    var resizingId by remember { mutableStateOf<String?>(null) }
    var resizeOriginRect by remember { mutableStateOf<PixelRect?>(null) }
    var resizeAccumulatedDelta by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(items, draggingId) {
        if (draggingId == null) {
            liveItems = items
        }
    }

    // 非 Snapshot 普通 Map 记录历史槽位，避免 SideEffect 反复触发快照订阅
    var initialCompositionDone by remember { mutableStateOf(false) }
    val seenIds = remember { HashSet<String>() }
    val lastKnownItems = remember { HashMap<String, ServiceLayoutItem>() }
    val lastKnownRects = remember { HashMap<String, PixelRect>() }
    val exitingEntries = remember { mutableStateListOf<ExitingCardEntry>() }
    var exitTokenCounter by remember { mutableLongStateOf(0L) }

    val latestItems by rememberUpdatedState(liveItems)
    val latestIsEditMode by rememberUpdatedState(isEditMode)
    val latestSelectedId by rememberUpdatedState(selectedEditItemId)
    val latestOnOrderChange by rememberUpdatedState(onOrderChange)
    val latestOnResizeItem by rememberUpdatedState(onResizeItem)

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
    ) {
        val availableWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val safeCols = columns.coerceAtLeast(2)
        val cellSizePx = ((availableWidthPx - gapPx * (safeCols - 1)) / safeCols).coerceAtLeast(48f)

        val placement = remember(liveItems, safeCols) {
            ServiceLayoutEngine.place(liveItems, safeCols)
        }
        val pixelLayout = remember(placement, cellSizePx, dividerRowHeightPx, gapPx) {
            ServiceLayoutEngine.toPixelLayout(
                placement = placement,
                cellSizePx = cellSizePx,
                dividerRowHeightPx = dividerRowHeightPx,
                gapPx = gapPx,
            )
        }
        val latestPixelLayout by rememberUpdatedState(pixelLayout)

        // 检测被删除的卡片 -> 投入 exitingEntries 播放 210ms 缩隐退场动画
        LaunchedEffect(liveItems) {
            val currentIds = liveItems.mapTo(HashSet(liveItems.size)) { it.id }
            if (initialCompositionDone) {
                val removedIds = lastKnownItems.keys.filter { it !in currentIds }
                if (removedIds.size in 1..3) {
                    removedIds.forEach { removedId ->
                        val removedItem = lastKnownItems[removedId]
                        val removedRect = lastKnownRects[removedId]
                        if (removedItem != null && removedRect != null) {
                            exitTokenCounter += 1L
                            exitingEntries.add(
                                ExitingCardEntry(
                                    token = exitTokenCounter,
                                    item = removedItem,
                                    rect = removedRect,
                                ),
                            )
                        }
                    }
                }
            }
            lastKnownItems.keys.retainAll(currentIds)
            seenIds.retainAll(currentIds)
            liveItems.forEach { item ->
                lastKnownItems[item.id] = item
                seenIds.add(item.id)
            }
            initialCompositionDone = true
        }

        SideEffect {
            pixelLayout.rectsById.forEach { (id, rect) ->
                lastKnownRects[id] = rect
            }
        }

        // 添加新卡片后，自动平滑滚动到新卡片落点
        LaunchedEffect(lastAddedCardEvent, pixelLayout) {
            val addedId = lastAddedCardEvent?.first ?: return@LaunchedEffect
            val rect = pixelLayout.rectsById[addedId] ?: return@LaunchedEffect
            val targetScroll = (rect.top - cellSizePx * 0.6f).roundToInt().coerceAtLeast(0)
            scrollState.animateScrollTo(targetScroll)
            onConsumeAddedCardEvent()
        }

        // 拖拽靠近屏幕上下边缘时自动平滑滚动
        val edgeThresholdPx = with(density) { 86.dp.toPx() }
        val maxScrollSpeedPxPerSec = with(density) { 540.dp.toPx() }
        LaunchedEffect(draggingId, viewportHeightPx) {
            val activeId = draggingId ?: return@LaunchedEffect
            if (viewportHeightPx <= 0f) return@LaunchedEffect
            var prevNanos = 0L
            while (draggingId == activeId) {
                withFrameNanos { frameNanos ->
                    if (prevNanos == 0L) {
                        prevNanos = frameNanos
                        return@withFrameNanos
                    }
                    val dtSec = ((frameNanos - prevNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    prevNanos = frameNanos

                    val fingerViewportY = dragPointerInGridY - scrollState.value
                    val scrollDelta = when {
                        fingerViewportY < edgeThresholdPx && scrollState.value > 0 -> {
                            val ratio = ((edgeThresholdPx - fingerViewportY) / edgeThresholdPx).coerceIn(0f, 1f)
                            -maxScrollSpeedPxPerSec * ratio * dtSec
                        }
                        fingerViewportY > viewportHeightPx - edgeThresholdPx && scrollState.value < scrollState.maxValue -> {
                            val ratio = ((fingerViewportY - (viewportHeightPx - edgeThresholdPx)) / edgeThresholdPx)
                                .coerceIn(0f, 1f)
                            maxScrollSpeedPxPerSec * ratio * dtSec
                        }
                        else -> 0f
                    }
                    if (abs(scrollDelta) > 0.25f) {
                        scope.launch {
                            val consumed = scrollState.scrollBy(scrollDelta)
                            if (abs(consumed) > 0.01f) {
                                val nextOffset = dragVisualOffsetState.value.copy(
                                    y = dragVisualOffsetState.value.y + consumed,
                                )
                                dragVisualOffsetState.value = nextOffset
                                dragPointerInGridY += consumed
                                val rect = latestPixelLayout.rectsById[activeId]
                                if (rect != null) {
                                    val centerX = nextOffset.x + rect.width * 0.5f
                                    val centerY = nextOffset.y + rect.height * 0.5f
                                    val now = currentTimeMillis()
                                    if (now - lastReorderAtMs >= DRAG_REORDER_COOLDOWN_MS) {
                                        val curList = latestItems
                                        val curIdx = curList.indexOfFirst { it.id == activeId }
                                        val targetIdx = ServiceLayoutEngine.resolveDragTargetIndex(
                                            items = curList,
                                            draggedId = activeId,
                                            dragCenterX = centerX,
                                            dragCenterY = centerY,
                                            columns = safeCols,
                                            cellSizePx = cellSizePx,
                                            dividerRowHeightPx = dividerRowHeightPx,
                                            gapPx = gapPx,
                                        )
                                        if (curIdx >= 0 && targetIdx >= 0 && targetIdx != curIdx) {
                                            lastReorderAtMs = now
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            liveItems = ServiceLayoutEngine.moveItem(curList, curIdx, targetIdx)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val animatedTotalHeightPx by animateFloatAsState(
            targetValue = pixelLayout.totalHeightPx.coerceAtLeast(0f),
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
            label = "bentoTotalHeight",
        )
        val totalHeightDp = with(density) { animatedTotalHeightPx.toDp() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeightDp + if (isEditMode) 48.dp else 0.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = isEditMode && selectedEditItemId != null,
                ) {
                    onSelectEditItem(null)
                },
        ) {
            // 1. 正在退场的删除卡片（平滑缩隐，同时邻居弹簧补位）
            exitingEntries.forEach { entry ->
                key("exiting_${entry.token}") {
                    ExitingBentoCardLayer(
                        entry = entry,
                        onFinished = { exitingEntries.removeAll { it.token == entry.token } },
                    ) {
                        cardContent(entry.item, isEditMode, false)
                    }
                }
            }

            // 2. 拖拽或缩放目标占位槽（Ghost Slot）
            val activeSlotId = draggingId ?: resizingId
            if (activeSlotId != null) {
                val slotRect = pixelLayout.rectsById[activeSlotId]
                if (slotRect != null) {
                    GhostSlotBox(
                        targetRect = slotRect,
                        isSectionHeader = liveItems.firstOrNull { it.id == activeSlotId }?.type?.isSectionHeader == true,
                    )
                }
            }

            // 3. 活跃卡片层
            liveItems.forEach { item ->
                val targetRect = pixelLayout.rectsById[item.id] ?: return@forEach
                key(item.id) {
                    val isDraggingThis = draggingId == item.id
                    val isResizingThis = resizingId == item.id
                    val isSelectedThis = isEditMode && selectedEditItemId == item.id
                    val isNewlyAdded = initialCompositionDone && item.id !in seenIds

                    BentoGridItemContainer(
                        item = item,
                        targetRect = targetRect,
                        isEditMode = isEditMode,
                        isDragging = isDraggingThis,
                        isResizing = isResizingThis,
                        isSelected = isSelectedThis,
                        isNewlyAdded = isNewlyAdded,
                        jigglePhaseState = sharedJigglePhaseState,
                        dragVisualOffsetState = dragVisualOffsetState,
                        resizeLiveSize = if (isResizingThis && resizeOriginRect != null) {
                            computeClampedResizeSize(
                                item = item,
                                originRect = resizeOriginRect!!,
                                delta = resizeAccumulatedDelta,
                                columns = safeCols,
                                cellSizePx = cellSizePx,
                                gapPx = gapPx,
                            )
                        } else {
                            null
                        },
                        longPressTimeoutMs = viewConfig.longPressTimeoutMillis,
                        touchSlop = viewConfig.touchSlop,
                        onPressClick = {
                            if (latestIsEditMode) {
                                if (item.type.isSectionHeader) {
                                    onSelectEditItem(null)
                                    onSectionRenameRequest(item)
                                } else if (item.type.isResizable) {
                                    onSelectEditItem(if (latestSelectedId == item.id) null else item.id)
                                } else {
                                    onSelectEditItem(null)
                                }
                            } else {
                                val bounds = cardBoundsById[item.id]
                                if (bounds != null && onCardClickWithBounds != null) {
                                    val snapshot = cardLayersById[item.id]?.let { TransitionLayerSnapshot(layer = it) }
                                    onCardClickWithBounds(item, bounds, snapshot)
                                } else {
                                    onCardClick(item)
                                }
                            }
                        },
                        onDragStart = { startPointerLocalY ->
                            val currentRect = latestPixelLayout.rectsById[item.id] ?: targetRect
                            if (!latestIsEditMode) {
                                onEnterEditMode()
                            }
                            onSelectEditItem(null)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggingId = item.id
                            dragVisualOffsetState.value = Offset(currentRect.left, currentRect.top)
                            dragPointerInGridY = currentRect.top + startPointerLocalY
                        },
                        onDragDelta = { delta ->
                            if (draggingId != item.id) return@BentoGridItemContainer
                            val nextOffset = dragVisualOffsetState.value + delta
                            dragVisualOffsetState.value = nextOffset
                            dragPointerInGridY += delta.y
                            val currentRect = latestPixelLayout.rectsById[item.id] ?: targetRect
                            val centerX = nextOffset.x + currentRect.width * 0.5f
                            val centerY = nextOffset.y + currentRect.height * 0.5f
                            val now = currentTimeMillis()
                            if (now - lastReorderAtMs >= DRAG_REORDER_COOLDOWN_MS) {
                                val curList = latestItems
                                val curIdx = curList.indexOfFirst { it.id == item.id }
                                val targetIdx = ServiceLayoutEngine.resolveDragTargetIndex(
                                    items = curList,
                                    draggedId = item.id,
                                    dragCenterX = centerX,
                                    dragCenterY = centerY,
                                    columns = safeCols,
                                    cellSizePx = cellSizePx,
                                    dividerRowHeightPx = dividerRowHeightPx,
                                    gapPx = gapPx,
                                )
                                if (curIdx >= 0 && targetIdx >= 0 && targetIdx != curIdx) {
                                    lastReorderAtMs = now
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    liveItems = ServiceLayoutEngine.moveItem(curList, curIdx, targetIdx)
                                }
                            }
                        },
                        onDragEnd = {
                            if (draggingId == item.id) {
                                val committed = latestItems
                                draggingId = null
                                latestOnOrderChange(committed)
                            }
                        },
                        onResizeStart = {
                            val currentRect = latestPixelLayout.rectsById[item.id] ?: targetRect
                            onSelectEditItem(null)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            resizingId = item.id
                            resizeOriginRect = currentRect
                            resizeAccumulatedDelta = Offset.Zero
                        },
                        onResizeDelta = { delta ->
                            if (resizingId != item.id) return@BentoGridItemContainer
                            val origin = resizeOriginRect ?: return@BentoGridItemContainer
                            resizeAccumulatedDelta += delta
                            val targetW = origin.width + resizeAccumulatedDelta.x
                            val targetH = origin.height + resizeAccumulatedDelta.y
                            val snapped = ServiceLayoutEngine.snapSpanForTargetSize(
                                supportedSpans = item.type.supportedSpans,
                                targetWidthPx = targetW,
                                targetHeightPx = targetH,
                                columns = safeCols,
                                cellSizePx = cellSizePx,
                                gapPx = gapPx,
                            )
                            val latestItem = latestItems.firstOrNull { it.id == item.id }
                            if (latestItem != null && latestItem.normalizedSpan != snapped) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                liveItems = latestItems.map {
                                    if (it.id == item.id) it.copy(span = snapped) else it
                                }
                                latestOnResizeItem(item.id, snapped)
                            }
                        },
                        onResizeEnd = {
                            if (resizingId == item.id) {
                                resizingId = null
                                resizeOriginRect = null
                                resizeAccumulatedDelta = Offset.Zero
                            }
                        },
                        onRemoveClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onSelectEditItem(null)
                            onRemoveItem(item)
                        },
                        onBoundsChanged = { rect -> cardBoundsById[item.id] = rect },
                        onLayerReady = { layer -> cardLayersById[item.id] = layer },
                    ) {
                        cardContent(item, isEditMode, isDraggingThis)
                    }
                }
            }

            // 4. 编辑态单点卡片弹出的悬浮比例切换胶囊
            val selectedItem = if (isEditMode && draggingId == null && resizingId == null) {
                liveItems.firstOrNull { it.id == selectedEditItemId && it.type.isResizable }
            } else {
                null
            }
            val selectedRect = selectedItem?.let { pixelLayout.rectsById[it.id] }
            AnimatedVisibility(
                visible = selectedItem != null && selectedRect != null,
                enter = fadeIn(tween(150)) + scaleIn(
                    initialScale = 0.88f,
                    animationSpec = spring(dampingRatio = 0.75f, stiffness = 500f),
                ),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(40f),
            ) {
                if (selectedItem != null && selectedRect != null) {
                    val barHeightPx = with(density) { 42.dp.toPx() }
                    val marginPx = with(density) { 8.dp.toPx() }
                    val placeAbove = selectedRect.top >= barHeightPx + marginPx
                    val barTopPx = if (placeAbove) {
                        selectedRect.top - barHeightPx - marginPx
                    } else {
                        selectedRect.bottom + marginPx
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, barTopPx.roundToInt()) },
                        contentAlignment = Alignment.Center,
                    ) {
                        SpanPickerCapsule(
                            supportedSpans = selectedItem.type.supportedSpans,
                            activeSpan = selectedItem.normalizedSpan,
                            onSelectSpan = { chosen ->
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onResizeItem(selectedItem.id, chosen)
                                onSelectEditItem(null)
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun computeClampedResizeSize(
    item: ServiceLayoutItem,
    originRect: PixelRect,
    delta: Offset,
    columns: Int,
    cellSizePx: Float,
    gapPx: Float,
): Size {
    val spans = item.type.supportedSpans
    val minCols = spans.minOf { min(it.cols, columns) }
    val maxCols = spans.maxOf { min(it.cols, columns) }
    val minRows = spans.minOf { it.rows }
    val maxRows = spans.maxOf { it.rows }

    val minW = minCols * cellSizePx + (minCols - 1) * gapPx - cellSizePx * 0.12f
    val maxW = maxCols * cellSizePx + (maxCols - 1) * gapPx + cellSizePx * 0.14f
    val minH = minRows * cellSizePx + (minRows - 1) * gapPx - cellSizePx * 0.12f
    val maxH = maxRows * cellSizePx + (maxRows - 1) * gapPx + cellSizePx * 0.14f

    return Size(
        width = (originRect.width + delta.x).coerceIn(minW.coerceAtLeast(48f), maxW),
        height = (originRect.height + delta.y).coerceIn(minH.coerceAtLeast(48f), maxH),
    )
}

@Composable
private fun GhostSlotBox(
    targetRect: PixelRect,
    isSectionHeader: Boolean,
) {
    val density = LocalDensity.current
    val animOffset = remember { Animatable(Offset(targetRect.left, targetRect.top), Offset.VectorConverter) }
    val animSize = remember { Animatable(Size(targetRect.width, targetRect.height), Size.VectorConverter) }

    LaunchedEffect(targetRect) {
        launch {
            animOffset.animateTo(
                Offset(targetRect.left, targetRect.top),
                spring(dampingRatio = 0.84f, stiffness = 420f),
            )
        }
        launch {
            animSize.animateTo(
                Size(targetRect.width, targetRect.height),
                spring(dampingRatio = 0.84f, stiffness = 420f),
            )
        }
    }

    val accent = NexioTheme.colorScheme.primary
    val cornerRadiusPx = with(density) { (if (isSectionHeader) 12.dp else CARD_CORNER_DP).toPx() }
    val strokePx = with(density) { 1.5.dp.toPx() }
    val dashOn = with(density) { 6.dp.toPx() }
    val dashOff = with(density) { 5.dp.toPx() }

    Canvas(
        modifier = Modifier
            .offset { IntOffset(animOffset.value.x.roundToInt(), animOffset.value.y.roundToInt()) }
            .width(with(density) { animSize.value.width.toDp() })
            .height(with(density) { animSize.value.height.toDp() })
            .zIndex(1f),
    ) {
        drawRoundRect(
            color = accent.copy(alpha = 0.08f),
            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.42f),
            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
            style = Stroke(
                width = strokePx,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
            ),
        )
    }
}

@Composable
private fun ExitingBentoCardLayer(
    entry: ExitingCardEntry,
    onFinished: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(entry.token) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
        )
        onFinished()
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(entry.rect.left.roundToInt(), entry.rect.top.roundToInt()) }
            .width(with(density) { entry.rect.width.toDp() })
            .height(with(density) { entry.rect.height.toDp() })
            .zIndex(0.5f)
            .graphicsLayer {
                val p = progress.value
                val scale = 1f - 0.28f * p
                scaleX = scale
                scaleY = scale
                alpha = (1f - p).coerceIn(0f, 1f)
            },
    ) {
        content()
    }
}

@Composable
private fun BentoGridItemContainer(
    item: ServiceLayoutItem,
    targetRect: PixelRect,
    isEditMode: Boolean,
    isDragging: Boolean,
    isResizing: Boolean,
    isSelected: Boolean,
    isNewlyAdded: Boolean,
    jigglePhaseState: State<Float>,
    dragVisualOffsetState: State<Offset>,
    resizeLiveSize: Size?,
    longPressTimeoutMs: Long,
    touchSlop: Float,
    onPressClick: () -> Unit,
    onDragStart: (startLocalY: Float) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onResizeStart: () -> Unit,
    onResizeDelta: (Offset) -> Unit,
    onResizeEnd: () -> Unit,
    onRemoveClick: () -> Unit,
    onBoundsChanged: (Rect) -> Unit = {},
    onLayerReady: (GraphicsLayer) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val cardSnapshotLayer = rememberGraphicsLayer()
    SideEffect {
        onLayerReady(cardSnapshotLayer)
    }

    val animOffset = remember { Animatable(Offset(targetRect.left, targetRect.top), Offset.VectorConverter) }
    val animSize = remember { Animatable(Size(targetRect.width, targetRect.height), Size.VectorConverter) }
    val enterScale = remember { Animatable(if (isNewlyAdded) 0.74f else 1f) }
    val enterAlpha = remember { Animatable(if (isNewlyAdded) 0f else 1f) }
    var isPressed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (isNewlyAdded) {
            launch {
                enterScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.70f, stiffness = 360f),
                )
            }
            launch {
                enterAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    var wasDragging by remember { mutableStateOf(false) }

    LaunchedEffect(targetRect, isDragging, isResizing) {
        if (wasDragging && !isDragging) {
            animOffset.snapTo(dragVisualOffsetState.value)
        }
        wasDragging = isDragging
        if (!isDragging) {
            launch {
                animOffset.animateTo(
                    targetValue = Offset(targetRect.left, targetRect.top),
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
                )
            }
        }
        if (!isResizing) {
            launch {
                animSize.animateTo(
                    targetValue = Size(targetRect.width, targetRect.height),
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
                )
            }
        }
    }

    LaunchedEffect(isResizing, resizeLiveSize) {
        if (isResizing && resizeLiveSize != null) {
            animSize.snapTo(resizeLiveSize)
        }
    }

    // 所有逐帧动画值仅通过 State 引用在 graphicsLayer 绘制阶段读取，零重组
    val jiggleStrengthState = animateFloatAsState(
        targetValue = if (isEditMode && !isDragging && !isResizing) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "jiggleStrength",
    )
    val interactiveScaleState = animateFloatAsState(
        targetValue = when {
            isDragging -> 1.045f
            isResizing -> 1.02f
            isPressed && !isEditMode -> 0.965f
            isPressed && isEditMode -> 0.98f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "cardInteractiveScale",
    )

    val phaseOffset = remember(item.id) {
        ((abs(item.id.hashCode()) % 360) * (PI / 180.0)).toFloat()
    }
    val jiggleMaxDeg = remember(item.type, item.normalizedSpan) {
        when {
            item.type.isSectionHeader -> 0.30f
            item.normalizedSpan.cols >= 4 -> 0.40f
            item.normalizedSpan.cols == 2 && item.normalizedSpan.rows >= 2 -> 0.78f
            item.normalizedSpan.cols == 2 -> 0.95f
            else -> 1.35f
        }
    }

    val latestIsEditMode by rememberUpdatedState(isEditMode)
    val latestOnPressClick by rememberUpdatedState(onPressClick)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnResizeStart by rememberUpdatedState(onResizeStart)
    val latestOnResizeDelta by rememberUpdatedState(onResizeDelta)
    val latestOnResizeEnd by rememberUpdatedState(onResizeEnd)

    val displaySize = if (isResizing && resizeLiveSize != null) resizeLiveSize else animSize.value
    val widthDp = with(density) { displaySize.width.coerceAtLeast(1f).toDp() }
    val heightDp = with(density) { displaySize.height.coerceAtLeast(1f).toDp() }

    val zIndex = when {
        isDragging -> 25f
        isResizing -> 22f
        isSelected -> 15f
        else -> 2f
    }

    val selectionColor = NexioTheme.colorScheme.primary
    val cardShape = remember(item.type.isSectionHeader) {
        ContinuousRoundedRectangle(if (item.type.isSectionHeader) 12.dp else CARD_CORNER_DP)
    }

    Box(
        modifier = Modifier
            .offset {
                val off = if (isDragging) dragVisualOffsetState.value else animOffset.value
                IntOffset(off.x.roundToInt(), off.y.roundToInt())
            }
            .width(widthDp)
            .height(heightDp)
            .zIndex(zIndex)
            .morphSourceExclusion(item.id)
            .onGloballyPositioned { coords ->
                onBoundsChanged(coords.boundsInRoot())
            }
            .graphicsLayer {
                val totalScale = enterScale.value * interactiveScaleState.value
                scaleX = totalScale
                scaleY = totalScale
                alpha = enterAlpha.value * (if (isDragging) 0.94f else 1f)
                val strength = jiggleStrengthState.value
                rotationZ = if (strength > 0.001f) {
                    sin((jigglePhaseState.value + phaseOffset).toDouble()).toFloat() * jiggleMaxDeg * strength
                } else {
                    0f
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    cardSnapshotLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(cardSnapshotLayer)
                }
                .then(
                    if (isDragging) {
                        Modifier.shadow(
                            elevation = 16.dp,
                            shape = cardShape,
                            ambientColor = Color.Black.copy(alpha = 0.22f),
                            spotColor = Color.Black.copy(alpha = 0.22f),
                        )
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (isSelected || isResizing) {
                        Modifier.border(
                            width = 2.dp,
                            color = selectionColor.copy(alpha = 0.85f),
                            shape = cardShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .pointerInput(item.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        val downPos = down.position
                        val holdMs = if (latestIsEditMode) EDIT_HOLD_TO_DRAG_MS else longPressTimeoutMs
                        var movedBeyondSlop = false
                        var releasedBeforeHold = false

                        val holdResult = withTimeoutOrNull(holdMs) {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) {
                                    movedBeyondSlop = true
                                    break
                                }
                                if (change.changedToUpIgnoreConsumed()) {
                                    releasedBeforeHold = true
                                    break
                                }
                                val dist = (change.position - downPos).getDistance()
                                if (dist > touchSlop) {
                                    movedBeyondSlop = true
                                    break
                                }
                            }
                        }

                        if (releasedBeforeHold) {
                            isPressed = false
                            latestOnPressClick()
                            return@awaitEachGesture
                        }

                        if (movedBeyondSlop || holdResult != null) {
                            isPressed = false
                            return@awaitEachGesture
                        }

                        // 超时且未移动 -> 起飞拖拽
                        latestOnDragStart(downPos.y)
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                    change.consume()
                                    break
                                }
                                val delta = change.positionChange()
                                if (delta != Offset.Zero) {
                                    change.consume()
                                    latestOnDragDelta(delta)
                                }
                            }
                        } finally {
                            isPressed = false
                            latestOnDragEnd()
                        }
                    }
                },
        ) {
            content()
        }

        // 编辑态左上角删除「−」徽标
        AnimatedVisibility(
            visible = isEditMode && !isDragging && !isResizing,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.55f),
            exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.55f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-6).dp, y = (-6).dp)
                .zIndex(5f),
        ) {
            DeleteBadgeButton(onClick = onRemoveClick)
        }

        // 编辑态右下角圆弧缩放拖柄
        AnimatedVisibility(
            visible = isEditMode && item.type.isResizable && !isDragging,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.7f),
            exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.7f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .zIndex(5f),
        ) {
            CornerArcResizeHandle(
                active = isResizing,
                onResizeStart = { latestOnResizeStart() },
                onResizeDelta = { latestOnResizeDelta(it) },
                onResizeEnd = { latestOnResizeEnd() },
            )
        }
    }
}

@Composable
private fun DeleteBadgeButton(
    onClick: () -> Unit,
) {
    val bgColor = NexioTheme.colorScheme.onSurface.copy(alpha = 0.78f)
    val iconColor = NexioTheme.colorScheme.surface
    Box(
        modifier = Modifier
            .size(28.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .shadow(3.dp, ContinuousCapsule)
                .clip(ContinuousCapsule)
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(2.dp)
                    .clip(ContinuousCapsule)
                    .background(iconColor),
            )
        }
    }
}

@Composable
private fun CornerArcResizeHandle(
    active: Boolean,
    onResizeStart: () -> Unit,
    onResizeDelta: (Offset) -> Unit,
    onResizeEnd: () -> Unit,
) {
    val activeColor = NexioTheme.colorScheme.primary
    val idleColor = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f)
    val strokeColor = if (active) activeColor else idleColor
    val latestStart by rememberUpdatedState(onResizeStart)
    val latestDelta by rememberUpdatedState(onResizeDelta)
    val latestEnd by rememberUpdatedState(onResizeEnd)

    Box(
        modifier = Modifier
            .size(36.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { latestStart() },
                    onDragEnd = { latestEnd() },
                    onDragCancel = { latestEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestDelta(dragAmount)
                    },
                )
            },
        contentAlignment = Alignment.BottomEnd,
    ) {
        Canvas(
            modifier = Modifier
                .size(22.dp)
                .padding(end = 5.dp, bottom = 5.dp),
        ) {
            val strokeWidth = (if (active) 3.6.dp else 2.8.dp).toPx()
            drawArc(
                color = strokeColor,
                startAngle = 8f,
                sweepAngle = 74f,
                useCenter = false,
                topLeft = Offset(-size.width * 0.45f, -size.height * 0.45f),
                size = Size(size.width * 1.45f, size.height * 1.45f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun SpanPickerCapsule(
    supportedSpans: List<ServiceCardSpan>,
    activeSpan: ServiceCardSpan,
    onSelectSpan: (ServiceCardSpan) -> Unit,
) {
    val surface = NexioTheme.colorScheme.surfaceContainerHigh
    val outline = NexioTheme.colorScheme.outline.copy(alpha = 0.25f)
    val primary = NexioTheme.colorScheme.primary
    val onPrimary = NexioTheme.colorScheme.onPrimary
    val onSurface = NexioTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .shadow(10.dp, ContinuousCapsule)
            .clip(ContinuousCapsule)
            .background(surface)
            .border(0.75.dp, outline, ContinuousCapsule)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        supportedSpans.forEach { span ->
            val selected = span == activeSpan
            Box(
                modifier = Modifier
                    .clip(ContinuousCapsule)
                    .background(if (selected) primary else Color.Transparent)
                    .clickable { onSelectSpan(span) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = span.label,
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) onPrimary else onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 网格空画布占位引导（当用户删空全部卡片时显示）。
 */
@Composable
internal fun ServiceBentoEmptyCanvas(
    onOpenPicker: () -> Unit,
    onResetDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { ContinuousRoundedRectangle(CARD_CORNER_DP) }
    val surface = NexioTheme.colorScheme.surfaceContainer
    val primary = NexioTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surface)
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = stringResource(Res.string.service_bento_empty_title),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurface,
            )
            NexioText(
                text = stringResource(Res.string.service_bento_empty_subtitle),
                fontSize = 12.5.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(primary)
                        .clickable(onClick = onOpenPicker)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.service_bento_action_add_card),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onPrimary,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(NexioTheme.colorScheme.secondaryContainer)
                        .clickable(onClick = onResetDefault)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.service_bento_action_reset),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
