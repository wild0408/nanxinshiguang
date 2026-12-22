package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleMergedBlock
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

@Immutable
data class WeeklyScheduleContentState(
    val style: ScheduleGridStyleComposed = ScheduleGridStyleComposed.DEFAULT,
    val showWeekends: Boolean = false,
    val totalWeeks: Int = 20,
    val timeSlots: List<ScheduleTimeSlotModel> = emptyList(),
    val courseCache: Map<String, List<ScheduleMergedBlock>> = emptyMap(),
    val currentMergedCourses: List<ScheduleMergedBlock> = emptyList(),
    val isSemesterSet: Boolean = false,
    val semesterStartDate: LocalDate? = null,
    val firstDayOfWeek: Int = DayOfWeek.MONDAY.isoDayNumber,
    val currentWeekNumber: Int? = null,
    val pagerMondayDate: LocalDate,
    val currentSectionIndex: Int = -1,
    val examRecordsByCourseId: Map<String, ExamRecord> = emptyMap(),
)

@Immutable
data class WeeklyScheduleActions(
    val onUpdatePagerDate: (LocalDate) -> Unit = {},
    val onOpenAddCourse: (courseId: String?) -> Unit = {},
    val onOpenConversion: () -> Unit = {},
    val onOpenStyleSettings: () -> Unit = {},
    val onOpenManageTables: () -> Unit = {},
    val onOpenCampusMap: (query: String) -> Unit = {},
    val onOpenExamSchedule: () -> Unit = {},
)
