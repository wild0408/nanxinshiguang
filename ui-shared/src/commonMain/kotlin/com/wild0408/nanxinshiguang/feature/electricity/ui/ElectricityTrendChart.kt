package com.wild0408.nanxinshiguang.feature.electricity.ui

import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.core.ui.utils.formatMonthDay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import kotlin.math.roundToInt

@Composable
internal fun ElectricityTrendChartCard(
    balancePoints: List<ElectricityTrendPoint>,
    dailyUsagePoints: List<ElectricityDailyUsagePoint>,
    selectedRange: ElectricityTrendRange,
    selectedMode: ElectricityChartMode,
    onSelectRange: (ElectricityTrendRange) -> Unit,
    onSelectMode: (ElectricityChartMode) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val gridColor = NexioTheme.colorScheme.outline.copy(alpha = 0.22f)
    val surfaceColor = NexioTheme.colorScheme.surfaceContainer
    val haptic = LocalHapticFeedback.current

    // 拖动/点按查值索引（null = 未选中，展示区间汇总）
    var scrubbedIndex by remember(selectedMode, selectedRange, balancePoints.size, dailyUsagePoints.size) {
        mutableStateOf<Int?>(null)
    }

    // 注意：isUsageMode 只表示用户选中的视图模式；即使当前只有 1 条抄表记录、
    // 还不能计算每日耗电，也要保持选中状态并显示明确的空态，而不能静默回退成剩余电量视图。
    val isUsageMode = selectedMode == ElectricityChartMode.DAILY_USAGE
    val hasUsageData = dailyUsagePoints.isNotEmpty()
    val pointCount = if (isUsageMode) dailyUsagePoints.size else balancePoints.size

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部双维度紧凑滑块切换器：左侧 视图模式（剩余电量/每日耗电），右侧 区间（7天/30天）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val modes = ElectricityChartMode.entries
                NexioSegmentedControl(
                    options = modes.map { NexioSegmentedOption(label = it.label) },
                    selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0),
                    onSelect = { idx -> modes.getOrNull(idx)?.let(onSelectMode) },
                    style = NexioSegmentedStyle.COMPACT,
                    selectedTextColor = primary,
                    trackColor = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1.25f),
                )

                val ranges = ElectricityTrendRange.entries
                val rangeOptions = ranges.map { NexioSegmentedOption(label = stringResource(it.labelRes)) }
                NexioSegmentedControl(
                    options = rangeOptions,
                    selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                    onSelect = { idx -> ranges.getOrNull(idx)?.let(onSelectRange) },
                    style = NexioSegmentedStyle.COMPACT,
                    selectedTextColor = primary,
                    trackColor = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                    modifier = Modifier.weight(0.95f),
                )
            }

            // 顶部信息栏：拖动查值时实时显示选中点详情，松手显示区间三项汇总
            val activeIdx = scrubbedIndex?.takeIf { pointCount > 0 }?.coerceIn(0, pointCount - 1)
            if (activeIdx != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(primary.copy(alpha = 0.10f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isUsageMode) {
                        val pt = dailyUsagePoints[activeIdx]
                        NexioText(
                            text = "${formatMonthDay(pt.time)}  日耗电",
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = "${formatDecimal(pt.usedKwh, 2)} 度（余 ${formatDecimal(pt.endBalance, 1)}）",
                            style = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = primary,
                        )
                    } else {
                        val pt = balancePoints[activeIdx]
                        NexioText(
                            text = formatMonthDay(pt.time) + if (pt.isRecharge) " · 含充值" else " · 剩余电量",
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = if (pt.isRecharge) StatusGreen else NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = "${formatDecimal(pt.balance, 2)} 度",
                            style = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = if (pt.isRecharge) StatusGreen else primary,
                        )
                    }
                }
            } else if (isUsageMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hasUsageData) {
                        val totalUsed = dailyUsagePoints.sumOf { it.usedKwh }
                        val peakUsed = dailyUsagePoints.maxOf { it.usedKwh }
                        val avgUsed = totalUsed / dailyUsagePoints.size.coerceAtLeast(1)
                        TrendStatTile("区间总耗", "${formatDecimal(totalUsed, 1)} 度", Modifier.weight(1f))
                        TrendStatTile("单日峰值", "${formatDecimal(peakUsed, 1)} 度", Modifier.weight(1f))
                        TrendStatTile("日均耗电", "${formatDecimal(avgUsed, 1)} 度", Modifier.weight(1f))
                    } else {
                        TrendStatTile("区间总耗", "--", Modifier.weight(1f))
                        TrendStatTile("单日峰值", "--", Modifier.weight(1f))
                        TrendStatTile("日均耗电", "--", Modifier.weight(1f))
                    }
                }
            } else {
                val minVal = balancePoints.minOf { it.balance }
                val maxVal = balancePoints.maxOf { it.balance }
                val delta = if (balancePoints.size >= 2) balancePoints.last().balance - balancePoints.first().balance else 0.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrendStatTile("区间最高", "${formatDecimal(maxVal, 1)} 度", Modifier.weight(1f))
                    TrendStatTile("区间最低", "${formatDecimal(minVal, 1)} 度", Modifier.weight(1f))
                    TrendStatTile(
                        label = "区间净变化",
                        value = "${formatDecimal(delta, 1, signed = true)} 度",
                        modifier = Modifier.weight(1f),
                        valueColor = if (delta > 0.05) StatusGreen else NexioTheme.colorScheme.onSurface,
                    )
                }
            }

            // 图表画布（支持点击与左右拖动 Scrubbing 查值）
            val yMax = if (isUsageMode) {
                (dailyUsagePoints.maxOfOrNull { it.usedKwh } ?: 1.0).coerceAtLeast(1.0)
            } else {
                balancePoints.maxOfOrNull { it.balance } ?: 1.0
            }
            val yMin = if (isUsageMode) 0.0 else (balancePoints.minOfOrNull { it.balance } ?: 0.0)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isUsageMode && !hasUsageData) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(172.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = "暂无每日耗电数据\n至少需要两天的抄表记录才能生成趋势",
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                Column(
                    modifier = Modifier
                        .padding(end = 8.dp, top = 8.dp, bottom = 8.dp)
                        .height(156.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                ) {
                    NexioText(
                        text = formatDecimal(yMax, 0),
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f),
                    )
                    NexioText(
                        text = formatDecimal((yMax + yMin) / 2.0, 0),
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f),
                    )
                    NexioText(
                        text = formatDecimal(yMin, 0),
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f),
                    )
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(172.dp)
                        .pointerInput(pointCount) {
                            if (pointCount <= 0) return@pointerInput
                            fun indexForX(x: Float): Int {
                                if (pointCount == 1) return 0
                                val padH = 10.dp.toPx()
                                val chartW = (size.width - padH * 2).coerceAtLeast(1f)
                                val ratio = ((x - padH) / chartW).coerceIn(0f, 1f)
                                return (ratio * (pointCount - 1)).roundToInt().coerceIn(0, pointCount - 1)
                            }
                            detectTapGestures(
                                onTap = { offset ->
                                    val tapped = indexForX(offset.x)
                                    scrubbedIndex = if (scrubbedIndex == tapped) null else tapped
                                },
                            )
                        }
                        .pointerInput(pointCount) {
                            if (pointCount <= 0) return@pointerInput
                            fun indexForX(x: Float): Int {
                                if (pointCount == 1) return 0
                                val padH = 10.dp.toPx()
                                val chartW = (size.width - padH * 2).coerceAtLeast(1f)
                                val ratio = ((x - padH) / chartW).coerceIn(0f, 1f)
                                return (ratio * (pointCount - 1)).roundToInt().coerceIn(0, pointCount - 1)
                            }
                            detectHorizontalDragGestures(
                                onDragStart = { offset -> scrubbedIndex = indexForX(offset.x) },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    scrubbedIndex = indexForX(change.position.x)
                                },
                                onDragEnd = { scrubbedIndex = null },
                                onDragCancel = { scrubbedIndex = null },
                            )
                        },
                ) {
                    val padH = 10.dp.toPx()
                    val padV = 14.dp.toPx()
                    val chartW = (size.width - padH * 2).coerceAtLeast(1f)
                    val chartH = (size.height - padV * 2).coerceAtLeast(1f)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                    for (i in 0..2) {
                        val y = padV + chartH * (i / 2f)
                        drawLine(
                            color = gridColor,
                            start = Offset(padH, y),
                            end = Offset(padH + chartW, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (i < 2) dashEffect else null,
                        )
                    }

                    if (isUsageMode) {
                        val barCount = dailyUsagePoints.size
                        val slotW = chartW / barCount.coerceAtLeast(1)
                        val barW = (slotW * 0.56f).coerceIn(6.dp.toPx(), 24.dp.toPx())
                        val cornerR = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        dailyUsagePoints.forEachIndexed { idx, pt ->
                            val norm = (pt.usedKwh / yMax).toFloat().coerceIn(0f, 1f)
                            val barH = (chartH * norm).coerceAtLeast(3.dp.toPx())
                            val left = padH + slotW * idx + (slotW - barW) / 2f
                            val top = padV + chartH - barH
                            val isSelected = activeIdx == idx
                            drawRoundRect(
                                color = when {
                                    isSelected -> primary
                                    activeIdx != null -> primary.copy(alpha = 0.35f)
                                    else -> primary.copy(alpha = 0.78f)
                                },
                                topLeft = Offset(left, top),
                                size = Size(barW, barH),
                                cornerRadius = cornerR,
                            )
                        }
                    } else {
                        val span = (yMax - yMin).takeIf { it > 0.01 } ?: 1.0
                        val coords = balancePoints.mapIndexed { idx, pt ->
                            val x = if (balancePoints.size == 1) {
                                padH + chartW / 2f
                            } else {
                                padH + chartW * (idx.toFloat() / (balancePoints.size - 1).toFloat())
                            }
                            val normY = ((pt.balance - yMin) / span).toFloat().coerceIn(0f, 1f)
                            val y = padV + chartH * (1f - normY)
                            Offset(x, y)
                        }

                        if (coords.size >= 2) {
                            val linePath = Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                for (i in 1 until coords.size) {
                                    val prev = coords[i - 1]
                                    val curr = coords[i]
                                    val midX = (prev.x + curr.x) / 2f
                                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(coords.last().x, padV + chartH)
                                lineTo(coords.first().x, padV + chartH)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(primary.copy(alpha = 0.28f), primary.copy(alpha = 0.01f)),
                                    startY = padV,
                                    endY = padV + chartH,
                                ),
                            )
                            drawPath(
                                path = linePath,
                                color = primary,
                                style = Stroke(
                                    width = 2.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }

                        // 拖动查值参考竖线
                        if (activeIdx != null && activeIdx in coords.indices) {
                            val sel = coords[activeIdx]
                            drawLine(
                                color = primary.copy(alpha = 0.45f),
                                start = Offset(sel.x, padV),
                                end = Offset(sel.x, padV + chartH),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dashEffect,
                            )
                        }

                        coords.forEachIndexed { idx, pt ->
                            val isRecharge = balancePoints[idx].isRecharge
                            val dotColor = if (isRecharge) StatusGreen else primary
                            val highlight = activeIdx == idx || (activeIdx == null && idx == coords.lastIndex)
                            if (highlight) {
                                drawCircle(color = dotColor.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = pt)
                                drawCircle(color = dotColor, radius = 4.5.dp.toPx(), center = pt)
                                drawCircle(color = surfaceColor, radius = 2.dp.toPx(), center = pt)
                            } else {
                                drawCircle(color = dotColor, radius = if (isRecharge) 3.8.dp.toPx() else 3.dp.toPx(), center = pt)
                                drawCircle(color = surfaceColor, radius = 1.6.dp.toPx(), center = pt)
                            }
                        }
                    }
                }
                }
            }

            // X 轴日期标签 + 交互提示
            val xTimes = if (isUsageMode) dailyUsagePoints.map { it.time } else balancePoints.map { it.time }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (xTimes.isNotEmpty() && (!isUsageMode || hasUsageData)) {
                    NexioText(
                        text = formatMonthDay(xTimes.first()),
                        style = NexioTheme.textStyles.footnote1.copy(
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (xTimes.size >= 3) {
                        NexioText(
                            text = formatMonthDay(xTimes[xTimes.size / 2]),
                            style = NexioTheme.textStyles.footnote1.copy(
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (xTimes.size > 1) {
                        NexioText(
                            text = formatMonthDay(xTimes.last()),
                            style = NexioTheme.textStyles.footnote1.copy(
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            if (!isUsageMode && balancePoints.size < 2) {
                NexioText(
                    text = "当前仅有 1 条抄表记录，累积两天以上后时间区间切换才会生效",
                    style = NexioTheme.textStyles.footnote2,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
internal fun TrendStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = NexioTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = value,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = valueColor,
        )
        NexioText(
            text = label,
            fontSize = 11.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
