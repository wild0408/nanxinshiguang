package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScheduleWeekCacheTest {
    private val exam = ExamRecord("42", "CS", "算法", "2026-12-27", "09:00", "10:00", "101")
    private val course = ScheduleCourseItem("lesson", "数学", day = 7, startSection = 1, endSection = 1, weeks = listOf(2))
    private val start = LocalDate.parse("2026-12-16")

    private fun cache(
        exams: List<ExamRecord> = listOf(exam),
        first: DayOfWeek = DayOfWeek.MONDAY,
        initial: LocalDate? = null,
        semester: LocalDate? = start,
        mode: ScheduleGridMode = ScheduleGridMode.SECTION_MODE,
    ) = buildScheduleWeekCache(
        listOf(course), exams, listOf(ScheduleTimeSlotModel(1, "09:00", "10:00")),
        semester, 2, first, false, mode, initial,
    )

    @Test
    fun adjacentWeekIsCompleteBeforePagerSettles() {
        val initial = cache(initial = LocalDate.parse("2026-12-14"))
        assertEquals(cache(), initial)
        val blocks = initial.weeks.getValue("2026-12-21")
        assertEquals(setOf("lesson", "exam:42"), blocks.flatMap { it.courses }.map { it.id }.toSet())
        assertTrue(blocks.all { it.day == 7 && !it.isVisualDemoted })
        assertEquals(exam, initial.examRecords.getValue("exam:42"))
        assertTrue(blocks.all { it.clusterCourses.first().id == "exam:42" })
    }

    @Test
    fun sundayStartAndOutOfTermExamHaveTheirOwnWeek() {
        val result = cache(first = DayOfWeek.SUNDAY)
        assertEquals("exam:42", result.weeks.getValue("2026-12-27").single().courses.single().id)
        assertEquals("lesson", result.weeks.getValue("2026-12-20").single().courses.single().id)
        assertEquals(setOf("2026-12-21"), cache(semester = null).weeks.keys)
    }

    @Test
    fun disabledAndInvalidExamsLeaveNoStaleDetailOrBlock() {
        for (result in listOf(cache(emptyList()), cache(listOf(exam.copy(endTime = "08:59"), exam.copy(date = "?"))))) {
            assertTrue(result.examRecords.isEmpty())
            assertEquals("lesson", result.weeks.values.single().single().courses.single().id)
        }
    }

    @Test
    fun eveningExamIsVisibleInHourlyMode() {
        val result = cache(listOf(exam.copy(startTime = "19:00", endTime = "20:30")), mode = ScheduleGridMode.TIME_24H_MODE)
        val block = result.weeks.values.single().single { it.courses.single().id == "exam:42" }
        assertEquals(19f, block.startSection)
        assertEquals(20.5f, block.endSection)
        assertFalse(block.isVisualDemoted)
    }
}
