package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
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
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.booking.data.BookingDayPeriod
import com.wild0408.nanxinshiguang.feature.booking.data.BookingEventDetail
import com.wild0408.nanxinshiguang.feature.booking.data.BookingResourceSlots
import com.wild0408.nanxinshiguang.feature.booking.data.BookingSlotSelection
import com.wild0408.nanxinshiguang.feature.booking.data.BookingSpaceResource
import com.wild0408.nanxinshiguang.feature.booking.data.BookingTimeSlot
import com.wild0408.nanxinshiguang.feature.booking.data.BookingTimeSlotGroup
import com.wild0408.nanxinshiguang.feature.booking.data.CampusBookingAggregator
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimeSlotGroupCard(
    group: BookingTimeSlotGroup,
    detail: BookingEventDetail,
    selectedDate: String,
    onSlotClick: (BookingSlotSelection) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val quickPick = group.availableCourts.firstOrNull()

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = group.displayTimeRange,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .clip(ContinuousCapsule)
                            .background(BookingGreen.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        NexioText(
                            text = "余 ${group.availableCount} 场",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BookingGreen,
                        )
                    }
                }

                if (detail.canDirectBook && quickPick != null && group.availableCount > 1) {
                    NexioText(
                        text = "任选一场 ›",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(8.dp))
                            .clickable {
                                onSlotClick(
                                    BookingSlotSelection(
                                        eventId = detail.id,
                                        eventName = detail.name,
                                        resourceId = quickPick.resourceId,
                                        resourceName = quickPick.resourceName,
                                        date = selectedDate,
                                        slot = quickPick.slot,
                                    ),
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                group.availableCourts.forEach { option ->
                    val pillBg = if (detail.canDirectBook) primary.copy(alpha = 0.10f)
                    else BookingGreen.copy(alpha = 0.10f)
                    val pillBorder = if (detail.canDirectBook) primary.copy(alpha = 0.34f)
                    else BookingGreen.copy(alpha = 0.30f)
                    val pillFg = if (detail.canDirectBook) primary else BookingGreen

                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(10.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, ContinuousRoundedRectangle(10.dp))
                            .then(
                                if (detail.canDirectBook) {
                                    Modifier.pressSpringClickable(pressedScale = 0.94f) {
                                        onSlotClick(
                                            BookingSlotSelection(
                                                eventId = detail.id,
                                                eventName = detail.name,
                                                resourceId = option.resourceId,
                                                resourceName = option.resourceName,
                                                date = selectedDate,
                                                slot = option.slot,
                                            ),
                                        )
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        NexioText(
                            text = option.resourceName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillFg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun UnavailableCollapseBar(
    expanded: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexioText(
            text = label,
            fontSize = 12.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = if (expanded) "收起 ▲" else "展开 ▼",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
internal fun UnavailableSlotGroupsCard(groups: List<BookingTimeSlotGroup>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { group ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = group.displayTimeRange,
                        fontSize = 13.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = group.unavailableStatusLabel,
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CourtSlotsCard(
    court: BookingResourceSlots,
    detail: BookingEventDetail,
    selectedDate: String,
    selectedPeriod: BookingDayPeriod,
    onlyAvailableSlots: Boolean,
    onSlotClick: (BookingSlotSelection) -> Unit,
) {
    val visibleSlots = remember(court.slots, selectedPeriod, onlyAvailableSlots) {
        val byPeriod = CampusBookingAggregator.filterSlotsByPeriod(court.slots, selectedPeriod)
        if (onlyAvailableSlots) byPeriod.filter { it.isAvailable } else byPeriod
    }
    val availableInView = remember(court.slots, selectedPeriod) {
        CampusBookingAggregator.filterSlotsByPeriod(court.slots, selectedPeriod).count { it.isAvailable }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = court.name,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = if (availableInView > 0) "余 $availableInView 时段" else "已约满",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (availableInView > 0) BookingGreen
                    else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            if (visibleSlots.isEmpty()) {
                NexioText(
                    text = "该时间段暂无可约槽位",
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleSlots.chunked(2).forEach { rowSlots ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowSlots.forEach { slot ->
                                SlotTile(
                                    slot = slot,
                                    canDirectBook = detail.canDirectBook,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSlotClick(
                                            BookingSlotSelection(
                                                eventId = detail.id,
                                                eventName = detail.name,
                                                resourceId = court.id,
                                                resourceName = court.name,
                                                date = selectedDate,
                                                slot = slot,
                                            ),
                                        )
                                    },
                                )
                            }
                            if (rowSlots.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpaceResourceCard(
    space: BookingSpaceResource,
    detail: BookingEventDetail,
    selectedDate: String,
    selectedPeriod: BookingDayPeriod,
    onSlotClick: (BookingSlotSelection) -> Unit,
) {
    val filteredSlots = remember(space.slots, selectedPeriod) {
        CampusBookingAggregator.filterSlotsByPeriod(space.slots, selectedPeriod)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = space.name,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (space.capacity > 0) {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(8.dp))
                            .background(NexioTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        NexioText(
                            text = "容纳 ${space.capacity} 人",
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            val meta = listOfNotNull(
                space.address.takeIf { it.isNotBlank() },
                space.owner.takeIf { it.isNotBlank() }?.let { "负责人 $it" },
                space.contacts.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                NexioText(
                    text = meta,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            if (space.properties.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    space.properties.forEach { prop ->
                        Box(
                            modifier = Modifier
                                .clip(ContinuousRoundedRectangle(6.dp))
                                .background(NexioTheme.colorScheme.primary.copy(alpha = 0.09f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            NexioText(
                                text = prop,
                                fontSize = 11.sp,
                                color = NexioTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (filteredSlots.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredSlots.chunked(2).forEach { rowSlots ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowSlots.forEach { slot ->
                                SlotTile(
                                    slot = slot,
                                    canDirectBook = detail.canDirectBook,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSlotClick(
                                            BookingSlotSelection(
                                                eventId = detail.id,
                                                eventName = detail.name,
                                                resourceId = space.id,
                                                resourceName = space.name,
                                                date = selectedDate,
                                                slot = slot,
                                            ),
                                        )
                                    },
                                )
                            }
                            if (rowSlots.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotTile(
    slot: BookingTimeSlot,
    canDirectBook: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val clickable = slot.isAvailable && canDirectBook
    val bgColor = when {
        clickable -> primary.copy(alpha = 0.10f)
        slot.isAvailable -> BookingGreen.copy(alpha = 0.09f)
        else -> NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
    }
    val borderColor = when {
        clickable -> primary.copy(alpha = 0.35f)
        slot.isAvailable -> BookingGreen.copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    val titleColor = when {
        clickable -> primary
        slot.isAvailable -> BookingGreen
        else -> NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f)
    }
    val subLabel = when {
        clickable -> "可预约"
        slot.isAvailable -> "空闲"
        else -> slot.unavailableLabel
    }

    Column(
        modifier = modifier
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, ContinuousRoundedRectangle(12.dp))
            .then(
                if (clickable) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = slot.displayTimeRange,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        NexioText(
            text = subLabel,
            fontSize = 11.sp,
            color = titleColor.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
