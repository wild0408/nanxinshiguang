package com.wild0408.nanxinshiguang.feature.campusmap.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCanvasBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.ArrowUpwardIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 地图非模态底部面板：刻意保留「无背景压暗、外部地图可继续拖动缩放」的非模态交互语义，
 * 视觉材质、边缘高光、顶栏渐隐、按钮滚动浮现与拖拽把手完全对齐官方 BlurBottomSheet。
 */
@Composable
internal fun MapNonModalSheetContainer(
    mode: MapSheetMode,
    expanded: Boolean,
    halfHeight: Dp,
    fullHeight: Dp,
    showBackToTools: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onHeaderCloseOrBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (MapSheetMode) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val halfHeightPx = with(density) { halfHeight.toPx() }
    val fullHeightPx = with(density) { fullHeight.toPx() }
    val minDragHeightPx = with(density) { 180.dp.toPx() }
    val maxDragHeightPx = fullHeightPx + with(density) { 24.dp.toPx() }
    val velocityThresholdPx = with(density) { 800.dp.toPx() }
    val dragThresholdPx = with(density) { 90.dp.toPx() }

    val sheetVisible = mode != MapSheetMode.NONE
    val sheetHeightAnim = remember { Animatable(halfHeightPx) }
    var isDraggingSheet by remember { mutableStateOf(false) }

    // 首次打开或模式恢复时对齐目标高度；展开态切换时以弹簧动画过渡（拖拽过程不干扰跟手）。
    LaunchedEffect(sheetVisible) {
        if (sheetVisible) {
            sheetHeightAnim.snapTo(if (expanded) fullHeightPx else halfHeightPx)
        }
    }
    LaunchedEffect(expanded, halfHeightPx, fullHeightPx) {
        if (sheetVisible && !isDraggingSheet) {
            val targetPx = if (expanded) fullHeightPx else halfHeightPx
            sheetHeightAnim.animateTo(
                targetValue = targetPx,
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val sheetShape = remember {
        ContinuousRoundedRectangle(
            topStart = MAP_SHEET_CORNER_RADIUS,
            topEnd = MAP_SHEET_CORNER_RADIUS,
            bottomStart = 0.dp,
            bottomEnd = 0.dp,
        )
    }

    // 与官方 BlurBottomSheet 一致的底色口径：
    // 莫奈取色用 surfaceContainer；非莫奈暗色 #1E1E1E / 亮色 #F2F2F2。
    val isDarkSheet = NexioTheme.isDark
    val sheetBgColor = if (NexioTheme.isDynamicColor) {
        NexioTheme.colorScheme.surfaceContainer
    } else if (isDarkSheet) {
        Color(0xFF1E1E1E)
    } else {
        Color(0xFFF2F2F2)
    }

    // 顶栏材质随内容滚动显隐（官方同款：静止透明无框，滚动时平滑浮现玻璃与顶部遮罩）。
    val sheetScrollState = remember { MapSheetScrollState() }
    LaunchedEffect(mode) {
        sheetScrollState.reset()
    }
    val showTopBarMaterial by remember(sheetScrollState) {
        derivedStateOf { sheetScrollState.showTopBarMaterial }
    }
    val shadowAlpha = remember { Animatable(0f) }
    val backdropAlpha = remember { Animatable(0f) }
    LaunchedEffect(showTopBarMaterial) {
        val target = if (showTopBarMaterial) 1f else 0f
        val spec: AnimationSpec<Float> = if (showTopBarMaterial) {
            spring(dampingRatio = 1f, stiffness = 110f)
        } else {
            spring(dampingRatio = 1f, stiffness = 250f)
        }
        launch { shadowAlpha.animateTo(target, spec) }
        launch { backdropAlpha.animateTo(target, spec) }
    }

    // 内容采样层：录制时先铺弹窗底色，保证内部玻璃组件的底边与外壳颜色连续（官方同款做法）。
    val sheetContentBackdrop = rememberLayerBackdrop(
        onDraw = remember(sheetBgColor) {
            {
                drawRect(sheetBgColor)
                drawContent()
            }
        },
    )
    // 进入动画早期挂载采样层（官方 80ms 延迟），避开首帧未录制即采样。
    val materialNone = NexioMaterial.isNone()
    var sheetBackdropMounted by remember { mutableStateOf(false) }
    LaunchedEffect(sheetVisible, isDarkSheet, materialNone) {
        if (sheetVisible && !materialNone) {
            delay(80)
            sheetBackdropMounted = true
        } else {
            sheetBackdropMounted = false
        }
    }
    val placeholderOnDraw: DrawScope.() -> Unit = remember(sheetBgColor) {
        {
            drawRect(
                color = sheetBgColor,
                topLeft = Offset(-size.width, -size.height),
                size = Size(size.width * 3f, size.height * 3f),
            )
        }
    }
    val sheetPlaceholderBackdrop = rememberCanvasBackdrop(placeholderOnDraw)
    val headerBackdrop = if (sheetBackdropMounted) sheetContentBackdrop else sheetPlaceholderBackdrop

    val latestExpanded by rememberUpdatedState(expanded)
    val latestOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val latestOnHeaderCloseOrBack by rememberUpdatedState(onHeaderCloseOrBack)

    val draggableState = rememberDraggableState { deltaY ->
        val next = (sheetHeightAnim.value - deltaY).coerceIn(minDragHeightPx, maxDragHeightPx)
        scope.launch { sheetHeightAnim.snapTo(next) }
    }

    AnimatedVisibility(
        visible = sheetVisible,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(480, easing = MapSheetEnterEasing),
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(320, easing = MapSheetExitEasing),
        ),
    ) {
        val softShadowAmbient = Color.Black.copy(alpha = if (isDarkSheet) 0.35f else 0.12f)
        val softShadowSpot = Color.Black.copy(alpha = if (isDarkSheet) 0.45f else 0.16f)

        Box(
            modifier = Modifier
                .then(
                    if (screenWidthDp >= 600) {
                        Modifier.widthIn(max = MAP_SHEET_TABLET_MAX_WIDTH).fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth()
                    },
                )
                .layout { measurable, constraints ->
                    val targetH = sheetHeightAnim.value.roundToInt().coerceIn(0, constraints.maxHeight)
                    val placeable = measurable.measure(
                        constraints.copy(minHeight = targetH, maxHeight = targetH),
                    )
                    layout(placeable.width, placeable.height) {
                        placeable.place(0, 0)
                    }
                }
                .shadow(
                    elevation = 10.dp,
                    shape = sheetShape,
                    ambientColor = softShadowAmbient,
                    spotColor = softShadowSpot,
                )
                .clip(sheetShape)
                .background(sheetBgColor)
                .mapSheetRimHighlight(
                    isDark = isDarkSheet,
                    cornerRadius = MAP_SHEET_CORNER_RADIUS,
                    fallbackShape = sheetShape,
                )
                .pointerInput(Unit) {
                    // 消费弹窗空白处点击，防止穿透到底层地图 Canvas 误触。
                    detectTapGestures(onTap = {})
                },
        ) {
            // 1. 内容区域：nestedScroll → 顶部 DstOut 消隐 → layerBackdrop 录制。
            // 标题栏与底色渐变层必须是它的兄弟节点，绝不能放进其内部以免形成 RenderThread 采样自环。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(sheetScrollState.nestedScrollConnection)
                    .mapSheetTopOpacityMask(84.dp) { shadowAlpha.value }
                    .then(
                        if (materialNone || !sheetBackdropMounted) Modifier
                        else Modifier.layerBackdrop(sheetContentBackdrop),
                    ),
            ) {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "map_sheet_content",
                ) { targetMode ->
                    content(targetMode)
                }
            }

            // 2. 官方同款：与标题栏等高（76.dp）的 5 段底色渐隐层
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MAP_SHEET_HEADER_HEIGHT)
                    .align(Alignment.TopCenter)
                    .zIndex(1f)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to sheetBgColor,
                                0.2f to sheetBgColor.copy(alpha = 0.95f),
                                0.5f to sheetBgColor.copy(alpha = 0.8f),
                                0.8f to sheetBgColor.copy(alpha = 0.45f),
                                1.0f to sheetBgColor.copy(alpha = 0f),
                            ),
                        ),
                    ),
            )

            // 3. 独立 76.dp 标题栏（内含贴顶居中的 22.dp 拖拽把手）：
            // 把手作为子节点，确保手指直接拖把手或拖标题栏空白都能冒泡给 draggable 跟手拖动。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MAP_SHEET_HEADER_HEIGHT)
                    .align(Alignment.TopCenter)
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = draggableState,
                        onDragStarted = {
                            isDraggingSheet = true
                            scope.launch { sheetHeightAnim.stop() }
                        },
                        onDragStopped = { velocityY ->
                            val wasExpanded = latestExpanded
                            val basePx = if (wasExpanded) fullHeightPx else halfHeightPx
                            val deltaPx = sheetHeightAnim.value - basePx
                            val settleExpanded = when {
                                // 快速上甩或上拉过阈值：展开全屏
                                !wasExpanded && (velocityY < -velocityThresholdPx || deltaPx > dragThresholdPx) -> true
                                // 快速下甩或下拉过阈值
                                wasExpanded && (velocityY > velocityThresholdPx || deltaPx < -dragThresholdPx) -> false
                                !wasExpanded && (velocityY > velocityThresholdPx || deltaPx < -dragThresholdPx * 1.15f) -> null
                                else -> wasExpanded
                            }
                            isDraggingSheet = false
                            when (settleExpanded) {
                                null -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnHeaderCloseOrBack()
                                }
                                else -> {
                                    if (settleExpanded != wasExpanded) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnExpandedChange(settleExpanded)
                                    } else {
                                        scope.launch {
                                            sheetHeightAnim.animateTo(
                                                targetValue = basePx,
                                                animationSpec = spring(
                                                    dampingRatio = 0.86f,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                                initialVelocity = -velocityY,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                    )
                    .zIndex(2f),
            ) {
                MapSheetDragHandle(
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                NexioText(
                    text = when (mode) {
                        MapSheetMode.TOOLS -> "探索与工具"
                        MapSheetMode.POI_DETAIL -> "地点详情"
                        MapSheetMode.NONE -> ""
                    },
                    modifier = Modifier.align(Alignment.Center),
                    fontSize = NexioTheme.textStyles.title4.fontSize,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    color = NexioTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onHeaderCloseOrBack()
                    },
                    backdrop = headerBackdrop,
                    icon = if (showBackToTools) NexioIcons.ChevronBackward else NexioIcons.Close,
                    contentDescription = if (showBackToTools) "返回探索与工具" else "关闭",
                    backdropAlpha = backdropAlpha.value,
                    shadowAlpha = shadowAlpha.value,
                    performHapticFeedback = false,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 16.dp),
                )
                val expandIconRotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "map_sheet_expand_icon_rotation",
                )
                MapRotatingGlassIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onExpandedChange(!expanded)
                    },
                    backdrop = headerBackdrop,
                    icon = ArrowUpwardIcon,
                    iconRotation = expandIconRotation,
                    contentDescription = if (expanded) "收至半屏" else "展开全屏",
                    backdropAlphaProvider = { backdropAlpha.value },
                    shadowAlphaProvider = { shadowAlpha.value },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 16.dp),
                )
            }
        }
    }
}
