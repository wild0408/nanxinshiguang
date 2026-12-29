package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_add_card
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_reset
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_empty_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_empty_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeleteBadgeButton(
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
internal fun CornerArcResizeHandle(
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
internal fun SpanPickerCapsule(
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
    val shape = remember { ContinuousRoundedRectangle(20.dp) }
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
