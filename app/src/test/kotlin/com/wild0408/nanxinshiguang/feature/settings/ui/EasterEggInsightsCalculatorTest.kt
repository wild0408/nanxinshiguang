package com.wild0408.nanxinshiguang.feature.settings.ui

import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EasterEggInsightsCalculatorTest {

    private val standardTimeSlots = listOf(
        TimeSlot(timeTableId = "t1", number = 1, startTime = "08:00", endTime = "08:45"),
        TimeSlot(timeTableId = "t1", number = 2, startTime = "08:50", endTime = "09:35"),
        TimeSlot(timeTableId = "t1", number = 3, startTime = "09:50", endTime = "10:35"),
        TimeSlot(timeTableId = "t1", number = 6, startTime = "14:00", endTime = "14:45"),
        TimeSlot(timeTableId = "t1", number = 10, startTime = "18:30", endTime = "19:15"),
    )

    private fun course(
        id: String,
        name: String,
        position: String,
        day: Int,
        startSection: Int? = 1,
        endSection: Int? = 2,
        isCustomTime: Boolean = false,
        customStartTime: String? = null,
    ) = Course(
        id = id,
        courseTableId = "t1",
        name = name,
        teacher = "张老师",
        position = position,
        day = day,
        startSection = startSection,
        endSection = endSection,
        isCustomTime = isCustomTime,
        customStartTime = customStartTime,
        customEndTime = null,
        colorInt = 0,
    )

    @Test
    fun extractBuildingName_parsesNuistBuildingPrefixesCleanly() {
        assertEquals("明德楼", EasterEggInsightsCalculator.extractBuildingName("明德楼 N204"))
        assertEquals("文德楼", EasterEggInsightsCalculator.extractBuildingName("文德楼S102"))
        assertEquals("学科楼", EasterEggInsightsCalculator.extractBuildingName("学科楼2号楼305"))
        assertEquals("尚贤楼", EasterEggInsightsCalculator.extractBuildingName("尚贤楼北201"))
        assertEquals("气象楼", EasterEggInsightsCalculator.extractBuildingName("气象楼 308"))
        assertEquals("雷丁楼", EasterEggInsightsCalculator.extractBuildingName("雷丁楼N101"))
        assertEquals("体育馆", EasterEggInsightsCalculator.extractBuildingName("体育馆102"))
        assertNull(EasterEggInsightsCalculator.extractBuildingName("  "))
        assertNull(EasterEggInsightsCalculator.extractBuildingName("N204"))
    }

    @Test
    fun compute_aggregatesCoursesBuildingsEarlyMorningsAndBusiestDay() {
        val courses = listOf(
            course(id = "1", name = "高等数学", position = "明德楼 N204", day = 1, startSection = 1),
            course(id = "2", name = "高等数学", position = "明德楼 N204", day = 3, startSection = 3),
            course(id = "3", name = "大学物理", position = "文德楼S102", day = 3, startSection = 1),
            course(id = "4", name = "数据结构", position = "明德楼 S301", day = 3, startSection = 6),
            course(
                id = "5",
                name = "晨读实践",
                position = "学科楼2号楼305",
                day = 2,
                startSection = null,
                endSection = null,
                isCustomTime = true,
                customStartTime = "07:45",
            ),
        )

        val insights = EasterEggInsightsCalculator.compute(
            courses = courses,
            timeSlots = standardTimeSlots,
            currentWeek = 8,
            totalWeeks = 20,
        )

        assertEquals(4, insights.totalCourses)
        assertEquals(5, insights.totalWeeklySessions)
        assertEquals(3, insights.earlyMorningCount)
        assertEquals("明德楼", insights.topBuilding)
        assertEquals(3, insights.busiestDayOfWeek)
        assertEquals(3, insights.busiestDaySessionCount)
        assertEquals("晨读实践", insights.earliestCourseName)
        assertEquals("07:45", insights.earliestStartTime)
        assertEquals(8, insights.currentWeek)
        assertEquals(20, insights.totalWeeks)
    }

    @Test
    fun compute_handlesEmptyScheduleGracefully() {
        val insights = EasterEggInsightsCalculator.compute(
            courses = emptyList(),
            timeSlots = standardTimeSlots,
            currentWeek = 5,
            totalWeeks = 18,
        )

        assertEquals(0, insights.totalCourses)
        assertEquals(0, insights.totalWeeklySessions)
        assertEquals(0, insights.earlyMorningCount)
        assertNull(insights.topBuilding)
        assertNull(insights.busiestDayOfWeek)
        assertEquals(0, insights.busiestDaySessionCount)
        assertNull(insights.earliestCourseName)
        assertNull(insights.earliestStartTime)
        assertEquals(5, insights.currentWeek)
        assertEquals(18, insights.totalWeeks)
    }
}
