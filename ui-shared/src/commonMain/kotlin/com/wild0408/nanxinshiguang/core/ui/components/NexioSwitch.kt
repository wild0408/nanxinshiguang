package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.basiccomponent.BasicComponentColors
import com.haooz.nexioui.basiccomponent.BasicComponentDefaults
import com.haooz.nexioui.switch.SwitchColors
import com.haooz.nexioui.switch.SwitchDefaults
import kotlin.math.PI
import kotlin.math.sin

/**
 * 轻量且必收敛的 NexioUI 风格开关组件。
 *
 * 替代 `com.haooz.nexioui.switch.Switch`：上游 `CouiSwitchMotion` 在更新位移时将像素值
 * `toInt().toFloat()` 截断，而在 `reconcile()` 中与未截断的浮点 `endpoint` 对比（阈值 `0.1px`）。
 * 在 600dpi (`density = 3.75`, `travel = 82.5px`) 等非整数行程设备上，所有 `checked = true`
 * 的开关都会陷入 `CouiSpring` 无限重启死循环，并持续触发 `ThumbShadowPath` + `SoftGlass`
 * 离屏模糊重绘，导致页面长时间停留后严重掉帧。
 */
@Composable
fun NexioSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    colors: SwitchColors = SwitchDefaults.colors(),
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val fraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.76f,
            stiffness = 460f,
        ),
        visibilityThreshold = 0.001f,
        label = "nexio_switch_fraction",
    )
    val pressAmount by animateFloatAsState(
        targetValue = if (pressed && enabled && onCheckedChange != null) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = 700f,
        ),
        visibilityThreshold = 0.001f,
        label = "nexio_switch_press",
    )

    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interactionSource,
            indication = null,
            onValueChange = { next ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(next)
            },
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .requiredSize(SwitchDefaults.width, SwitchDefaults.height)
            .then(toggleModifier),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val clampedFraction = fraction.coerceIn(0f, 1f)
            val trackColor = if (enabled) {
                lerp(colors.uncheckedTrackColor, colors.checkedTrackColor, clampedFraction)
            } else {
                lerp(colors.disabledUncheckedTrackColor, colors.disabledCheckedTrackColor, clampedFraction)
            }
            val thumbColor = if (enabled) {
                lerp(colors.uncheckedThumbColor, colors.checkedThumbColor, clampedFraction)
            } else {
                lerp(colors.disabledUncheckedThumbColor, colors.disabledCheckedThumbColor, clampedFraction)
            }

            // 1. 胶囊轨道
            val trackRadius = size.height / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(trackRadius, trackRadius),
            )

            // 按下态轻量叠层
            if (pressAmount > 0.001f) {
                drawRoundRect(
                    color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f * pressAmount),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(trackRadius, trackRadius),
                )
            }

            // 2. 弹性滑块（纯 GPU drawRoundRect，无 BlurMaskFilter 路径缓存泄漏）
            val paddingPx = SwitchDefaults.thumbPadding.toPx()
            val baseThumbPx = SwitchDefaults.thumbSize.toPx()
            val motionStretch = 0.18f * sin(clampedFraction * PI).toFloat().coerceAtLeast(0f)
            val pressStretch = 0.14f * pressAmount
            val thumbWidth = (baseThumbPx * (1f + motionStretch + pressStretch))
                .coerceAtMost(size.width - paddingPx * 2f)
            val thumbHeight = baseThumbPx
            val maxTravel = (size.width - paddingPx * 2f - thumbWidth).coerceAtLeast(0f)
            val visualFraction = if (isRtl) 1f - clampedFraction else clampedFraction
            val thumbLeft = paddingPx + maxTravel * visualFraction
            val thumbTop = (size.height - thumbHeight) / 2f
            val thumbCorner = CornerRadius(thumbHeight / 2f, thumbHeight / 2f)

            if (enabled) {
                // 柔和双层纯 GPU 投影，零 SW Path Mask 开销
                val shadowOffsetY = 1.dp.toPx()
                val shadowSpread = 0.75.dp.toPx()
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.08f),
                    topLeft = Offset(thumbLeft - shadowSpread, thumbTop + shadowOffsetY - shadowSpread * 0.4f),
                    size = Size(thumbWidth + shadowSpread * 2f, thumbHeight + shadowSpread * 1.4f),
                    cornerRadius = CornerRadius((thumbHeight + shadowSpread * 1.4f) / 2f),
                )
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.10f),
                    topLeft = Offset(thumbLeft, thumbTop + shadowOffsetY),
                    size = Size(thumbWidth, thumbHeight),
                    cornerRadius = thumbCorner,
                )
            }

            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = thumbCorner,
            )
        }
    }
}

/**
 * 基于 `BasicComponent` + [NexioSwitch] 的设置项开关行，替代上游 `SwitchPreference`。
 */
@Composable
fun NexioSwitchPreference(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summary: String? = null,
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    startAction: (@Composable () -> Unit)? = null,
    endActions: @Composable RowScope.() -> Unit = {},
    bottomAction: (@Composable () -> Unit)? = null,
    switchColors: SwitchColors = SwitchDefaults.colors(),
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    holdDownState: Boolean = false,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    BasicComponent(
        modifier = modifier,
        title = title,
        titleColor = titleColor,
        summary = summary,
        summaryColor = summaryColor,
        startAction = startAction,
        endActions = {
            endActions()
            Spacer(modifier = Modifier.width(8.dp))
            NexioSwitch(
                checked = checked,
                onCheckedChange = null,
                colors = switchColors,
                enabled = enabled,
            )
        },
        bottomAction = bottomAction,
        insideMargin = insideMargin,
        onClick = {
            if (enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
        },
        role = Role.Switch,
        holdDownState = holdDownState,
        enabled = enabled,
    )
}
