package com.wild0408.nanxinshiguang.feature.schedule.data

import kotlinx.datetime.LocalDate
import kotlin.test.*

class ScheduleEditsTest {
    private val a = ScheduleCourseItem("a", "A", day = 1, teacher = "张老师")
    private val b = ScheduleCourseItem("b", "B", day = 2, weeks = listOf(1, 2))
    private val source = CourseDay(1, 1)
    private val target = CourseDay(1, 2)

    @Test fun removeOnlyPreviewedOccurrences() {
        assertEquals(listOf(a.copy(weeks = listOf(2, 3)), b),
            listOf(a, b).removeOccurrences(3, setOf(1), setOf(1)))
        assertTrue(listOf(b).removeOccurrences(3, setOf(2), setOf(1, 2)).isEmpty())
    }

    @Test fun moveDoesNotDestroyOtherWeeks() {
        for (mode in CourseMove.entries) {
            val moved = listOf(a, b).moveOccurrences(3, source, target, mode)
            assertEquals(listOf(2, 3), moved.single { it.id == "a" }.weeks)
            val newA = moved.single { it.name == "A" && it.day == 2 }
            assertEquals("张老师", newA.teacher)
            assertEquals(listOf(1), newA.weeks)
            assertEquals(moved.size, moved.map { it.id }.distinct().size)
            assertEquals(if (mode == CourseMove.MERGE) listOf(1, 2) else listOf(2),
                moved.single { it.id == "b" }.weeks)
            assertEquals(mode == CourseMove.EXCHANGE, moved.any { it.day == 1 && it.name == "B" })
        }
    }

    @Test fun rejectEmptySourceAndInvalidDates() {
        val table = MultiplatformCourseTable("t", "学期", "2026-12-28", 2)
        assertNull(table.courseDay(LocalDate(2026, 12, 27)))
        assertEquals(CourseDay(2, 1), table.courseDay(LocalDate(2027, 1, 4)))
        assertNull(table.courseDay(LocalDate(2027, 1, 11)))
        assertFailsWith<IllegalArgumentException> {
            listOf(b).moveOccurrences(2, source, target, CourseMove.OVERWRITE)
        }
    }
}
