package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun QuickDeleteScreen(
    onBack: () -> Unit,
    viewModel: QuickDeleteViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let {
            ToastManager.show(AppStrings.get(it.resource, *it.args.toTypedArray()))
            viewModel.resetMessages()
        }
        uiState.successMessage?.let {
            ToastManager.show(AppStrings.get(it.resource, *it.args.toTypedArray()))
            viewModel.resetMessages()
        }
    }

    val previews = remember(uiState.affectedCourses) {
        uiState.affectedCourses.map { item ->
            val c = item.courseWithWeeks.course
            QuickDeletePreviewItem(
                key = "${c.id}_${item.targetWeek}",
                courseName = c.name,
                targetWeek = item.targetWeek,
                day = c.day,
                startSection = c.startSection ?: 1,
                endSection = c.endSection ?: 1,
            )
        }
    }

    QuickDeleteContent(
        state = QuickDeleteContentState(
            selectedDays = uiState.selectedDays,
            selectedWeeks = uiState.selectedWeeks,
            affectedCourses = previews,
            isLoading = uiState.isLoading,
        ),
        actions = remember(viewModel) {
            QuickDeleteContentActions(
                onToggleDay = viewModel::toggleDay,
                onSelectAllDays = viewModel::selectAllDays,
                onClearFilters = viewModel::clearWeeksAndDays,
                onToggleWeek = viewModel::toggleWeek,
                onExecuteDelete = viewModel::executeDelete,
            )
        },
        onBack = onBack,
    )
}
