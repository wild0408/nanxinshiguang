package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** Publish blocks and their detail records together so a page can be used before the pager settles. */
data class ScheduleWeekCache(
    val weeks: Map<String, List<ScheduleMergedBlock>>,
    val examRecords: Map<String, ExamRecord>,
)

fun buildScheduleWeekCache(
    courses: List<ScheduleCourseItem>,
    exams: List<ExamRecord>,
    timeSlots: List<ScheduleTimeSlotModel>,
    semesterStart: LocalDate?,
    totalWeeks: Int,
    firstDay: DayOfWeek,
    showNonCurrent: Boolean,
    mode: ScheduleGridMode,
    // The Android startup snapshot only needs the visible week and its neighbours.
    initialWeek: LocalDate? = null,
): ScheduleWeekCache {
    val firstWeek = semesterStart?.let { ScheduleExamDateUtils.weekMondayOf(it, firstDay) }
    val dates = mutableMapOf<LocalDate, Int>()
    if (firstWeek != null) {
        for (week in 1..totalWeeks) {
            val start = firstWeek.plus(week - 1, DateTimeUnit.WEEK)
            if (initialWeek == null || (start.toEpochDays() - initialWeek.toEpochDays()) in -7L..7L) {
                dates[start] = week
            }
        }
    }
    val byWeek = ScheduleExamDateUtils.examsByWeekMonday(exams, firstDay)
    // Exam weeks can fall outside the configured teaching period.
    for (date in byWeek.keys) {
        if (date !in dates && (initialWeek == null || (date.toEpochDays() - initialWeek.toEpochDays()) in -7L..7L)) {
            dates[date] = 0
        }
    }
    val records = mutableMapOf<String, ExamRecord>()
    val blocks = mutableMapOf<String, List<ScheduleMergedBlock>>()
    for ((date, week) in dates) {
        val items = mutableListOf<ScheduleCourseItem>()
        if (week > 0) courses.filterTo(items) { course ->
            course.weeks.any { it == week || (showNonCurrent && it > week) }
        }
        for (exam in byWeek[date].orEmpty()) {
            val item = ScheduleExamDateUtils.toVirtualScheduleCourseItem(exam, week) ?: continue
            records[item.id] = exam
            items.add(item)
        }
        if (items.isNotEmpty()) blocks[date.toString()] = mergeScheduleCourseItems(items, timeSlots, week, mode)
    }
    return ScheduleWeekCache(blocks, records)
}
