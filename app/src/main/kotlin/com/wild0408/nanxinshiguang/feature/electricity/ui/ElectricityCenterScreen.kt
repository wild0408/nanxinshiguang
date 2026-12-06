package com.wild0408.nanxinshiguang.feature.electricity.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import org.koin.compose.viewmodel.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val StatusGreen = Color(0xFF2E9E5B)
private val StatusAmber = Color(0xFFE08A1E)

@Composable
fun ElectricityCenterScreen(
    onBack: () -> Unit,
    viewModel: ElectricityViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var trendRange by remember { mutableStateOf(ElectricityTrendRange.DAYS_7) }
    var chartMode by remember { mutableStateOf(ElectricityChartMode.BALANCE) }
    var expandHistory by remember { mutableStateOf(false) }

    val trendPoints = remember(state.history, trendRange) {
        state.history.forRange(trendRange)
    }
    val dailyUsagePoints = remember(trendPoints) {
        trendPoints.toDailyUsagePoints()
    }
    val distinctHistory = remember(state.history) {
        state.history
            .sortedBy { it.first }
            .withoutConsecutiveDuplicates()
            .takeLast(30)
            .reversed()
    }
    val avgDailyUsage = remember(state.history) {
        val recent = state.history.forRange(ElectricityTrendRange.DAYS_7)
        if (recent.size < 2) null
        else {
            var totalDrop = 0.0
            for (i in 1 until recent.size) {
                val diff = recent[i - 1].balance - recent[i].balance
                if (diff > 0.0) totalDrop += diff
            }
            val spanDays = ((recent.last().time - recent.first().time).toDouble() / 86_400_000.0).coerceAtLeast(1.0)
            if (totalDrop > 0.05) totalDrop / spanDays else null
        }
    }
    val estimatedDaysLeft = remember(state.balance, avgDailyUsage) {
        val bal = state.balance ?: return@remember null
        val avg = avgDailyUsage ?: return@remember null
        if (bal <= 0.0 || avg <= 0.05) null else (bal / avg).toInt().coerceIn(0, 999)
    }
    val lastUpdatedLabel = remember(state.history) {
        state.history.maxOfOrNull { it.first }?.let { ts ->
            SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))
        }
    }

    DocumentPageScaffold(
        title = stringResource(R.string.title_electricity_center),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            if (state.isConfigured && !state.editing) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { viewModel.editConfiguration() },
                        backdrop = backdrop,
                        icon = NexioIcons.Edit,
                        contentDescription = "更换宿舍",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                    IconButton(
                        onClick = { viewModel.refresh() },
                        backdrop = backdrop,
                        icon = NexioIcons.Refresh,
                        contentDescription = "刷新",
                        enabled = !state.isLoading,
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                }
            }
        },
    ) { paddingValues, scrollBehavior, _ ->
        NexioPullRefreshBox(
            isRefreshing = state.isLoading && state.isConfigured && !state.editing,
            onRefresh = { if (state.isConfigured && !state.editing) viewModel.refresh() },
            indicatorTopPadding = paddingValues.calculateTopPadding(),
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.errorMessage?.let { err ->
                    item(key = "err") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            NexioText(
                                text = err,
                                style = NexioTheme.textStyles.body2,
                                color = NexioTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }

                if (state.isConfigured && !state.editing) {
                    if (state.isLoading && state.balance == null && state.history.isEmpty()) {
                        item(key = "initial_skeleton") {
                            NexioSkeletonListCard(rows = 3)
                        }
                    } else {
                    // L1 决策层：余额状态主卡（大字号余额 + 状态徽章 + 电量健康进度条 + 3 项核心结论）
                    item(key = "balance_card") {
                    val balance = state.balance
                    val (statusText, statusColor) = when {
                        balance == null -> "未查询" to NexioTheme.colorScheme.onSurfaceVariantSummary
                        balance < 10.0 -> "即将断电" to NexioTheme.colorScheme.error
                        balance < 25.0 -> "电量偏低" to StatusAmber
                        else -> "电量充足" to StatusGreen
                    }
                    val healthFraction = ((balance ?: 0.0) / 100.0).toFloat().coerceIn(0.04f, 1f)
                    val roomDesc = listOfNotNull(
                        state.selectedCampus?.name,
                        state.selectedBuilding?.name,
                        state.selectedRoom?.name,
                    ).joinToString(" · ")

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NexioText(
                                    text = roomDesc.ifBlank { "已绑定宿舍" },
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(ContinuousRoundedRectangle(10.dp))
                                        .background(statusColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(statusColor),
                                    )
                                    NexioText(
                                        text = if (state.isLoading) "查询中..." else statusText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = statusColor,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.semantics(mergeDescendants = true) {},
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = balance?.let { String.format("%.2f", it) } ?: "--",
                                    style = TextStyle(
                                        fontSize = 44.sp,
                                        lineHeight = 48.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumberFontFeature,
                                    ),
                                    color = when {
                                        balance != null && balance < 10.0 -> NexioTheme.colorScheme.error
                                        balance != null && balance < 25.0 -> StatusAmber
                                        else -> NexioTheme.colorScheme.primary
                                    },
                                )
                                NexioText(
                                    text = "度 (kWh)",
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(bottom = 7.dp),
                                )
                            }

                            // 电量健康进度条（0~100 度基准视觉条，平滑过渡）
                            val animatedHealth by animateFloatAsState(
                                targetValue = if (balance == null) 0f else healthFraction,
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
                                label = "electricityHealth",
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(ContinuousRoundedRectangle(4.dp))
                                    .background(NexioTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedHealth)
                                        .height(7.dp)
                                        .clip(ContinuousRoundedRectangle(4.dp))
                                        .background(statusColor),
                                )
                            }

                            // 3 项核心结论
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ContinuousRoundedRectangle(14.dp))
                                    .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                HeroMetricItem(
                                    label = "预计可用",
                                    value = estimatedDaysLeft?.let { "约 $it 天" } ?: "--",
                                    modifier = Modifier.weight(1f),
                                )
                                HeroMetricItem(
                                    label = "近7日均耗",
                                    value = avgDailyUsage?.let { String.format("%.1f 度/天", it) } ?: "--",
                                    modifier = Modifier.weight(1f),
                                )
                                HeroMetricItem(
                                    label = "最近更新",
                                    value = lastUpdatedLabel ?: "--",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // L2 洞察层：交互式趋势分析卡（剩余电量曲线 / 每日耗电柱状图 + 拖动查值）
                if (trendPoints.isNotEmpty()) {
                    item(key = "trend_chart") {
                        SmallTitle(text = "用电趋势分析")
                        ElectricityTrendChartCard(
                            balancePoints = trendPoints,
                            dailyUsagePoints = dailyUsagePoints,
                            selectedRange = trendRange,
                            selectedMode = chartMode,
                            onSelectRange = { trendRange = it },
                            onSelectMode = { chartMode = it },
                        )
                    }
                }

                // L3 明细层：可折叠分组历史账单（默认 5 条，按需展开）
                if (distinctHistory.isNotEmpty()) {
                    item(key = "history_group") {
                        SmallTitle(text = "历史电量账单")
                        val visibleItems = if (expandHistory) distinctHistory else distinctHistory.take(5)
                        val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
                        val dividerColor = NexioTheme.colorScheme.outline.copy(alpha = 0.14f)
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize(
                                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                                    ),
                            ) {
                                visibleItems.forEachIndexed { idx, (ts, value) ->
                                    val prevValue = distinctHistory.getOrNull(idx + 1)?.second
                                    val diff = prevValue?.let { value - it }
                                    val isRecharge = diff != null && diff > 0.5
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .semantics(mergeDescendants = true) {}
                                            .padding(horizontal = 16.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isRecharge) StatusGreen
                                                        else NexioTheme.colorScheme.primary.copy(alpha = 0.5f),
                                                    ),
                                            )
                                            Column {
                                                NexioText(
                                                    text = if (isRecharge) "电费充值" else "余额抄表",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = NexioTheme.colorScheme.onSurface,
                                                )
                                                NexioText(
                                                    text = timeFmt.format(Date(ts)),
                                                    style = TextStyle(
                                                        fontSize = 11.sp,
                                                        fontFeatureSettings = TabularNumberFontFeature,
                                                    ),
                                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                                )
                                            }
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            if (diff != null && abs(diff) >= 0.01) {
                                                val badgeColor = if (diff > 0) StatusGreen else NexioTheme.colorScheme.onSurfaceVariantSummary
                                                Box(
                                                    modifier = Modifier
                                                        .clip(ContinuousRoundedRectangle(8.dp))
                                                        .background(
                                                            if (diff > 0) StatusGreen.copy(alpha = 0.14f)
                                                            else NexioTheme.colorScheme.surfaceContainerHigh,
                                                        )
                                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                                ) {
                                                    NexioText(
                                                        text = String.format("%+.2f", diff),
                                                        style = TextStyle(
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            fontFeatureSettings = TabularNumberFontFeature,
                                                        ),
                                                        color = badgeColor,
                                                    )
                                                }
                                            }
                                            NexioText(
                                                text = String.format("%.2f 度", value),
                                                style = NexioTheme.textStyles.body1.copy(
                                                    fontFeatureSettings = TabularNumberFontFeature,
                                                ),
                                                fontWeight = FontWeight.SemiBold,
                                                color = NexioTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                    if (idx < visibleItems.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .height(0.5.dp)
                                                .background(dividerColor),
                                        )
                                    }
                                }

                                if (distinctHistory.size > 5) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                            .height(0.5.dp)
                                            .background(dividerColor),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { expandHistory = !expandHistory }
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = if (expandHistory) "收起历史记录" else "展开全部 ${distinctHistory.size} 条记录",
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            color = NexioTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }
            } else {
                // 未绑定 / 更换宿舍向导卡
                item(key = "config_card") {
                    SmallTitle(text = if (state.isConfigured) "更换绑定宿舍" else "绑定宿舍")
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (state.campuses.isEmpty()) {
                                NexioText(
                                    text = "通过统一身份认证拉取校区、楼栋与房间列表，绑定后即可自动记录每日用电趋势。",
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = if (state.isLoadingLocations) "正在加载校区..." else "通过统一门户加载宿舍列表",
                                    onClick = { viewModel.loginAndLoadCampuses() },
                                    enabled = !state.isLoadingLocations,
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                OverlayDropdownMenu(
                                    title = "校区",
                                    entry = DropdownEntry(
                                        items = state.campuses.map { c ->
                                            DropdownItem(
                                                text = c.name,
                                                selected = state.selectedCampus?.value == c.value,
                                                onClick = { viewModel.selectCampus(c) },
                                            )
                                        },
                                    ),
                                )
                                if (state.buildings.isNotEmpty()) {
                                    OverlayDropdownMenu(
                                        title = "楼栋",
                                        entry = DropdownEntry(
                                            items = state.buildings.map { b ->
                                                DropdownItem(
                                                    text = b.name,
                                                    selected = state.selectedBuilding?.value == b.value,
                                                    onClick = { viewModel.selectBuilding(b) },
                                                )
                                            },
                                        ),
                                    )
                                }
                                if (state.rooms.isNotEmpty()) {
                                    OverlayDropdownMenu(
                                        title = "房间",
                                        entry = DropdownEntry(
                                            items = state.rooms.map { r ->
                                                DropdownItem(
                                                    text = r.name,
                                                    selected = state.selectedRoom?.value == r.value,
                                                    onClick = { viewModel.selectRoom(r) },
                                                )
                                            },
                                        ),
                                    )
                                }
                                NexioTextButton(
                                    text = if (state.isLoading) "查询中..." else "保存并查询电费",
                                    onClick = { viewModel.saveAndQuery() },
                                    enabled = state.selectedRoom != null && !state.isLoading,
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun HeroMetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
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
            color = NexioTheme.colorScheme.onSurface,
        )
        NexioText(
            text = label,
            fontSize = 11.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun ElectricityTrendChartCard(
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
    val dateFmt = remember { SimpleDateFormat("MM-dd", Locale.getDefault()) }
    val segmentShape = remember { ContinuousRoundedRectangle(11.dp) }
    val segmentItemShape = remember { ContinuousRoundedRectangle(8.dp) }

    // 拖动/点按查值索引（null = 未选中，展示区间汇总）
    var scrubbedIndex by remember(selectedMode, selectedRange, balancePoints.size) {
        mutableStateOf<Int?>(null)
    }

    val isUsageMode = selectedMode == ElectricityChartMode.DAILY_USAGE && dailyUsagePoints.isNotEmpty()
    val pointCount = if (isUsageMode) dailyUsagePoints.size else balancePoints.size

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部双维度紧凑切换器：左侧 视图模式（剩余电量/每日耗电），右侧 区间（7天/30天）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1.25f)
                        .clip(segmentShape)
                        .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    ElectricityChartMode.entries.forEach { mode ->
                        val selected = selectedMode == mode
                        val segBg by animateColorAsState(
                            targetValue = if (selected) surfaceColor else Color.Transparent,
                            animationSpec = tween(160),
                            label = "modeSegBg",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(segmentItemShape)
                                .background(segBg)
                                .clickable {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        onSelectMode(mode)
                                    }
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = mode.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(0.95f)
                        .clip(segmentShape)
                        .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    ElectricityTrendRange.entries.forEach { range ->
                        val selected = selectedRange == range
                        val segBg by animateColorAsState(
                            targetValue = if (selected) surfaceColor else Color.Transparent,
                            animationSpec = tween(160),
                            label = "rangeSegBg",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(segmentItemShape)
                                .background(segBg)
                                .clickable {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        onSelectRange(range)
                                    }
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = stringResource(range.labelRes),
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            // 顶部信息栏：拖动查值时实时显示选中点详情，松手显示区间三项汇总
            val activeIdx = scrubbedIndex?.coerceIn(0, (pointCount - 1).coerceAtLeast(0))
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
                            text = "${dateFmt.format(Date(pt.time))}  日耗电",
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = String.format("%.2f 度（余 %.1f）", pt.usedKwh, pt.endBalance),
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
                            text = dateFmt.format(Date(pt.time)) + if (pt.isRecharge) " · 含充值" else " · 剩余电量",
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = if (pt.isRecharge) StatusGreen else NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = String.format("%.2f 度", pt.balance),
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
                val totalUsed = dailyUsagePoints.sumOf { it.usedKwh }
                val peakUsed = dailyUsagePoints.maxOf { it.usedKwh }
                val avgUsed = totalUsed / dailyUsagePoints.size.coerceAtLeast(1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrendStatTile("区间总耗", String.format("%.1f 度", totalUsed), Modifier.weight(1f))
                    TrendStatTile("单日峰值", String.format("%.1f 度", peakUsed), Modifier.weight(1f))
                    TrendStatTile("日均耗电", String.format("%.1f 度", avgUsed), Modifier.weight(1f))
                }
            } else {
                val minVal = balancePoints.minOf { it.balance }
                val maxVal = balancePoints.maxOf { it.balance }
                val delta = if (balancePoints.size >= 2) balancePoints.last().balance - balancePoints.first().balance else 0.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrendStatTile("区间最高", String.format("%.1f 度", maxVal), Modifier.weight(1f))
                    TrendStatTile("区间最低", String.format("%.1f 度", minVal), Modifier.weight(1f))
                    TrendStatTile(
                        label = "区间净变化",
                        value = String.format("%+.1f 度", delta),
                        modifier = Modifier.weight(1f),
                        valueColor = if (delta > 0.05) StatusGreen else NexioTheme.colorScheme.onSurface,
                    )
                }
            }

            // 图表画布（支持点击与左右拖动 Scrubbing 查值）
            val yMax = if (isUsageMode) {
                dailyUsagePoints.maxOf { it.usedKwh }.coerceAtLeast(1.0)
            } else {
                balancePoints.maxOf { it.balance }
            }
            val yMin = if (isUsageMode) 0.0 else balancePoints.minOf { it.balance }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .padding(end = 8.dp, top = 8.dp, bottom = 8.dp)
                        .height(156.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                ) {
                    NexioText(
                        text = String.format("%.0f", yMax),
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f),
                    )
                    NexioText(
                        text = String.format("%.0f", (yMax + yMin) / 2.0),
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f),
                    )
                    NexioText(
                        text = String.format("%.0f", yMin),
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

            // X 轴日期标签 + 交互提示
            val xTimes = if (isUsageMode) dailyUsagePoints.map { it.time } else balancePoints.map { it.time }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (xTimes.isNotEmpty()) {
                    NexioText(
                        text = dateFmt.format(Date(xTimes.first())),
                        style = NexioTheme.textStyles.footnote1.copy(
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (xTimes.size >= 3) {
                        NexioText(
                            text = dateFmt.format(Date(xTimes[xTimes.size / 2])),
                            style = NexioTheme.textStyles.footnote1.copy(
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (xTimes.size > 1) {
                        NexioText(
                            text = dateFmt.format(Date(xTimes.last())),
                            style = NexioTheme.textStyles.footnote1.copy(
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendStatTile(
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
