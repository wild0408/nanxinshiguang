package com.wild0408.nanxinshiguang.ui.service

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.data.model.ClassroomOccupancy
import com.wild0408.nanxinshiguang.data.model.ClassroomPeriodGroup
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioDatePickerDialog
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.service.FreeClassroomViewModel
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

private val FreeGreen = Color(0xFF2E9E5B)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreeClassroomScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: FreeClassroomViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    val today = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
    val tomorrow = remember(today) { today.plus(1, DateTimeUnit.DAY) }

    DocumentPageScaffold(
        title = "空教室查询",
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = { if (!state.loadingBuildings && !state.loadingRooms) viewModel.refresh() },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = "刷新空教室",
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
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
                                text = "尚未绑定统一门户",
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = "绑定统一门户后即可按教学楼与时段查询实时空教室",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            NexioTextButton(
                                text = "前往绑定",
                                primary = true,
                                onClick = { onNavigate(Destination.PortalAccount) },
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
                                text = "今天",
                                selected = state.date == today,
                                onClick = { viewModel.selectDate(today) },
                            )
                            FilterPill(
                                text = "明天",
                                selected = state.date == tomorrow,
                                onClick = { viewModel.selectDate(tomorrow) },
                            )
                            FilterPill(
                                text = "${state.date.month.number}月${state.date.day}日" +
                                    (state.week?.let { " · 第${it}周" } ?: ""),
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
                                        onClick = { viewModel.selectBuilding(building) },
                                    )
                                }
                            }
                        }

                        // 大节筛选
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexioText(
                                text = "筛选空闲时段（可多选，不选展示全天状态）",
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
                                        onClick = { viewModel.togglePeriodGroup(idx) },
                                    )
                                }
                            }
                        }

                        // 楼层筛选
                        if (state.availableFloors.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "all_floors") {
                                    FilterPill(
                                        text = "全部楼层",
                                        selected = state.selectedFloor == null,
                                        onClick = { viewModel.selectFloor(null) },
                                    )
                                }
                                items(state.availableFloors, key = { it }) { floor ->
                                    FilterPill(
                                        text = "${floor}F",
                                        selected = state.selectedFloor == floor,
                                        onClick = { viewModel.selectFloor(floor) },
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
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = "正在查询教室占用状态...",
                                style = NexioTheme.textStyles.body2,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            } else {
                val filtered = state.filteredClassrooms
                item(key = "result_count") {
                    SmallTitle(
                        text = "${state.selectedBuilding?.name.orEmpty()} · 匹配 ${filtered.size} 间教室",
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
                                    text = "该筛选条件下暂无空闲教室，可尝试切换楼栋或时段",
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

    NexioDatePickerDialog(
        show = showDatePicker,
        title = "选择查询日期",
        initialDate = state.date,
        onConfirm = { viewModel.selectDate(it) },
        onDismiss = { showDatePicker = false },
    )
}

@Composable
private fun ClassroomStatusCard(
    room: ClassroomOccupancy,
    periodGroups: List<ClassroomPeriodGroup>,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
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
                val meta = buildString {
                    append("${room.floor}F")
                    if (room.seats > 0) append(" · ${room.seats}座")
                    if (room.roomType.isNotBlank()) append(" · ${room.roomType}")
                }
                NexioText(
                    text = meta,
                    style = NexioTheme.textStyles.footnote2,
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
                            .clip(RoundedCornerShape(8.dp))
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
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isFree) FreeGreen else NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f),
                            )
                            NexioText(
                                text = if (isFree) "空" else "占",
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
            .clip(RoundedCornerShape(10.dp))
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
            style = NexioTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
            maxLines = 1,
        )
    }
}
