package com.wild0408.nanxinshiguang.feature.classroom.ui

import com.wild0408.nanxinshiguang.uishared.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.wild0408.nanxinshiguang.uishared.resources.classroom_all_floors
import com.wild0408.nanxinshiguang.uishared.resources.classroom_date_week_suffix
import com.wild0408.nanxinshiguang.uishared.resources.classroom_empty_hint
import com.wild0408.nanxinshiguang.uishared.resources.classroom_period_filter_hint
import com.wild0408.nanxinshiguang.uishared.resources.classroom_pick_date_title
import com.wild0408.nanxinshiguang.uishared.resources.classroom_refresh_a11y
import com.wild0408.nanxinshiguang.uishared.resources.classroom_result_count
import com.wild0408.nanxinshiguang.uishared.resources.classroom_seats_format
import com.wild0408.nanxinshiguang.uishared.resources.classroom_status_free
import com.wild0408.nanxinshiguang.uishared.resources.classroom_status_occupied
import com.wild0408.nanxinshiguang.uishared.resources.classroom_title
import com.wild0408.nanxinshiguang.uishared.resources.classroom_unbound_desc
import com.wild0408.nanxinshiguang.uishared.resources.date_format_month_day
import com.wild0408.nanxinshiguang.uishared.resources.exam_unbound_action
import com.wild0408.nanxinshiguang.uishared.resources.exam_unbound_title
import com.wild0408.nanxinshiguang.uishared.resources.service_day_today
import com.wild0408.nanxinshiguang.uishared.resources.service_day_tomorrow

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomOccupancy
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomPeriodGroup
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioDatePickerDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import com.haooz.softglass.shape.ContinuousRoundedRectangle

private val FreeGreen = Color(0xFF2E9E5B)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreeClassroomContent(
    state: FreeClassroomUiState,
    onSelectDate: (LocalDate) -> Unit,
    onSelectBuilding: (CampusBuilding) -> Unit,
    onTogglePeriodGroup: (Int) -> Unit,
    onSelectFloor: (Int?) -> Unit,
    onRefresh: () -> Unit,
    onOpenPortalAccount: () -> Unit,
    onBack: () -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val today = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
    val tomorrow = remember(today) { today.plus(1, DateTimeUnit.DAY) }

    DocumentPageScaffold(
        title = stringResource(Res.string.classroom_title),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = { if (!state.loadingBuildings && !state.loadingRooms) onRefresh() },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(Res.string.classroom_refresh_a11y),
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        NexioPullRefreshBox(
            isRefreshing = state.loadingBuildings || state.loadingRooms,
            onRefresh = { if (!state.loadingBuildings && !state.loadingRooms) onRefresh() },
            indicatorTopPadding = paddingValues.calculateTopPadding(),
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
                    bottom = paddingValues.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            if (state.notLoggedIn) {
                item(key = "not_logged_in") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioText(
                                text = stringResource(Res.string.exam_unbound_title),
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = stringResource(Res.string.classroom_unbound_desc),
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            NexioTextButton(
                                text = stringResource(Res.string.exam_unbound_action),
                                primary = true,
                                onClick = { onOpenPortalAccount() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                return@LazyColumn
            }

            // 1. 日期 + 教学楼 + 节次筛选主卡
            item(key = "filter_card") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 日期选择行
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterPill(
                                text = stringResource(Res.string.service_day_today),
                                selected = state.date == today,
                                onClick = { onSelectDate(today) },
                            )
                            FilterPill(
                                text = stringResource(Res.string.service_day_tomorrow),
                                selected = state.date == tomorrow,
                                onClick = { onSelectDate(tomorrow) },
                            )
                            val dateLabel = stringResource(Res.string.date_format_month_day, state.date.month.number, state.date.day)
                            val weekSuffix = state.week?.let { stringResource(Res.string.classroom_date_week_suffix, it) }.orEmpty()
                            FilterPill(
                                text = dateLabel + weekSuffix,
                                selected = state.date != today && state.date != tomorrow,
                                onClick = { showDatePicker = true },
                            )
                        }

                        // 教学楼横向选择条
                        if (state.buildings.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.buildings, key = { it.code }) { building ->
                                    FilterPill(
                                        text = building.name,
                                        selected = state.selectedBuilding?.code == building.code,
                                        onClick = { onSelectBuilding(building) },
                                    )
                                }
                            }
                        }

                        // 大节筛选
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexioText(
                                text = stringResource(Res.string.classroom_period_filter_hint),
                                style = NexioTheme.textStyles.footnote2,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.periodGroups.forEachIndexed { idx, group ->
                                    FilterPill(
                                        text = group.label,
                                        selected = idx in state.selectedPeriodGroupIndices,
                                        onClick = { onTogglePeriodGroup(idx) },
                                    )
                                }
                            }
                        }

                        // 楼层筛选
                        if (state.availableFloors.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "all_floors") {
                                    FilterPill(
                                        text = stringResource(Res.string.classroom_all_floors),
                                        selected = state.selectedFloor == null,
                                        onClick = { onSelectFloor(null) },
                                    )
                                }
                                items(state.availableFloors, key = { it }) { floor ->
                                    FilterPill(
                                        text = "${floor}F",
                                        selected = state.selectedFloor == floor,
                                        onClick = { onSelectFloor(floor) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!state.error.isNullOrBlank()) {
                item(key = "error") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        NexioText(
                            text = state.error.orEmpty(),
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else if (state.loadingBuildings || state.loadingRooms) {
                item(key = "loading") {
                    NexioSkeletonListCard(rows = 4)
                }
            } else {
                val filtered = state.filteredClassrooms
                item(key = "result_count") {
                    SmallTitle(
                        text = stringResource(
                            Res.string.classroom_result_count,
                            state.selectedBuilding?.name.orEmpty(),
                            filtered.size,
                        ),
                    )
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.classroom_empty_hint),
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.name }) { room ->
                        ClassroomStatusCard(
                            room = room,
                            periodGroups = state.periodGroups,
                        )
                    }
                }
            }
        }
        }
    }

    NexioDatePickerDialog(
        show = showDatePicker,
        title = stringResource(Res.string.classroom_pick_date_title),
        initialDate = state.date,
        onConfirm = { onSelectDate(it) },
        onDismiss = { showDatePicker = false },
    )
}

@Composable
private fun ClassroomStatusCard(
    room: ClassroomOccupancy,
    periodGroups: List<ClassroomPeriodGroup>,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = room.name,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val seatsSuffix = if (room.seats > 0) stringResource(Res.string.classroom_seats_format, room.seats) else ""
                val meta = buildString {
                    append("${room.floor}F")
                    append(seatsSuffix)
                    if (room.roomType.isNotBlank()) append(" · ${room.roomType}")
                }
                NexioText(
                    text = meta,
                    style = NexioTheme.textStyles.footnote2.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                periodGroups.forEach { group ->
                    val isFree = room.isFreeFor(group.periods.toList())
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(ContinuousRoundedRectangle(8.dp))
                            .background(
                                if (isFree) FreeGreen.copy(alpha = 0.14f)
                                else NexioTheme.colorScheme.surfaceContainer,
                            )
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            NexioText(
                                text = "${group.start}-${group.end}",
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                color = if (isFree) FreeGreen else NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f),
                            )
                            NexioText(
                                text = if (isFree) stringResource(Res.string.classroom_status_free) else stringResource(Res.string.classroom_status_occupied),
                                fontSize = 9.sp,
                                color = if (isFree) FreeGreen else NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.surfaceContainer,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "freeRoomPillBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "freeRoomPillFg",
    )
    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(ContinuousRoundedRectangle(10.dp))
            .background(bg)
            .pressSpringClickable(
                pressedScale = 0.94f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1.copy(
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
            maxLines = 1,
        )
    }
}
