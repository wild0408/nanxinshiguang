package com.wild0408.nanxinshiguang.feature.report.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.report.data.SemesterCourseEntry
import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportGenerator
import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import org.koin.core.annotation.KoinViewModel
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@KoinViewModel
class SemesterReportViewModel(
    appSettingsRepository: AppSettingsRepository,
    courseTableRepository: CourseTableRepository,
    portalCredentialRepository: PortalCredentialRepository,
) : ViewModel() {

    private val activeTableAndCourses = combine(
        appSettingsRepository.getAppSettings(),
        courseTableRepository.getAllCourseTables(),
    ) { settings, tables ->
        val activeId = settings.currentCourseTableId.ifBlank { tables.firstOrNull()?.id.orEmpty() }
        tables.firstOrNull { it.id == activeId } ?: tables.firstOrNull()
    }.flatMapLatest { table ->
        if (table == null) {
            flowOf(null to emptyList())
        } else {
            courseTableRepository.getCoursesWithWeeksByTableId(table.id).let { flow ->
                combine(flowOf(table), flow) { t, courses -> t to courses }
            }
        }
    }

    val report: StateFlow<SemesterReportSnapshot> = combine(
        activeTableAndCourses,
        portalCredentialRepository.state,
        portalCredentialRepository.profile,
    ) { (activeTable, coursesWithWeeks), portalState, portalProfile ->
        val studentId = (portalState as? PortalBindingState.Bound)?.bundle?.studentId.orEmpty()
        val studentName = portalProfile?.name.orEmpty().ifBlank { "南信学子" }
        val courseEntries = coursesWithWeeks.map { cw ->
            val start = cw.course.startSection ?: 1
            val end = cw.course.endSection ?: start
            SemesterCourseEntry(
                name = cw.course.name,
                dayOfWeek = cw.course.day,
                startSection = start,
                endSection = end,
                weeks = cw.weeks.map { it.weekNumber },
                location = cw.course.position,
                teacher = cw.course.teacher,
            )
        }
        SemesterReportGenerator.generate(
            studentName = studentName,
            studentId = studentId,
            semesterName = activeTable?.name ?: "本学期",
            generatedDate = LocalDate.now().toString(),
            courses = courseEntries,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SemesterReportGenerator.generate(
            studentName = "南信学子",
            studentId = "",
            semesterName = "本学期",
            generatedDate = LocalDate.now().toString(),
            courses = emptyList(),
        ),
    )
}
