package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.LocalTabReselectFlow
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapQueryMatcher
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TodayScheduleScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    viewModel: TodayScheduleViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridStyle by viewModel.gridStyle.collectAsStateWithLifecycle()
    val dailyQuote by viewModel.dailyQuote.collectAsStateWithLifecycle()
    val nextSoonExam by viewModel.nextSoonExam.collectAsStateWithLifecycle()
    val tabReselectFlow = LocalTabReselectFlow.current
    var tabReselectTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.loadDailyQuoteIfNeeded()
    }

    LaunchedEffect(tabReselectFlow) {
        tabReselectFlow.collect { tab ->
            if (tab == Destination.TodaySchedule) {
                tabReselectTrigger++
            }
        }
    }

    val sharedState = remember(uiState) {
        when (val s = uiState) {
            TodayUiState.Loading -> TodayScheduleUiState.Loading
            is TodayUiState.Success -> TodayScheduleUiState.Success(
                courses = s.courses.map { item ->
                    TodayCourseItem(
                        course = item.course.toScheduleCourseItem(),
                        startTime = item.startTime,
                        endTime = item.endTime,
                        examRecord = item.examRecord,
                    )
                },
                weekIndex = s.weekIndex,
                today = s.today,
                status = s.status,
                startDate = s.startDate,
                totalWeeks = s.totalWeeks,
                firstDayOfWeek = s.firstDayOfWeek,
            )
        }
    }

    val actions = remember(onNavigate, viewModel) {
        TodayScheduleActions(
            onOpenAddCourse = { onNavigate(Destination.AddEditCourse(null)) },
            onOpenConversion = { onNavigate(Destination.CourseTableConversion) },
            onOpenStyleSettings = { onNavigate(Destination.StyleSettings) },
            onOpenManageTables = { onNavigate(Destination.ManageCourseTables) },
            onOpenSettings = { onNavigate(Destination.Settings) },
            onOpenExamSchedule = { onNavigate(Destination.ExamSchedule) },
            onOpenCampusMap = { q -> onNavigate(Destination.CampusMap(initialQuery = q)) },
            onRefreshDailyQuote = viewModel::refreshDailyQuote,
        )
    }

    TodayScheduleContent(
        uiState = sharedState,
        courseColorMaps = gridStyle.courseColorMaps,
        dailyQuote = dailyQuote,
        nextSoonExam = nextSoonExam,
        contentBackdrop = contentBackdrop,
        actions = actions,
        tabReselectTrigger = tabReselectTrigger,
    )
}

internal fun extractCampusBuildingQuery(rawPosition: String): String =
    CampusMapQueryMatcher.extractCampusBuildingQuery(rawPosition)
