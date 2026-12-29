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
 * 学期报告亮点标签。
 */
data class SemesterReportHighlight(
    val label: String,
    val value: String,
)

/**
 * 「本学期校园报告」聚合快照，用于页面展示与液态玻璃长图渲染。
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
    val campusCardBalanceYuan: Double? = null,
    val campusCardMonthExpenseYuan: Double? = null,
    val campusCardTopCategory: String? = null,
    val libraryCurrentLoans: Int? = null,
    val libraryHistoryCount: Int? = null,
    val sevenMaRideCount: Int? = null,
    val sevenMaTotalKm: Double? = null,
    val gpa: Double? = null,
    val totalCredits: Double? = null,
    val personaTitle: String,
    val personaSubtitle: String,
    val highlights: List<SemesterReportHighlight>,
)
