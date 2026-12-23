package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TimeScheduleManagementScreen(
    onBack: () -> Unit,
    onEditSingleSchedule: (tableId: String?, isPublic: Boolean, copyFromId: String?) -> Unit,
    onEditComboSchedule: (comboId: String?, copyFromId: String?) -> Unit,
    viewModel: TimeScheduleManagementViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mappedItems = remember(uiState.items) {
        uiState.items.map { item ->
            TimeScheduleOptionItem(
                id = item.id,
                name = item.name,
                type = when (item.type) {
                    ScheduleType.EXCLUSIVE -> SharedScheduleType.EXCLUSIVE
                    ScheduleType.PUBLIC -> SharedScheduleType.PUBLIC
                    ScheduleType.COMBO -> SharedScheduleType.COMBO
                },
                isSelected = item.isSelected,
                isEditable = item.isEditable,
                createdAtFormatted = item.createdAtFormatted,
            )
        }
    }

    TimeScheduleManagementContent(
        items = mappedItems,
        onBindTimeSchedule = { option ->
            val rawType = when (option.type) {
                SharedScheduleType.EXCLUSIVE -> ScheduleType.EXCLUSIVE
                SharedScheduleType.PUBLIC -> ScheduleType.PUBLIC
                SharedScheduleType.COMBO -> ScheduleType.COMBO
            }
            uiState.items.firstOrNull { it.id == option.id && it.type == rawType }?.let { raw ->
                viewModel.bindTimeSchedule(raw)
            }
        },
        onEditSingleSchedule = onEditSingleSchedule,
        onEditComboSchedule = onEditComboSchedule,
        onBack = onBack,
    )
}
