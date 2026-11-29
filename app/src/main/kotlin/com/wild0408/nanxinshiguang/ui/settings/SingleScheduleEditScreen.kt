package com.wild0408.nanxinshiguang.ui.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.data.db.main.TimeSlot
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.NexioTimeRangePickerDialog
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.time.SingleScheduleEditViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun SingleScheduleEditScreen(
    tableId: String?,
    isPublic: Boolean,
    copyFromId: String?,
    onBack: () -> Unit,
    viewModel: SingleScheduleEditViewModel = koinViewModel(parameters = { parametersOf(tableId, isPublic, copyFromId) }),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val editableSlots = remember { mutableStateListOf<TimeSlot>() }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(uiState.isDataLoaded) {
        if (uiState.isDataLoaded && editableSlots.isEmpty()) {
            editableSlots.addAll(uiState.slots)
        }
    }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onBack()
    }

    LaunchedEffect(uiState.errorMsg) {
        uiState.errorMsg?.let {
            ToastManager.show(it)
            viewModel.clearError()
        }
    }

    DocumentPageScaffold(
        title = if (tableId == null) "新建作息方案" else "编辑作息方案",
        onBack = onBack,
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "name_card") {
                SmallTitle(text = "方案名称")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        TextField(
                            value = uiState.name,
                            onValueChange = viewModel::onNameChange,
                            label = "作息方案名称",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "slots_title") {
                SmallTitle(text = "节次时间表（共 ${editableSlots.size} 节 · 轻触滚轮调时）")
            }

            itemsIndexed(editableSlots, key = { idx, s -> "${s.number}_$idx" }) { idx, slot ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        )
                        .pressSpringClickable(
                            pressedScale = 0.985f,
                            hapticOnClick = true,
                            onClick = { editingIndex = idx },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        NexioText(
                            text = "第 ${slot.number} 节",
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(NexioTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            NexioText(
                                text = "${slot.startTime} - ${slot.endTime}",
                                style = NexioTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            item(key = "slot_ops") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NexioTextButton(
                        text = "新增一节",
                        onClick = {
                            val last = editableSlots.lastOrNull()
                            val nextNum = (last?.number ?: 0) + 1
                            val nextStart = addMinutes(last?.endTime ?: "08:00", uiState.defaultBreakDuration.coerceAtLeast(5))
                            val nextEnd = addMinutes(nextStart, uiState.defaultClassDuration.coerceAtLeast(30))
                            editableSlots.add(
                                TimeSlot(
                                    timeTableId = last?.timeTableId ?: tableId.orEmpty(),
                                    number = nextNum,
                                    startTime = nextStart,
                                    endTime = nextEnd,
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (editableSlots.size > 1) {
                        NexioTextButton(
                            text = "删除末节",
                            onClick = { editableSlots.removeAt(editableSlots.lastIndex) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item(key = "save_btn") {
                NexioTextButton(
                    text = "保存作息方案",
                    onClick = {
                        viewModel.saveWithData(
                            newName = uiState.name,
                            slots = editableSlots.toList(),
                            classDuration = uiState.defaultClassDuration,
                            breakDuration = uiState.defaultBreakDuration,
                        )
                    },
                    primary = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }
    }

    // 滚轮起止时间选择弹窗（OverlayDialog + NumberPicker）
    val targetIdx = editingIndex
    val targetSlot = targetIdx?.let { editableSlots.getOrNull(it) }
    NexioTimeRangePickerDialog(
        show = targetSlot != null,
        title = if (targetSlot != null) "第 ${targetSlot.number} 节时间" else "节次时间",
        initialStart = targetSlot?.startTime ?: "08:00",
        initialEnd = targetSlot?.endTime ?: "08:45",
        onConfirm = { newStart, newEnd ->
            if (targetIdx != null && targetSlot != null) {
                editableSlots[targetIdx] = targetSlot.copy(
                    startTime = newStart,
                    endTime = newEnd,
                )
            }
        },
        onDismiss = { editingIndex = null },
    )
}

private fun addMinutes(hhmm: String, deltaMinutes: Int): String {
    val parts = hhmm.split(":")
    if (parts.size != 2) return hhmm
    val h = parts[0].toIntOrNull() ?: return hhmm
    val m = parts[1].toIntOrNull() ?: return hhmm
    val total = (h * 60 + m + deltaMinutes).coerceIn(0, 23 * 60 + 59)
    return "${(total / 60).toString().padStart(2, '0')}:${(total % 60).toString().padStart(2, '0')}"
}
