package com.wild0408.nanxinshiguang.feature.report.data

/**
 * 供「本学期校园报告」聚合的跨平台课程输入条目（与数据库实体解耦）。
 */
data class SemesterCourseEntry(
    val name: String,
    val dayOfWeek: Int,
    val startSection: Int,
    val endSection: Int,
    val weeks: List<Int>,
    val location: String = "",
    val teacher: String = "",
)

/**
 * 「本学期校园报告」聚合快照：
 * 仅保留课表节奏与非敏感校园足迹，不包含余额、消费、GPA 等敏感隐私信息。
 */
data class SemesterReportSnapshot(
    val studentName: String,
    val studentId: String,
    val semesterName: String,
    val generatedDate: String,
    val totalUniqueCourses: Int,
    val totalSemesterSessions: Int,
    val earlyMorningCount: Int,
    val weekendSessionCount: Int,
    val busiestDayOfWeek: Int?,
    val busiestDayLabel: String,
    val busiestDaySessions: Int,
    val topBuilding: String?,
    val topBuildingVisits: Int,
    val weeklyDayDistribution: List<Int>,
    val libraryLoansCount: Int? = null,
    val sevenMaRideCount: Int? = null,
    val sevenMaTotalKm: Double? = null,
    val personaTag: String,
)
