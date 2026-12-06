package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleExamMapperTest {

    private fun sampleExam(
        id: String = "e1",
        courseCode: String = "CS101",
        courseName: String = "高等数学",
        date: String = "2026-06-18",
        startTime: String = "09:00",
        endTime: String = "11:00",
        location: String = "明德楼N204",
        remark: String = "座位 18",
    ) = ExamRecord(
        id = id,
        courseCode = courseCode,
        courseName = courseName,
        date = date,
        startTime = startTime,
        endTime = endTime,
        location = location,
        remark = remark,
    )

    @Test
    fun examCourseIdRoundTripAndPrefixChecks() {
        val courseId = "${ScheduleExamMapper.EXAM_COURSE_ID_PREFIX}exam-42"
        assertTrue(ScheduleExamMapper.isExamCourseId(courseId))
        assertEquals("exam-42", ScheduleExamMapper.examIdFromCourseId(courseId))

        assertFalse(ScheduleExamMapper.isExamCourseId("course-42"))
        assertFalse(ScheduleExamMapper.isExamCourseId(""))
        assertNull(ScheduleExamMapper.examIdFromCourseId("course-42"))
        assertNull(ScheduleExamMapper.examIdFromCourseId("exam"))
    }

    @Test
    fun parseExamDateHandlesValidAndInvalidInputs() {
        assertEquals(
            LocalDate(2026, 6, 18),
            ScheduleExamMapper.parseExamDate(sampleExam(date = " 2026-06-18 ")),
        )
        assertNull(ScheduleExamMapper.parseExamDate(sampleExam(date = "")))
        assertNull(ScheduleExamMapper.parseExamDate(sampleExam(date = "2026/06/18")))
        assertNull(ScheduleExamMapper.parseExamDate(sampleExam(date = "2026-02-30")))
    }

    @Test
    fun weekMondayOfAlignsForMondayAndSundayStarts() {
        // 2026-06-18 is Thursday, 2026-06-15 is Monday, 2026-06-14 is Sunday, 2026-06-21 is Sunday
        assertEquals(
            LocalDate(2026, 6, 15),
            ScheduleExamMapper.weekMondayOf(LocalDate(2026, 6, 18), DayOfWeek.MONDAY),
        )
        assertEquals(
            LocalDate(2026, 6, 15),
            ScheduleExamMapper.weekMondayOf(LocalDate(2026, 6, 15), DayOfWeek.MONDAY),
        )
        assertEquals(
            LocalDate(2026, 6, 15),
            ScheduleExamMapper.weekMondayOf(LocalDate(2026, 6, 21), DayOfWeek.MONDAY),
        )

        // Sunday week start
        assertEquals(
            LocalDate(2026, 6, 14),
            ScheduleExamMapper.weekMondayOf(LocalDate(2026, 6, 14), DayOfWeek.SUNDAY),
        )
        assertEquals(
            LocalDate(2026, 6, 14),
            ScheduleExamMapper.weekMondayOf(LocalDate(2026, 6, 18), DayOfWeek.SUNDAY),
        )
        assertEquals(
            LocalDate(2026, 6, 14),
            ScheduleExamMapper.weekMondayOf(LocalDate(2026, 6, 20), DayOfWeek.SUNDAY),
        )
        assertEquals(
            LocalDate(2026, 6, 21),
            ScheduleExamMapper.weekMondayOf(LocalDate(2026, 6, 21), DayOfWeek.SUNDAY),
        )
    }

    @Test
    fun toVirtualCourseWithWeeksMapsValidExam() {
        val exam = sampleExam(
            id = "math-final",
            courseName = "高等数学",
            date = "2026-06-18", // Thursday -> isoDayNumber = 4
            startTime = "08:30",
            endTime = "10:30",
            location = "明德楼N204",
            remark = "座位 18",
        )

        val mapped = ScheduleExamMapper.toVirtualCourseWithWeeks(exam, courseTableId = "table-1")
        assertNotNull(mapped)
        assertEquals("exam:math-final", mapped.course.id)
        assertEquals("table-1", mapped.course.courseTableId)
        assertEquals("高等数学", mapped.course.name)
        assertEquals("座位 18", mapped.course.teacher)
        assertEquals("明德楼N204", mapped.course.position)
        assertEquals(4, mapped.course.day)
        assertNull(mapped.course.startSection)
        assertNull(mapped.course.endSection)
        assertTrue(mapped.course.isCustomTime)
        assertEquals("08:30", mapped.course.customStartTime)
        assertEquals("10:30", mapped.course.customEndTime)
        assertEquals(-1, mapped.course.colorInt)
        assertEquals("座位 18", mapped.course.remark)
        assertTrue(mapped.weeks.isEmpty())

        val mappedWithWeek = ScheduleExamMapper.toVirtualCourseWithWeeks(exam, courseTableId = "table-1", weekNumber = 18)
        assertNotNull(mappedWithWeek)
        assertEquals(1, mappedWithWeek.weeks.size)
        assertEquals(18, mappedWithWeek.weeks.first().weekNumber)
        assertEquals("exam:math-final", mappedWithWeek.weeks.first().courseId)
    }

    @Test
    fun toVirtualCourseWithWeeksRejectsInvalidDateOrTime() {
        assertNull(ScheduleExamMapper.toVirtualCourseWithWeeks(sampleExam(date = "invalid"), "t1"))
        assertNull(ScheduleExamMapper.toVirtualCourseWithWeeks(sampleExam(startTime = "9:00"), "t1"))
        assertNull(ScheduleExamMapper.toVirtualCourseWithWeeks(sampleExam(endTime = "24:00"), "t1"))
        assertNull(ScheduleExamMapper.toVirtualCourseWithWeeks(sampleExam(startTime = "10:60"), "t1"))
        assertNull(ScheduleExamMapper.toVirtualCourseWithWeeks(sampleExam(startTime = "11:00", endTime = "11:00"), "t1"))
        assertNull(ScheduleExamMapper.toVirtualCourseWithWeeks(sampleExam(startTime = "14:00", endTime = "12:00"), "t1"))
    }

    @Test
    fun examsByWeekMondayGroupsAcrossWeeksIncludingOutOfSemesterDates() {
        val e1 = sampleExam(id = "e1", courseName = "物理", date = "2026-06-18", startTime = "14:00", endTime = "16:00")
        val e2 = sampleExam(id = "e2", courseName = "高数", date = "2026-06-18", startTime = "08:30", endTime = "10:30")
        // Out-of-semester late exam week (e.g., week 22 in July)
        val e3 = sampleExam(id = "e3", courseName = "英语", date = "2026-07-19", startTime = "09:00", endTime = "11:00")
        val invalid = sampleExam(id = "bad", courseName = "无效", date = "bad-date")

        val byMonday = ScheduleExamMapper.examsByWeekMonday(
            exams = listOf(e1, e2, e3, invalid),
            firstDayOfWeek = DayOfWeek.MONDAY,
        )
        assertEquals(2, byMonday.size)
        assertEquals(listOf("e2", "e1"), byMonday[LocalDate(2026, 6, 15)]?.map { it.id })
        // 2026-07-19 is Sunday -> belongs to Monday 2026-07-13 when week starts Monday
        assertEquals(listOf("e3"), byMonday[LocalDate(2026, 7, 13)]?.map { it.id })

        val bySunday = ScheduleExamMapper.examsByWeekMonday(
            exams = listOf(e3),
            firstDayOfWeek = DayOfWeek.SUNDAY,
        )
        // 2026-07-19 is Sunday -> starts its own week on 2026-07-19 when week starts Sunday
        assertEquals(listOf("e3"), bySunday[LocalDate(2026, 7, 19)]?.map { it.id })
    }

    @Test
    fun examsOnDateFiltersAndSortsByStartTime() {
        val late = sampleExam(id = "late", courseName = "离散数学", date = "2026-06-18", startTime = "14:30", endTime = "16:30")
        val early = sampleExam(id = "early", courseName = "高等数学", date = "2026-06-18", startTime = "08:30", endTime = "10:30")
        val mid = sampleExam(id = "mid", courseName = "线性代数", date = "2026-06-18", startTime = "10:45", endTime = "12:15")
        val otherDay = sampleExam(id = "other", courseName = "大学英语", date = "2026-06-19", startTime = "08:00", endTime = "10:00")

        val result = ScheduleExamMapper.examsOnDate(
            exams = listOf(late, otherDay, early, mid),
            date = LocalDate(2026, 6, 18),
        )
        assertEquals(listOf("early", "mid", "late"), result.map { it.id })
    }
}
