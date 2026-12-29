package com.wild0408.nanxinshiguang.feature.electricity.ui

import com.wild0408.nanxinshiguang.uishared.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.wild0408.nanxinshiguang.uishared.resources.title_electricity_center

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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.core.ui.utils.formatMonthDayHourMinute
import com.wild0408.nanxinshiguang.feature.electricity.data.BalanceForecastEngine
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import kotlin.math.abs
import kotlin.math.roundToInt
import com.haooz.softglass.shape.ContinuousCapsule

internal val StatusGreen = Color(0xFF2E9E5B)
private val StatusAmber = Color(0xFFE08A1E)

@Composable
fun ElectricityCenterContent(
    state: ElectricityUiState,
    onBack: () -> Unit,
    onEditConfiguration: () -> Unit,
    onRefresh: () -> Unit,
    onLoginAndLoadCampuses: () -> Unit,
    onSelectCampus: (ElectricityLocation) -> Unit,
    onSelectBuilding: (ElectricityLocation) -> Unit,
    onSelectRoom: (ElectricityLocation) -> Unit,
    onSaveAndQuery: () -> Unit,
    lowThresholdKwh: Double = BalanceForecastEngine.DEFAULT_ELECTRICITY_THRESHOLD_KWH,
    onLowThresholdChanged: ((Double) -> Unit)? = null,
    onGoRecharge: (() -> Unit)? = null,
) {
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
    val forecast = remember(state.balance, state.history, lowThresholdKwh) {
        state.balance?.let { bal ->
            BalanceForecastEngine.forecastElectricity(
                currentBalanceKwh = bal,
                history = state.history,
                thresholdKwh = lowThresholdKwh,
            )
        }
    }
    val avgDailyUsage = forecast?.dailyUsageKwh
    val estimatedDaysLeft = forecast?.estimatedDaysRounded
    val lastUpdatedLabel = remember(state.history) {
        state.history.maxOfOrNull { it.first }?.let { ts ->
            formatMonthDayHourMinute(ts)
        }
    }

    DocumentPageScaffold(
        title = stringResource(Res.string.title_electricity_center),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            if (state.isConfigured && !state.editing) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { onEditConfiguration() },
                        backdrop = backdrop,
                        icon = NexioIcons.Edit,
                        contentDescription = "更换宿舍",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                    IconButton(
                        onClick = { onRefresh() },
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
            onRefresh = { if (state.isConfigured && !state.editing) onRefresh() },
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
                                            .clip(ContinuousCapsule)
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
                                    text = balance?.let { formatDecimal(it, 2) } ?: "--",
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
                                    value = avgDailyUsage?.let { "${formatDecimal(it, 1)} 度/天" } ?: "--",
                                    modifier = Modifier.weight(1f),
                                )
                                HeroMetricItem(
                                    label = "最近更新",
                                    value = lastUpdatedLabel ?: "--",
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            // 低电量 / 剩余天数预警条
                            if (forecast != null && (forecast.isLowBalance || forecast.isUrgentDaysLeft)) {
                                val alertTint = if (forecast.isUrgentDaysLeft || (balance ?: 0.0) < 10.0) {
                                    NexioTheme.colorScheme.error
                                } else {
                                    StatusAmber
                                }
                                val alertMsg = buildString {
                                    if (forecast.isLowBalance && lowThresholdKwh > 0.0) {
                                        append("已低于 ${formatDecimal(lowThresholdKwh, 0)} 度预警线")
                                    } else {
                                        append("电量告急")
                                    }
                                    estimatedDaysLeft?.let { append("，预计仅剩约 $it 天") }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ContinuousRoundedRectangle(12.dp))
                                        .background(alertTint.copy(alpha = 0.12f))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    NexioText(
                                        text = alertMsg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = alertTint,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (onGoRecharge != null) {
                                        NexioText(
                                            text = "去充值",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = alertTint,
                                            modifier = Modifier
                                                .clip(ContinuousCapsule)
                                                .background(alertTint.copy(alpha = 0.16f))
                                                .clickable(onClick = onGoRecharge)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            // 自定义低电量预警阈值快捷选择
                            if (onLowThresholdChanged != null) {
                                val presets = listOf(0.0 to "关闭", 10.0 to "10度", 15.0 to "15度", 20.0 to "20度", 30.0 to "30度")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    NexioText(
                                        text = "低电预警",
                                        fontSize = 11.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(end = 2.dp),
                                    )
                                    presets.forEach { (value, label) ->
                                        val selected = kotlin.math.abs(lowThresholdKwh - value) < 0.5
                                        Box(
                                            modifier = Modifier
                                                .clip(ContinuousCapsule)
                                                .background(
                                                    if (selected) NexioTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    else NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                                )
                                                .clickable { onLowThresholdChanged(value) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            NexioText(
                                                text = label,
                                                fontSize = 11.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                }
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
                                                    .clip(ContinuousCapsule)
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
                                                    text = formatMonthDayHourMinute(ts),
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
                                                        text = formatDecimal(diff, 2, signed = true),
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
                                                text = "${formatDecimal(value, 2)} 度",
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
                                    onClick = { onLoginAndLoadCampuses() },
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
                                                onClick = { onSelectCampus(c) },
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
                                                    onClick = { onSelectBuilding(b) },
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
                                                    onClick = { onSelectRoom(r) },
                                                )
                                            },
                                        ),
                                    )
                                }
                                NexioTextButton(
                                    text = if (state.isLoading) "查询中..." else "保存并查询电费",
                                    onClick = { onSaveAndQuery() },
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
