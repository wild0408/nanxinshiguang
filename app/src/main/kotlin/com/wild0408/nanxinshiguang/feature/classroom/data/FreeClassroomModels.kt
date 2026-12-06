package com.wild0408.nanxinshiguang.feature.classroom.data

import kotlinx.serialization.Serializable

@Serializable
data class CampusBuilding(
    val code: String,
    val name: String,
)

@Serializable
data class ClassroomPeriodGroup(
    val start: Int,
    val end: Int,
    val startTime: String,
    val endTime: String,
) {
    val label: String get() = if (start == end) "第${start}节" else "${start}-${end}节"
    val timeRange: String get() = "$startTime-$endTime"
    val periods: IntRange get() = start..end

    companion object {
        val Defaults: List<ClassroomPeriodGroup> = listOf(
            ClassroomPeriodGroup(1, 2, "08:00", "09:40"),
            ClassroomPeriodGroup(3, 4, "10:10", "11:50"),
            ClassroomPeriodGroup(5, 6, "13:45", "15:25"),
            ClassroomPeriodGroup(7, 8, "15:55", "17:35"),
            ClassroomPeriodGroup(9, 11, "18:45", "21:20"),
        )
    }
}

@Serializable
data class ClassroomOccupancy(
    val name: String,
    val floor: Int,
    val seats: Int,
    val roomType: String,
    /** 被占用的小节号集合（如 1, 2, 5, 6） */
    val occupiedPeriods: Set<Int>,
) {
    fun isFreeFor(periods: Collection<Int>): Boolean = periods.none { it in occupiedPeriods }
}

data class FreeClassroomDayData(
    val date: String,
    val termCode: String,
    val week: Int,
    val weekday: Int,
    val periodGroups: List<ClassroomPeriodGroup>,
    val building: CampusBuilding,
    val classrooms: List<ClassroomOccupancy>,
)
