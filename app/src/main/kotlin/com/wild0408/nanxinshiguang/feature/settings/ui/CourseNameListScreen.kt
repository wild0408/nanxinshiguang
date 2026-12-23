package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CourseNameListScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CourseNameListViewModel = koinViewModel(),
) {
    val courses by viewModel.uniqueCourseNames.collectAsStateWithLifecycle()
    val summaryItems = remember(courses) {
        courses.map { CourseNameSummaryItem(name = it.name, count = it.count) }
    }

    CourseNameListContent(
        courses = summaryItems,
        onAddCourse = { onNavigate(Destination.AddEditCourse(null)) },
        onOpenCourseDetail = { name -> onNavigate(Destination.CourseManagementDetail(name)) },
        onBack = onBack,
    )
}
