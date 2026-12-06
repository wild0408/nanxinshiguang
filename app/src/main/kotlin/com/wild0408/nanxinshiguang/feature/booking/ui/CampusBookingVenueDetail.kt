package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.feature.booking.data.BookingDayPeriod
import com.wild0408.nanxinshiguang.feature.booking.data.BookingSlotSelection
import com.wild0408.nanxinshiguang.feature.booking.data.CampusBookingAggregator
import com.wild0408.nanxinshiguang.feature.booking.data.VenueViewMode
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable

// ---------------------------------------------------------------------------
// 场馆详情页：日期条贴顶 → 单行规则条 → 时段/视角筛选 → 空余时段优先展示
// ---------------------------------------------------------------------------

internal fun LazyListScope.venueDetailItems(
    uiState: CampusBookingUiState,
    onSelectDate: (String) -> Unit,
    onSelectViewMode: (VenueViewMode) -> Unit,
    onSelectPeriod: (BookingDayPeriod) -> Unit,
    onToggleShowUnavailable: () -> Unit,
    onOpenRulesSheet: () -> Unit,
    onSlotClick: (BookingSlotSelection) -> Unit,
    onRetry: () -> Unit,
) {
    if (uiState.venueLoading) {
        item(key = "venue_loading") {
            StatusInfoCard(
                title = "正在加载实时余量…",
                subtitle = "正在拉取开放日期与各时段空余场地",
            )
        }
        return
    }

    if (!uiState.venueError.isNullOrBlank() && uiState.venueSnapshot == null) {
        item(key = "venue_error") {
            ErrorRetryCard(
                message = uiState.venueError,
                onRetry = onRetry,
            )
        }
        return
    }

    val snapshot = uiState.venueSnapshot ?: return
    val detail = snapshot.detail

    // 1. 日期切换条直接贴顶（用户第一时间选日期、看余量）
    if (snapshot.visibleDates.isNotEmpty()) {
        item(key = "venue_date_strip") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(snapshot.visibleDates, key = { it }) { date ->
                    DateChip(
                        date = date,
                        selected = snapshot.selectedDate == date,
                        availableCount = uiState.dayAvailableCounts[date],
                        onClick = { onSelectDate(date) },
                    )
                }
            }
        }
    }

    // 2. 紧凑单行规则与须知条（释放首屏空间，点开看完整内容）
    item(key = "venue_compact_rules_strip") {
        CompactRulesStrip(
            summary = snapshot.compactRuleSummary,
            canDirectBook = detail.canDirectBook,
            onClick = onOpenRulesSheet,
        )
    }

    // 3. 仅在受限时展示紧凑提醒
    detail.restrictionNotice?.let { notice ->
        item(key = "venue_restriction_notice") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BookingAmber.copy(alpha = 0.12f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    NexioText(
                        text = notice,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = BookingAmber,
                    )
                }
            }
        }
    }

    if (!uiState.venueError.isNullOrBlank()) {
        item(key = "venue_day_error") {
            ErrorRetryCard(
                message = uiState.venueError,
                onRetry = onRetry,
            )
        }
    }

    if (uiState.venueDayLoading) {
        item(key = "venue_day_loading") {
            StatusInfoCard(
                title = "正在刷新当天空余时段…",
                subtitle = "请稍候",
            )
        }
        return
    }

    val dayData = snapshot.dayData
    if (dayData == null) {
        item(key = "venue_no_dates") {
            StatusInfoCard(
                title = "当前暂无开放预约日期",
                subtitle = "该场馆可能暂未放号或休馆中，可稍后刷新查看",
            )
        }
        return
    }

    // 4. 若当日 0 余量且有下一天，主动展示一键跳到下一天引导卡
    val nextDate = snapshot.visibleDates.firstOrNull { it != snapshot.selectedDate }
    if (dayData.totalAvailableCount == 0 && !nextDate.isNullOrBlank()) {
        val nextCount = uiState.dayAvailableCounts[nextDate]
        item(key = "next_day_shortcut") {
            NextDayShortcutBanner(
                currentDate = dayData.date,
                nextDate = nextDate,
                nextAvailableCount = nextCount,
                onSwitchToNext = { onSelectDate(nextDate) },
            )
        }
    }

    if (dayData.bookWay == 1) {
        // 空间预约：同样优先按时段过滤 + 有空余排最前
        val sortedSpaces = CampusBookingAggregator.sortSpacesByAvailability(
            spaces = dayData.spaceResources,
            period = uiState.selectedPeriod,
        )
        item(key = "space_period_bar") {
            PeriodFilterBar(
                selectedPeriod = uiState.selectedPeriod,
                availableSummary = "可约 ${dayData.totalAvailableCount} 时段",
                onSelectPeriod = onSelectPeriod,
            )
        }
        if (sortedSpaces.isEmpty()) {
            item(key = "space_empty") {
                StatusInfoCard(
                    title = "当天暂无可用空间",
                    subtitle = "可切换上方日期查看其他开放日",
                )
            }
        } else {
            items(sortedSpaces, key = { it.id }) { space ->
                SpaceResourceCard(
                    space = space,
                    detail = detail,
                    selectedDate = dayData.date,
                    selectedPeriod = uiState.selectedPeriod,
                    onSlotClick = onSlotClick,
                )
            }
        }
        return
    }

    // 5. 体育/球类场馆（bookWay == 2）：默认「按时段看空场」，一键切换「按场地看」
    val allCourts = dayData.courtResources
    if (allCourts.isEmpty()) {
        item(key = "court_empty") {
            StatusInfoCard(
                title = "当天暂无开放时段",
                subtitle = "可能尚未到放号时间或当日休馆，可切换上方日期查看",
            )
        }
        return
    }

    item(key = "venue_controls_bar") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewModeToggle(
                    mode = uiState.venueViewMode,
                    onSelectMode = onSelectViewMode,
                )
                val countColor = if (dayData.totalAvailableCount > 0) BookingGreen
                else NexioTheme.colorScheme.onSurfaceVariantSummary
                NexioText(
                    text = if (dayData.totalAvailableCount > 0) "共 ${dayData.totalAvailableCount} 个空余" else "当日已满",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = countColor,
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BookingDayPeriod.entries, key = { it.name }) { period ->
                    BookingFilterPill(
                        text = period.label,
                        selected = uiState.selectedPeriod == period,
                        onClick = { onSelectPeriod(period) },
                    )
                }
            }
        }
    }

    when (uiState.venueViewMode) {
        VenueViewMode.BY_TIME -> {
            val allGroups = CampusBookingAggregator.groupByTimeSlot(allCourts)
            val periodGroups = if (uiState.selectedPeriod == BookingDayPeriod.ALL) {
                allGroups
            } else {
                allGroups.filter { it.period == uiState.selectedPeriod }
            }
            val availableGroups = periodGroups.filter { it.hasAvailable }
            val unavailableGroups = periodGroups.filterNot { it.hasAvailable }

            if (availableGroups.isEmpty()) {
                item(key = "time_no_available") {
                    StatusInfoCard(
                        title = if (uiState.selectedPeriod == BookingDayPeriod.ALL) "当天暂无空余时段"
                        else "${uiState.selectedPeriod.label}暂无空余时段",
                        subtitle = if (uiState.selectedPeriod != BookingDayPeriod.ALL) {
                            "可切回「全部」或切换日期查看其他可约时段"
                        } else {
                            "可展开下方已过/已约满时段确认，或切换上方日期查看"
                        },
                    )
                }
            } else {
                items(availableGroups, key = { "${dayData.date}_avail_${it.slotKey}" }) { group ->
                    TimeSlotGroupCard(
                        group = group,
                        detail = detail,
                        selectedDate = dayData.date,
                        onSlotClick = onSlotClick,
                    )
                }
            }

            if (unavailableGroups.isNotEmpty()) {
                item(key = "toggle_unavailable_slots") {
                    UnavailableCollapseBar(
                        expanded = uiState.showUnavailableSlots,
                        label = "已过 / 已约满时段（${unavailableGroups.size} 个）",
                        onClick = onToggleShowUnavailable,
                    )
                }
                if (uiState.showUnavailableSlots) {
                    item(key = "unavailable_slots_grid") {
                        UnavailableSlotGroupsCard(groups = unavailableGroups)
                    }
                }
            }
        }

        VenueViewMode.BY_COURT -> {
            val sortedCourts = CampusBookingAggregator.sortCourtsByAvailability(allCourts)
            val availableCourts = sortedCourts.filter { court ->
                CampusBookingAggregator.filterSlotsByPeriod(court.slots, uiState.selectedPeriod)
                    .any { it.isAvailable }
            }
            val unavailableCourts = sortedCourts.filterNot { court ->
                CampusBookingAggregator.filterSlotsByPeriod(court.slots, uiState.selectedPeriod)
                    .any { it.isAvailable }
            }

            if (availableCourts.isEmpty()) {
                item(key = "court_no_available") {
                    StatusInfoCard(
                        title = if (uiState.selectedPeriod == BookingDayPeriod.ALL) "当天暂无空余场地"
                        else "${uiState.selectedPeriod.label}暂无空余场地",
                        subtitle = "可切回「全部」或切换上方日期查看",
                    )
                }
            } else {
                items(availableCourts, key = { "${dayData.date}_court_${it.id}" }) { court ->
                    CourtSlotsCard(
                        court = court,
                        detail = detail,
                        selectedDate = dayData.date,
                        selectedPeriod = uiState.selectedPeriod,
                        onlyAvailableSlots = !uiState.showUnavailableSlots,
                        onSlotClick = onSlotClick,
                    )
                }
            }

            if (unavailableCourts.isNotEmpty()) {
                item(key = "toggle_unavailable_courts") {
                    UnavailableCollapseBar(
                        expanded = uiState.showUnavailableSlots,
                        label = "无空余场地（${unavailableCourts.size} 片）",
                        onClick = onToggleShowUnavailable,
                    )
                }
                if (uiState.showUnavailableSlots) {
                    items(unavailableCourts, key = { "${dayData.date}_full_${it.id}" }) { court ->
                        CourtSlotsCard(
                            court = court,
                            detail = detail,
                            selectedDate = dayData.date,
                            selectedPeriod = uiState.selectedPeriod,
                            onlyAvailableSlots = false,
                            onSlotClick = onSlotClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRulesStrip(
    summary: String,
    canDirectBook: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.985f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (canDirectBook) BookingGreen else BookingAmber),
            )
            NexioText(
                text = summary,
                modifier = Modifier.weight(1f),
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            NexioText(
                text = "规则与须知",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.primary,
            )
            NexioIcon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = NexioTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun NextDayShortcutBanner(
    currentDate: String,
    nextDate: String,
    nextAvailableCount: Int?,
    onSwitchToNext: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val (_, curLabel) = remember(currentDate) { splitDateLabel(currentDate) }
    val (_, nextLabel) = remember(nextDate) { splitDateLabel(nextDate) }
    val actionText = when {
        nextAvailableCount != null && nextAvailableCount > 0 -> "查看$nextLabel（余 $nextAvailableCount 个）"
        else -> "查看$nextLabel"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.98f, onClick = onSwitchToNext),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(primary.copy(alpha = 0.10f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = "${curLabel}已无空余场地",
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = if (nextAvailableCount != null && nextAvailableCount > 0) {
                        "${nextLabel}还有 $nextAvailableCount 个可约时段，点击直达"
                    } else {
                        "一键切换到${nextLabel}查看空余场地"
                    },
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(primary)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            ) {
                NexioText(
                    text = actionText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun ViewModeToggle(
    mode: VenueViewMode,
    onSelectMode: (VenueViewMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NexioTheme.colorScheme.secondaryContainer)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        VenueViewMode.entries.forEach { item ->
            val selected = mode == item
            val bg by animateColorAsState(
                targetValue = if (selected) NexioTheme.colorScheme.surface else Color.Transparent,
                label = "viewModeBg",
            )
            val fg by animateColorAsState(
                targetValue = if (selected) NexioTheme.colorScheme.onSurface
                else NexioTheme.colorScheme.onSurfaceVariantSummary,
                label = "viewModeFg",
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .clickable { onSelectMode(item) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                NexioText(
                    text = item.label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                )
            }
        }
    }
}

@Composable
private fun PeriodFilterBar(
    selectedPeriod: BookingDayPeriod,
    availableSummary: String,
    onSelectPeriod: (BookingDayPeriod) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallTitle(text = "按时段筛选")
            NexioText(
                text = availableSummary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = BookingGreen,
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BookingDayPeriod.entries, key = { it.name }) { period ->
                BookingFilterPill(
                    text = period.label,
                    selected = selectedPeriod == period,
                    onClick = { onSelectPeriod(period) },
                )
            }
        }
    }
}

@Composable
private fun DateChip(
    date: String,
    selected: Boolean,
    availableCount: Int?,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.primary
        else NexioTheme.colorScheme.secondaryContainer,
        label = "dateChipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.onPrimary
        else NexioTheme.colorScheme.onSurface,
        label = "dateChipFg",
    )
    val subFg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
        else NexioTheme.colorScheme.onSurfaceVariantSummary,
        label = "dateChipSubFg",
    )
    val (shortDate, dayLabel) = remember(date) { splitDateLabel(date) }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = dayLabel,
            fontSize = 11.sp,
            color = subFg,
        )
        NexioText(
            text = shortDate,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
        )
        if (availableCount != null) {
            val countColor = when {
                selected -> NexioTheme.colorScheme.onPrimary
                availableCount > 0 -> BookingGreen
                else -> NexioTheme.colorScheme.onSurfaceVariantSummary
            }
            NexioText(
                text = if (availableCount > 0) "余 $availableCount" else "已满",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = countColor,
            )
        }
    }
}
