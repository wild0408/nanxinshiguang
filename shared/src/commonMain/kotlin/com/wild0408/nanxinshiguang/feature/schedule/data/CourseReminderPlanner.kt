package com.wild0408.nanxinshiguang.feature.schedule.data

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

/**
 * 跨平台待排程的课程/考试提醒条目（纯数据模型，供 iOS / HarmonyOS / Desktop 宿主调度）。
 */
data class PlannedCourseReminder(
    val id: String,
    val title: String,
    val body: String,
    val triggerEpochMillis: Long,
)

/**
 * 根据当前周课表、作息时间与节假日跳过日期，计算未来 [horizonDays] 天内的待提醒列表。
 */
object CourseReminderPlanner {
    private const val MAX_REMINDERS = 60

    fun planUpcoming(
        courses: List<ScheduleCourseItem>,
        timeSlots: List<ScheduleTimeSlotModel>,
        semesterStartDate: LocalDate?,
        today: LocalDate,
        nowEpochMillis: Long,
        remindBeforeMinutes: Int,
        skippedDates: Set<String>,
        horizonDays: Int = 7,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): List<PlannedCourseReminder> {
        if (semesterStartDate == null || courses.isEmpty() || timeSlots.isEmpty()) return emptyList()
        val slotByNumber = timeSlots.associateBy { it.number }
        val leadMillis = remindBeforeMinutes.coerceIn(1, 120) * 60_000L
        val results = mutableListOf<PlannedCourseReminder>()

        for (dayOffset in 0 until horizonDays.coerceIn(1, 14)) {
            val date = today.plus(dayOffset, DateTimeUnit.DAY)
            val dateStr = date.toString()
            if (dateStr in skippedDates) continue

            val diffDays = (date.toEpochDays() - semesterStartDate.toEpochDays()).toInt()
            if (diffDays < 0) continue
            val weekNumber = diffDays / 7 + 1
            val dayOfWeek = date.dayOfWeek.ordinal + 1 // Monday=1..Sunday=7

            val dayCourses = courses.filter { item ->
                item.day == dayOfWeek && weekNumber in item.weeks
            }
            for (course in dayCourses) {
                val startStr = course.customStartTime?.takeIf { it.isNotBlank() }
                    ?: course.startSection?.let { slotByNumber[it]?.startTime }
                    ?: continue
                val startTime = parseLocalTimeOrNull(startStr) ?: continue
                val startMillis = LocalDateTime(date, startTime).toInstant(timeZone).toEpochMilliseconds()
                val triggerMillis = startMillis - leadMillis
                if (triggerMillis <= nowEpochMillis) continue

                val locationPart = course.position.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                val isExam = ScheduleExamDateUtils.isExamCourseId(course.id)
                val title = if (isExam) "考试提醒 · ${course.name}" else "上课提醒 · ${course.name}"
                val body = "$startStr 开始$locationPart（提前 ${remindBeforeMinutes.coerceIn(1, 120)} 分钟）"
                results += PlannedCourseReminder(
                    id = "nanxin_course_${dateStr}_${course.startSection ?: 0}_${course.name.hashCode()}",
                    title = title,
                    body = body,
                    triggerEpochMillis = triggerMillis,
                )
            }
        }

        return results
            .sortedBy { it.triggerEpochMillis }
            .distinctBy { it.id }
            .take(MAX_REMINDERS)
    }

    private fun parseLocalTimeOrNull(raw: String): LocalTime? {
        val parts = raw.trim().split(":")
        if (parts.size < 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        return runCatching { LocalTime(hour, minute) }.getOrNull()
    }
}
