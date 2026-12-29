package com.wild0408.nanxinshiguang.feature.report.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SemesterReportGeneratorTest {

    @Test
    fun aggregatesScheduleMetricsAndBuildingVisits() {
        val courses = listOf(
            SemesterCourseEntry(
                name = "高等数学",
                dayOfWeek = 1,
                startSection = 1,
                endSection = 2,
                weeks = (1..16).toList(),
                location = "明德楼S302",
            ),
            SemesterCourseEntry(
                name = "高等数学",
                dayOfWeek = 3,
                startSection = 1,
                endSection = 2,
                weeks = (1..16).toList(),
                location = "明德楼N201",
            ),
            SemesterCourseEntry(
                name = "大学物理",
                dayOfWeek = 1,
                startSection = 3,
                endSection = 4,
                weeks = (1..12).toList(),
                location = "尚贤楼405",
            ),
            SemesterCourseEntry(
                name = "创新实践",
                dayOfWeek = 6,
                startSection = 5,
                endSection = 6,
                weeks = listOf(4, 8, 12),
                location = "学科楼201",
            ),
        )

        val report = SemesterReportGenerator.generate(
            studentName = "张三",
            studentId = "20230001",
            semesterName = "2025-2026学年第二学期",
            generatedDate = "2026-06-01",
            courses = courses,
            campusCardBalanceYuan = 68.5,
            campusCardMonthExpenseYuan = 412.0,
            libraryCurrentLoans = 3,
            sevenMaRideCount = 12,
            sevenMaTotalKm = 18.6,
            gpa = 3.85,
        )

        assertEquals(3, report.totalUniqueCourses)
        assertEquals(16 * 2 + 16 * 2 + 12 * 2 + 3 * 2, report.totalSemesterSessions)
        assertEquals(32, report.earlyMorningCount)
        assertEquals(3, report.weekendSessionCount)
        assertEquals(1, report.busiestDayOfWeek)
        assertEquals("周一", report.busiestDayLabel)
        assertEquals(28, report.busiestDaySessions)
        assertEquals("明德楼", report.topBuilding)
        assertEquals(32, report.topBuildingVisits)
        assertEquals(listOf(28, 0, 16, 0, 0, 3, 0), report.weeklyDayDistribution)
    }

    @Test
    fun emptyScheduleProducesFallbackPersona() {
        val report = SemesterReportGenerator.generate(
            studentName = "",
            studentId = "",
            semesterName = "",
            generatedDate = "2026-06-01",
            courses = emptyList(),
        )

        assertEquals("南信学子", report.studentName)
        assertEquals("当前学期", report.semesterName)
        assertEquals(0, report.totalUniqueCourses)
        assertNull(report.busiestDayOfWeek)
        assertNull(report.topBuilding)
        assertEquals("南信新程启航", report.personaTitle)
    }

    @Test
    fun highEarlyMorningCountTriggersEarlyBirdPersona() {
        val courses = listOf(
            SemesterCourseEntry("早八A", dayOfWeek = 1, startSection = 1, endSection = 2, weeks = (1..16).toList()),
            SemesterCourseEntry("早八B", dayOfWeek = 2, startSection = 1, endSection = 2, weeks = (1..16).toList()),
            SemesterCourseEntry("早八C", dayOfWeek = 4, startSection = 1, endSection = 2, weeks = (1..16).toList()),
        )

        val report = SemesterReportGenerator.generate(
            studentName = "李四",
            studentId = "20230002",
            semesterName = "2025-2026学年第二学期",
            generatedDate = "2026-06-01",
            courses = courses,
        )

        assertEquals(48, report.earlyMorningCount)
        assertEquals("早八特种兵", report.personaTitle)
    }
}
