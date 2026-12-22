package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * 统一的可拖动弹簧分段控件选项。
 */
@Immutable
data class NexioSegmentedOption(
    val label: String,
    val badge: String? = null,
    val badgeAccent: Color? = null,
    val subtitle: String? = null,
)

enum class NexioSegmentedStyle {
    STANDARD,
    COMPACT,
}

private val SegmentedSnapSpring = spring<Float>(
    dampingRatio = 0.80f,
    stiffness = Spring.StiffnessMedium,
)

private val SegmentedLiftSpring = spring<Float>(
    dampingRatio = 0.72f,
    stiffness = Spring.StiffnessMedium,
)

/**
 * 全应用统一的可手势拖动弹簧分段滑块控件（支持 2~N 项）。
 *
 * - 支持直接点按任意选项与按住滑块 1:1 水平拖动切换；
 * - 拖动时滑块微微抬起缩放并加深微阴影，跨过相邻段中点触发触觉反馈；
 * - 文本与计数胶囊随滑块位置连续线性插值变色，松手按滑动速度与中点弹簧吸附。
 */
@Composable
fun NexioSegmentedControl(
    options: List<NexioSegmentedOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: NexioSegmentedStyle = NexioSegmentedStyle.STANDARD,
    selectedTextColor: Color = NexioTheme.colorScheme.onSurface,
    trackColor: Color = NexioTheme.colorScheme.secondaryContainer,
) {
    if (options.isEmpty()) return

    val isDark = NexioTheme.isDark
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val count = options.size
    val maxIndex = (count - 1).coerceAtLeast(0)
    val clampedSelected = selectedIndex.coerceIn(0, maxIndex)
    val currentSelected by rememberUpdatedState(clampedSelected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentMaxIndex by rememberUpdatedState(maxIndex)

    val hasSubtitle = remember(options) { options.any { !it.subtitle.isNullOrBlank() } }
    val isCompact = style == NexioSegmentedStyle.COMPACT && !hasSubtitle

    val containerRadius = if (isCompact) 11.dp else 14.dp
    val thumbRadius = if (isCompact) 8.dp else 10.5.dp
    val trackPadding = if (isCompact) 3.dp else 3.5.dp
    val gapDp = if (isCompact) 3.dp else 4.dp
    val barHeight = when {
        hasSubtitle -> 48.dp
        isCompact -> 30.dp
        else -> 38.dp
    }
    val labelFontSize = if (isCompact) 12.sp else 13.5.sp

    val containerShape = remember(containerRadius) { ContinuousRoundedRectangle(containerRadius) }
    val thumbShape = remember(thumbRadius) { ContinuousRoundedRectangle(thumbRadius) }

    val thumbAnim = remember { Animatable(clampedSelected.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var lastDetentIndex by remember { mutableIntStateOf(clampedSelected) }
    var lastDragDelta by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(clampedSelected, maxIndex) {
        if (!isDragging) {
            lastDetentIndex = clampedSelected
            thumbAnim.animateTo(
                targetValue = clampedSelected.toFloat(),
                animationSpec = SegmentedSnapSpring,
            )
        }
    }

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.025f else 1f,
        animationSpec = SegmentedLiftSpring,
        label = "nexioSegmentedDragScale",
    )

    val thumbColor = if (isDark) {
        NexioTheme.colorScheme.surfaceContainerHighest
    } else {
        NexioTheme.colorScheme.surface
    }
    val thumbBorder = NexioTheme.colorScheme.outline.copy(alpha = if (isDark) 0.30f else 0.14f)
    val onSurface = NexioTheme.colorScheme.onSurface
    val onSurfaceMuted = NexioTheme.colorScheme.onSurfaceVariantSummary

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(trackColor)
            .padding(trackPadding),
    ) {
        val totalGap = gapDp * (count - 1)
        val segmentWidth = ((maxWidth - totalGap) / count).coerceAtLeast(1.dp)
        val stepPx = with(density) { (segmentWidth + gapDp).toPx() }.coerceAtLeast(1f)
        val visualProgress = thumbAnim.value.coerceIn(0f, maxIndex.toFloat())

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .pointerInput(stepPx, count) {
                    if (count <= 1) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            lastDragDelta = 0f
                            lastDetentIndex = thumbAnim.value.roundToInt().coerceIn(0, currentMaxIndex)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            lastDragDelta = dragAmount
                            val next = (thumbAnim.value + dragAmount / stepPx)
                                .coerceIn(0f, currentMaxIndex.toFloat())
                            val nearest = next.roundToInt().coerceIn(0, currentMaxIndex)
                            if (nearest != lastDetentIndex) {
                                lastDetentIndex = nearest
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            scope.launch { thumbAnim.snapTo(next) }
                        },
                        onDragEnd = {
                            val currentPos = thumbAnim.value.coerceIn(0f, currentMaxIndex.toFloat())
                            val target = when {
                                lastDragDelta > 8f -> ceil(currentPos).toInt().coerceIn(0, currentMaxIndex)
                                lastDragDelta < -8f -> floor(currentPos).toInt().coerceIn(0, currentMaxIndex)
                                else -> currentPos.roundToInt().coerceIn(0, currentMaxIndex)
                            }
                            isDragging = false
                            if (target != currentSelected) {
                                currentOnSelect(target)
                            }
                            scope.launch {
                                thumbAnim.animateTo(
                                    targetValue = target.toFloat(),
                                    animationSpec = SegmentedSnapSpring,
                                )
                            }
                        },
                        onDragCancel = {
                            val target = thumbAnim.value.roundToInt().coerceIn(0, currentMaxIndex)
                            isDragging = false
                            if (target != currentSelected) {
                                currentOnSelect(target)
                            }
                            scope.launch {
                                thumbAnim.animateTo(
                                    targetValue = target.toFloat(),
                                    animationSpec = SegmentedSnapSpring,
                                )
                            }
                        },
                    )
                },
        ) {
            // 可拖动弹簧指示滑块
            Box(
                modifier = Modifier
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = visualProgress * stepPx
                        scaleX = dragScale
                        scaleY = dragScale
                    }
                    .then(
                        if (isDark) {
                            Modifier
                        } else {
                            Modifier.shadow(
                                elevation = if (isDragging) 4.dp else 2.dp,
                                shape = thumbShape,
                                ambientColor = Color.Black.copy(alpha = 0.08f),
                                spotColor = Color.Black.copy(alpha = 0.16f),
                            )
                        },
                    )
                    .clip(thumbShape)
                    .background(thumbColor)
                    .border(0.5.dp, thumbBorder, thumbShape),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(gapDp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEachIndexed { index, option ->
                    val focus = (1f - abs(visualProgress - index)).coerceIn(0f, 1f)
                    val labelColor = lerp(onSurfaceMuted, selectedTextColor, focus)
                    val badgeAccent = option.badgeAccent
                    val badgeBg = if (badgeAccent != null) {
                        lerp(badgeAccent.copy(alpha = 0.11f), badgeAccent.copy(alpha = 0.17f), focus)
                    } else {
                        lerp(onSurface.copy(alpha = 0.07f), trackColor, focus)
                    }
                    val badgeColor = badgeAccent ?: lerp(onSurfaceMuted, selectedTextColor, focus)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(thumbShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (index != currentSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnSelect(index)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!option.subtitle.isNullOrBlank()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                NexioText(
                                    text = option.label,
                                    style = NexioTheme.textStyles.footnote2,
                                    color = labelColor.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                NexioText(
                                    text = option.subtitle,
                                    style = NexioTheme.textStyles.body2.copy(
                                        fontFeatureSettings = TabularNumberFontFeature,
                                    ),
                                    fontWeight = if (focus >= 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                                    color = labelColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NexioText(
                                    text = option.label,
                                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                    fontSize = labelFontSize,
                                    fontWeight = if (focus >= 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                                    color = labelColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!option.badge.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(badgeBg)
                                            .padding(horizontal = 6.dp, vertical = 1.dp),
                                    ) {
                                        NexioText(
                                            text = option.badge,
                                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = badgeColor,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
