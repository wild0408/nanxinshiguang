package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TweakScheduleScreen(
    onBack: () -> Unit,
    viewModel: TweakScheduleViewModel = koinViewModel(),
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

    val tables = remember(uiState.allCourseTables) {
        uiState.allCourseTables.map { CourseTableSummaryItem(id = it.id, name = it.name) }
    }

    TweakScheduleContent(
        state = TweakScheduleContentState(
            courseTables = tables,
            selectedCourseTableId = uiState.selectedCourseTable?.id,
            tweakMode = when (uiState.tweakMode) {
                CourseTableRepository.TweakMode.MERGE -> SharedTweakMode.MERGE
                CourseTableRepository.TweakMode.OVERWRITE -> SharedTweakMode.OVERWRITE
                CourseTableRepository.TweakMode.EXCHANGE -> SharedTweakMode.EXCHANGE
            },
            fromDate = uiState.fromDate,
            toDate = uiState.toDate,
            fromCourseCount = uiState.fromCourses.size,
            toCourseCount = uiState.toCourses.size,
        ),
        actions = remember(viewModel, uiState.allCourseTables) {
            TweakScheduleContentActions(
                onCourseTableSelected = { id ->
                    uiState.allCourseTables.firstOrNull { it.id == id }?.let(viewModel::onCourseTableSelected)
                },
                onTweakModeChanged = { mode ->
                    viewModel.onTweakModeChanged(
                        when (mode) {
                            SharedTweakMode.MERGE -> CourseTableRepository.TweakMode.MERGE
                            SharedTweakMode.OVERWRITE -> CourseTableRepository.TweakMode.OVERWRITE
                            SharedTweakMode.EXCHANGE -> CourseTableRepository.TweakMode.EXCHANGE
                        },
                    )
                },
                onFromDateSelected = viewModel::onFromDateSelected,
                onToDateSelected = viewModel::onToDateSelected,
                onMoveCourses = viewModel::moveCourses,
            )
        },
        onBack = onBack,
    )
}
