package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber

data class CourseDay(val week: Int, val day: Int)

fun MultiplatformCourseTable.courseDay(date: LocalDate): CourseDay? {
    val start = runCatching { LocalDate.parse(semesterStartDateIso) }.getOrNull() ?: return null
    val offset = start.daysUntil(date)
    if (offset < 0 || offset / 7 >= totalWeeks) return null
    return CourseDay(offset / 7 + 1, date.dayOfWeek.isoDayNumber)
}

fun ScheduleCourseItem.effectiveWeeks(totalWeeks: Int): List<Int> =
    weeks.ifEmpty { (1..totalWeeks).toList() }.distinct()

fun List<ScheduleCourseItem>.removeOccurrences(
    totalWeeks: Int,
    days: Set<Int>,
    selectedWeeks: Set<Int>,
): List<ScheduleCourseItem> = mapNotNull { course ->
    if (course.day !in days) return@mapNotNull course
    val weeks = course.effectiveWeeks(totalWeeks)
    val remaining = weeks.filterNot { it in selectedWeeks }
    when {
        weeks == remaining -> course
        remaining.isEmpty() -> null
        else -> course.copy(weeks = remaining)
    }
}

enum class CourseMove { MERGE, OVERWRITE, EXCHANGE }

fun List<ScheduleCourseItem>.moveOccurrences(
    totalWeeks: Int,
    from: CourseDay,
    to: CourseDay,
    mode: CourseMove,
): List<ScheduleCourseItem> {
    require(from != to) { "请选择两个不同日期" }
    require(listOf(from, to).all { it.week in 1..totalWeeks && it.day in 1..7 })
    fun coursesAt(date: CourseDay) = filter { it.day == date.day && date.week in it.effectiveWeeks(totalWeeks) }
    fun ScheduleCourseItem.at(date: CourseDay) =
        copy(id = randomUuidV4(), day = date.day, weeks = listOf(date.week))
    val source = coursesAt(from)
    require(source.isNotEmpty()) { "源日期没有课程" }
    val retained = removeOccurrences(totalWeeks, setOf(from.day), setOf(from.week))
    val base = if (mode == CourseMove.MERGE) retained else
        retained.removeOccurrences(totalWeeks, setOf(to.day), setOf(to.week))
    val reverse = if (mode == CourseMove.EXCHANGE) coursesAt(to).map { it.at(from) } else emptyList()
    return base + source.map { it.at(to) } + reverse
}
