package com.wild0408.nanxinshiguang.feature.schedule.data

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CourseReminderPlannerTest {
    private val tz = TimeZone.UTC
    private val slots = listOf(
        ScheduleTimeSlotModel(number = 1, startTime = "08:00", endTime = "08:45"),
        ScheduleTimeSlotModel(number = 3, startTime = "10:10", endTime = "10:55"),
    )

    @Test
    fun plansUpcomingCoursesAndSkipsHolidaysAndPastEvents() {
        val semesterStart = LocalDate(2026, 2, 23) // Monday, week 1
        val today = LocalDate(2026, 2, 23)
        val nowMillis = LocalDateTime(today, LocalTime(8, 0)).toInstant(tz).toEpochMilliseconds()

        val courses = listOf(
            ScheduleCourseItem(
                id = "c1",
                name = "高等数学",
                teacher = "张老师",
                position = "明德楼 N101",
                day = 1,
                startSection = 1,
                endSection = 2,
                weeks = listOf(1),
            ),
            ScheduleCourseItem(
                id = "c2",
                name = "线性代数",
                teacher = "李老师",
                position = "尚贤楼 S201",
                day = 1,
                startSection = 3,
                endSection = 4,
                weeks = listOf(1),
            ),
            ScheduleCourseItem(
                id = "c3",
                name = "大学物理",
                teacher = "王老师",
                position = "揽江楼 L301",
                day = 2,
                startSection = 1,
                endSection = 2,
                weeks = listOf(1),
            ),
        )

        val planned = CourseReminderPlanner.planUpcoming(
            courses = courses,
            timeSlots = slots,
            semesterStartDate = semesterStart,
            today = today,
            nowEpochMillis = nowMillis,
            remindBeforeMinutes = 15,
            skippedDates = setOf("2026-02-24"),
            horizonDays = 7,
            timeZone = tz,
        )

        // c1 (07:45 trigger) is already in the past; c3 (2026-02-24) is in skippedDates; only c2 remains.
        assertEquals(1, planned.size)
        assertEquals("上课提醒 · 线性代数", planned.first().title)
        assertTrue(planned.first().body.contains("10:10"))
        assertTrue(planned.first().body.contains("尚贤楼 S201"))
        val expectedTrigger = LocalDateTime(today, LocalTime(9, 55)).toInstant(tz).toEpochMilliseconds()
        assertEquals(expectedTrigger, planned.first().triggerEpochMillis)
    }
}
