package com.wild0408.nanxinshiguang.feature.campuscard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import java.util.Locale

private val CampusCardChartPalette = listOf(
    Color(0xFF2F6FED),
    Color(0xFF2E9E5B),
    Color(0xFFE08A1E),
    Color(0xFF9C51B6),
    Color(0xFF00ACC1),
    Color(0xFFE55353),
)

@Composable
internal fun CampusCardBillFilterSection(
    state: CampusCardUiState,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    onSelectType: (String?) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onToggleMonthFilter: (Boolean) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val hasSearchKeyword = state.searchQuery.trim().isNotEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 搜索栏（与 PocketUniScreen 规范一致：Card + NexioUI TextField + NexioTextButton）
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        label = "搜索商户、食堂或交易摘要",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.searchQuery.isNotEmpty()) {
                        NexioTextButton(
                            text = "清空",
                            onClick = onSearchClear,
                        )
                    }
                    NexioTextButton(
                        text = "搜索",
                        onClick = onSearchSubmit,
                        primary = true,
                    )
                }
                if (hasSearchKeyword) {
                    NexioText(
                        text = "关键词搜索将全局检索所有时间与交易类型",
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        // 月份切换 + 区间汇总
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .clickable { onShiftMonth(-1) },
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = NexioIcons.ChevronBackward,
                        contentDescription = "上个月",
                        tint = NexioTheme.colorScheme.onSurface,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (state.filterByMonth) primary.copy(alpha = 0.12f)
                            else NexioTheme.colorScheme.surfaceContainer,
                        )
                        .clickable { onToggleMonthFilter(!state.filterByMonth) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    NexioText(
                        text = if (state.filterByMonth) state.selectedYearMonth else "全部时间",
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = if (state.filterByMonth) primary else NexioTheme.colorScheme.onSurface,
                    )
                }
                val canGoNextBillMonth = state.canShiftBillMonthForward
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .clickable(enabled = canGoNextBillMonth) { onShiftMonth(1) },
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = "下个月",
                        tint = if (canGoNextBillMonth) {
                            NexioTheme.colorScheme.onSurface
                        } else {
                            NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.32f)
                        },
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            NexioText(
                text = "支出 ¥${String.format(Locale.US, "%.2f", state.billSummary.expensesYuan)} · 收入 ¥${String.format(Locale.US, "%.2f", state.billSummary.incomeYuan)}",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }

        // 交易类型横向筛选条
        if (state.turnoverTypes.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChipPill(
                    label = "全部类型",
                    selected = state.selectedTypeId == null,
                    onClick = { onSelectType(null) },
                )
                state.turnoverTypes.forEach { type ->
                    FilterChipPill(
                        label = type.name,
                        selected = state.selectedTypeId == type.id,
                        onClick = { onSelectType(type.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) NexioTheme.colorScheme.primary
                else NexioTheme.colorScheme.surfaceContainer,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        NexioText(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
internal fun CampusCardBillRowCard(
    item: CampusCardBillItem,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NexioText(
                    text = item.resume,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    item.jnDateTime.takeIf { it.isNotBlank() },
                    item.payName.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                NexioText(
                    text = meta,
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val sign = if (item.isIncome) "+" else "-"
                NexioText(
                    text = "${sign}¥${String.format(Locale.US, "%.2f", item.tranAmtYuan)}",
                    style = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = if (item.isIncome) CampusCardIncomeGreen else NexioTheme.colorScheme.onSurface,
                )
                item.cardBalanceYuan?.let { bal ->
                    NexioText(
                        text = "余 ¥${String.format(Locale.US, "%.2f", bal)}",
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CampusCardStatsSection(
    state: CampusCardUiState,
    onToggleYearly: (Boolean) -> Unit,
    onShiftPeriod: (Int) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val periodTitle = if (state.statsYearly) {
        "${state.statsYear} 年"
    } else {
        String.format(Locale.US, "%04d 年 %02d 月", state.statsYear, state.statsMonth)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 周期切换栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .clickable { onShiftPeriod(-1) },
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = NexioIcons.ChevronBackward,
                        contentDescription = "上一周期",
                        tint = NexioTheme.colorScheme.onSurface,
                        modifier = Modifier.size(15.dp),
                    )
                }
                NexioText(
                    text = periodTitle,
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurface,
                )
                val canGoNextStats = state.canShiftStatsPeriodForward
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .clickable(enabled = canGoNextStats) { onShiftPeriod(1) },
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = "下一周期",
                        tint = if (canGoNextStats) {
                            NexioTheme.colorScheme.onSurface
                        } else {
                            NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.32f)
                        },
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            NexioSegmentedControl(
                options = listOf(
                    NexioSegmentedOption(label = "按月"),
                    NexioSegmentedOption(label = "按年"),
                ),
                selectedIndex = if (state.statsYearly) 1 else 0,
                onSelect = { idx -> onToggleYearly(idx == 1) },
                style = NexioSegmentedStyle.COMPACT,
                modifier = Modifier.width(108.dp),
            )
        }

        // 收支概览双卡
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NexioText(
                        text = "总支出",
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = "¥${String.format(Locale.US, "%.2f", state.statsSummary.expensesYuan)}",
                        style = TextStyle(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
            }
            Card(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NexioText(
                        text = "总收入/充值",
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = "¥${String.format(Locale.US, "%.2f", state.statsSummary.incomeYuan)}",
                        style = TextStyle(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = CampusCardIncomeGreen,
                    )
                }
            }
        }

        if (state.statsLoading && state.trendPoints.isEmpty() && state.expenseCategories.isEmpty()) {
            NexioSkeletonListCard(rows = 3)
            return
        }

        // 趋势柱状图
        SmallTitle(text = if (state.statsYearly) "月度支出趋势" else "每日支出趋势")
        Card(modifier = Modifier.fillMaxWidth()) {
            ExpenseBarChart(
                points = state.trendPoints,
                barColor = primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
        }

        // 分类占比环形图 + 排行
        SmallTitle(text = "消费分类占比")
        Card(modifier = Modifier.fillMaxWidth()) {
            ExpenseCategoryDonutCard(
                categories = state.expenseCategories,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
        }
    }
}

@Composable
private fun ExpenseBarChart(
    points: List<CampusCardTrendPoint>,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    val maxVal = remember(points) { points.maxOfOrNull { it.expenseYuan }?.coerceAtLeast(1.0) ?: 1.0 }
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    if (points.isEmpty() || points.all { it.expenseYuan <= 0.0 }) {
        Box(
            modifier = modifier.heightIn(min = 120.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = "本周期暂无支出数据",
                fontSize = 13.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }
    val selectedPoint = selectedIndex?.let { points.getOrNull(it) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (selectedPoint != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = selectedPoint.dateKey,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurface,
                )
                val summary = buildString {
                    append("支出 ¥${String.format(Locale.US, "%.2f", selectedPoint.expenseYuan)}")
                    if (selectedPoint.incomeYuan > 0.0) {
                        append(" · 收入 ¥${String.format(Locale.US, "%.2f", selectedPoint.incomeYuan)}")
                    }
                }
                NexioText(
                    text = summary,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = barColor,
                )
            }
        }
        val gridColor = NexioTheme.colorScheme.outline.copy(alpha = 0.16f)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val count = points.size
                        if (count <= 0 || size.width <= 0) return@detectTapGestures
                        val idx = ((offset.x / size.width) * count).toInt().coerceIn(0, count - 1)
                        selectedIndex = if (selectedIndex == idx) null else idx
                    }
                },
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.56f).coerceIn(4f, 28f)
            // 两条水平参考线
            drawLine(gridColor, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f)

            points.forEachIndexed { idx, pt ->
                val ratio = (pt.expenseYuan / maxVal).toFloat().coerceIn(0f, 1f)
                val barH = (size.height - 8f) * ratio
                if (barH > 1f) {
                    val left = idx * slotW + (slotW - barW) / 2f
                    val color = if (selectedIndex == null || selectedIndex == idx) {
                        barColor
                    } else {
                        barColor.copy(alpha = 0.30f)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = points.first().label,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = if (selectedPoint == null) {
                    "峰值 ¥${String.format(Locale.US, "%.2f", maxVal)} · 点柱查明细"
                } else {
                    "再次点击取消选中"
                },
                style = TextStyle(
                    fontSize = 11.sp,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = points.last().label,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun ExpenseCategoryDonutCard(
    categories: List<CampusCardCategoryStat>,
    modifier: Modifier = Modifier,
) {
    val total = remember(categories) { categories.sumOf { it.amountYuan } }
    if (categories.isEmpty() || total <= 0.0) {
        Box(
            modifier = modifier.heightIn(min = 100.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = "本周期暂无分类支出统计",
                fontSize = 13.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Canvas(modifier = Modifier.size(116.dp)) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            var startAngle = -90f
            categories.forEachIndexed { idx, cat ->
                val sweep = ((cat.amountYuan / total) * 360.0).toFloat()
                if (sweep > 0.5f) {
                    drawArc(
                        color = CampusCardChartPalette[idx % CampusCardChartPalette.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt),
                    )
                    startAngle += sweep
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.take(6).forEachIndexed { idx, cat ->
                val pct = (cat.amountYuan / total * 100.0)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(CampusCardChartPalette[idx % CampusCardChartPalette.size]),
                        )
                        NexioText(
                            text = cat.name,
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    NexioText(
                        text = "¥${String.format(Locale.US, "%.1f", cat.amountYuan)} (${String.format(Locale.US, "%.0f", pct)}%)",
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}
