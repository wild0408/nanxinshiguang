package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AddEditCourseSheet(
    show: Boolean,
    courseId: String?,
    requestToken: Int,
    onDismiss: () -> Unit,
    viewModel: AddEditCourseViewModel = koinViewModel(),
) {
    LaunchedEffect(show, courseId, requestToken) {
        if (show) {
            viewModel.initWithId(courseId)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                UiEvent.SaveSuccess, UiEvent.DeleteSuccess, UiEvent.Cancel -> onDismiss()
            }
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sharedSchemes = remember(uiState.schemes) {
        uiState.schemes.map { it.toShared() }
    }

    AddEditCourseSheetContent(
        show = show,
        requestToken = requestToken,
        state = AddEditCourseContentState(
            isEditing = uiState.isEditing,
            name = uiState.name,
            schemes = sharedSchemes,
            courseColorMaps = uiState.courseColorMaps,
            maxSlot = uiState.timeSlots.size.coerceAtLeast(12),
            semesterTotalWeeks = uiState.semesterTotalWeeks.coerceAtLeast(1),
        ),
        actions = remember(viewModel) {
            AddEditCourseContentActions(
                onNameChange = viewModel::onNameChange,
                onUpdateAllSchemesColor = viewModel::updateAllSchemesColor,
                onUpdateScheme = { schemeId, transform ->
                    viewModel.updateScheme(schemeId) { current ->
                        val updated = transform(current.toShared())
                        current.copy(
                            teacher = updated.teacher,
                            position = updated.position,
                            day = updated.day,
                            startSection = updated.startSection,
                            endSection = updated.endSection,
                            weeks = updated.weeks,
                            colorIndex = updated.colorIndex,
                        )
                    }
                },
                onRemoveScheme = viewModel::removeScheme,
                onAddScheme = viewModel::addScheme,
                onSave = viewModel::onSave,
                onDelete = viewModel::onDelete,
            )
        },
        onDismiss = onDismiss,
    )
}

private fun CourseScheme.toShared(): SharedCourseScheme = SharedCourseScheme(
    id = id,
    teacher = teacher,
    position = position,
    day = day,
    startSection = startSection,
    endSection = endSection,
    weeks = weeks,
    colorIndex = colorIndex,
)

/** 保留兜底路由入口（正常路径已由 NanxinApp 拦截为 AddEditCourseSheet 底部弹窗）。 */
@Composable
fun AddEditCourseScreen(
    onBack: () -> Unit,
    courseId: String?,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AddEditCourseSheet(
            show = true,
            courseId = courseId,
            requestToken = 0,
            onDismiss = onBack,
        )
    }
}
