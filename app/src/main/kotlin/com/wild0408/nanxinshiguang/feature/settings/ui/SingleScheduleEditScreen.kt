package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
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

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onBack()
    }

    LaunchedEffect(uiState.errorMsg) {
        uiState.errorMsg?.let {
            ToastManager.show(it)
            viewModel.clearError()
        }
    }

    val sharedSlots = remember(uiState.slots) {
        uiState.slots.map { ScheduleTimeSlotModel(it.number, it.startTime, it.endTime) }
    }

    SingleScheduleEditContent(
        isNew = tableId == null,
        name = uiState.name,
        initialSlots = sharedSlots,
        isDataLoaded = uiState.isDataLoaded,
        defaultClassDuration = uiState.defaultClassDuration,
        defaultBreakDuration = uiState.defaultBreakDuration,
        onNameChange = viewModel::onNameChange,
        onSave = { newName, slots ->
            val targetTableId = uiState.slots.firstOrNull()?.timeTableId ?: tableId.orEmpty()
            viewModel.saveWithData(
                newName = newName,
                slots = slots.map {
                    TimeSlot(
                        timeTableId = targetTableId,
                        number = it.number,
                        startTime = it.startTime,
                        endTime = it.endTime,
                    )
                },
                classDuration = uiState.defaultClassDuration,
                breakDuration = uiState.defaultBreakDuration,
            )
        },
        onBack = onBack,
    )
}
