package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AcademicDataChangeDetectorTest {

    @Test
    fun diffScheduleSkipsInitialImportAndDetectsChanges() {
        val math = ScheduleCourseItem(
            id = "1",
            name = "高等数学",
            teacher = "张老师",
            position = "尚贤楼 101",
            day = 1,
            startSection = 1,
            endSection = 2,
            weeks = listOf(1, 2, 3),
        )
        assertNull(AcademicDataChangeDetector.diffSchedule(emptyList(), listOf(math)))

        val mathMoved = math.copy(position = "尚贤楼 202")
        val physics = math.copy(id = "2", name = "大学物理", day = 2)
        val item = AcademicDataChangeDetector.diffSchedule(listOf(math), listOf(mathMoved, physics))
        assertNotNull(item)
        assertEquals("课表有变动", item.categoryTitle)
        assertTrue(item.summary.contains("新增 大学物理"))
        assertTrue(item.summary.contains("调整 高等数学"))
    }

    @Test
    fun diffExamsDetectsNewAndUpdatedExamsAfterBaseline() {
        val exam1 = ExamRecord(
            id = "e1",
            courseCode = "CS101",
            courseName = "数据结构",
            date = "2027-01-12",
            startTime = "09:00",
            endTime = "11:00",
            location = "明德楼 N201",
        )
        // 无历史基线时不提示
        assertNull(AcademicDataChangeDetector.diffExams(emptyList(), listOf(exam1), hadPreviousSnapshot = false))

        // 已有基线（哪怕旧快照 0 场）时新增考试应提示
        val added = AcademicDataChangeDetector.diffExams(emptyList(), listOf(exam1), hadPreviousSnapshot = true)
        assertNotNull(added)
        assertEquals("考试安排有更新", added.categoryTitle)
        assertTrue(added.summary.contains("数据结构"))

        // 考场变更应提示
        val moved = exam1.copy(location = "文德楼 S302")
        val updated = AcademicDataChangeDetector.diffExams(listOf(exam1), listOf(moved), hadPreviousSnapshot = true)
        assertNotNull(updated)
        assertTrue(updated.summary.contains("时间/考场变动"))
    }

    @Test
    fun diffGradesDetectsNewAndChangedScores() {
        val g1 = GradeRecord(
            id = "g1",
            courseName = "高等数学",
            courseType = "必修",
            credits = "4.0",
            score = "88",
            gradePoint = "3.8",
            semester = "2026-2027-1",
        )
        assertNull(AcademicDataChangeDetector.diffGrades(emptyList(), listOf(g1)))

        val g1Updated = g1.copy(score = "92", gradePoint = "4.2")
        val g2 = g1.copy(id = "g2", courseName = "大学英语", score = "90", gradePoint = "4.0")
        val diff = AcademicDataChangeDetector.diffGrades(listOf(g1), listOf(g1Updated, g2))
        assertNotNull(diff)
        assertEquals("成绩有更新", diff.categoryTitle)
        assertTrue(diff.summary.contains("新出成绩 大学英语 90"))
        assertTrue(diff.summary.contains("高等数学（88→92）"))
    }

    @Test
    fun buildNotificationCombinesMultipleCategories() {
        val changes = listOf(
            AcademicChangeItem("课表有变动", "调整 高等数学"),
            AcademicChangeItem("成绩有更新", "新出成绩 大学英语 90"),
        )
        val notice = AcademicDataChangeDetector.buildNotification(changes)
        assertNotNull(notice)
        assertEquals("教务数据有更新", notice.title)
        assertTrue(notice.body.contains("课表有变动"))
        assertTrue(notice.body.contains("成绩有更新"))
    }
}
