package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CourseInstanceListScreen(
    courseName: String,
    onBack: () -> Unit,
    onNavigate: (Destination) -> Unit,
    viewModel: CourseInstanceListViewModel = koinViewModel(),
) {
    LaunchedEffect(courseName) {
        viewModel.initCourseName(courseName)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val instances by viewModel.courseInstances.collectAsStateWithLifecycle()
    val summaryItems = remember(instances) {
        instances.map { item ->
            val c = item.course
            CourseInstanceSummaryItem(
                id = c.id,
                day = c.day,
                startSection = c.startSection,
                endSection = c.endSection,
                isCustomTime = c.isCustomTime,
                customStartTime = c.customStartTime,
                customEndTime = c.customEndTime,
                teacher = c.teacher,
                position = c.position,
                weeks = item.weeks.map { it.weekNumber },
            )
        }
    }

    CourseInstanceListContent(
        courseName = courseName,
        instances = summaryItems,
        isSelectionMode = uiState.isSelectionMode,
        selectedCourseIds = uiState.selectedCourseIds,
        onToggleSelectionMode = viewModel::toggleSelectionMode,
        onToggleCourseSelection = viewModel::toggleCourseSelection,
        onDeleteSelected = viewModel::deleteSelectedCourses,
        onEditCourse = { id -> onNavigate(Destination.AddEditCourse(id)) },
        onBack = onBack,
    )
}
