package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWeek
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport.ImportCourseJsonModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScheduleSyncDiffTest {

    @Test
    fun automaticSyncRequiresTheSameTableAccountTermAndCourseSet() {
        val binding = setOf("table=A", "user=alice", "term=2026-09-01", "course=1", "course=2")
        val ids = listOf("2", "1")
        assertTrue(matchesPortalBinding(binding, "A", "alice", "2026-09-01", ids))
        assertFalse(matchesPortalBinding(binding, "B", "alice", "2026-09-01", ids))
        assertFalse(matchesPortalBinding(binding, "A", "bob", "2026-09-01", ids))
        assertFalse(matchesPortalBinding(binding, "A", "alice", "2027-02-01", ids))
        assertFalse(matchesPortalBinding(binding, "A", "alice", "2026-09-01", ids + "manual"))
        assertFalse(matchesPortalBinding(emptySet(), "A", "alice", "2026-09-01", ids))
    }


    private fun existingCourse(
        id: String,
        name: String,
        day: Int = 1,
        start: Int = 1,
        end: Int = 2,
        position: String = "明德N204",
        teacher: String = "王老师",
        weeks: List<Int> = listOf(1, 2, 3),
    ): CourseWithWeeks = CourseWithWeeks(
        course = Course(
            id = id,
            courseTableId = "t1",
            name = name,
            teacher = teacher,
            position = position,
            day = day,
            startSection = start,
            endSection = end,
            isCustomTime = false,
            customStartTime = null,
            customEndTime = null,
            colorInt = 2,
            remark = "带实验报告",
        ),
        weeks = weeks.map { CourseWeek(courseId = id, weekNumber = it) },
    )

    private fun incomingCourse(
        name: String,
        day: Int = 1,
        start: Int = 1,
        end: Int = 2,
        position: String = "明德N204",
        teacher: String = "王老师",
        weeks: List<Int> = listOf(1, 2, 3),
    ): ImportCourseJsonModel = ImportCourseJsonModel(
        id = null,
        name = name,
        teacher = teacher,
        position = position,
        day = day,
        startSection = start,
        endSection = end,
        isCustomTime = false,
        customStartTime = null,
        customEndTime = null,
        color = null,
        weeks = weeks,
        remark = null,
    )

    @Test
    fun identicalScheduleReportsNoChanges() {
        val old = listOf(existingCourse("c1", "高等数学"))
        val next = listOf(incomingCourse("高等数学"))

        val diff = ScheduleSyncHelper.computeDiff(old, next, preservedColorsCount = 1, preservedRemarksCount = 1)

        assertFalse(diff.hasChanges)
        assertEquals(1, diff.preservedColorsCount)
        assertEquals(1, diff.preservedRemarksCount)
    }

    @Test
    fun detectsAddedRemovedAndUpdatedCourses() {
        val old = listOf(
            existingCourse("c1", "高等数学", position = "明德N204"),
            existingCourse("c2", "大学物理"),
        )
        val next = listOf(
            incomingCourse("高等数学", position = "学科B308"),
            incomingCourse("数据结构"),
        )

        val diff = ScheduleSyncHelper.computeDiff(old, next, preservedColorsCount = 1, preservedRemarksCount = 0)

        assertTrue(diff.hasChanges)
        assertEquals(listOf("数据结构"), diff.addedNames)
        assertEquals(listOf("大学物理"), diff.removedNames)
        assertEquals(listOf("高等数学"), diff.updatedNames)
    }
}
