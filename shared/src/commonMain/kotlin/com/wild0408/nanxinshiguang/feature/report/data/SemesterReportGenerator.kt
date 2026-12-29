package com.wild0408.nanxinshiguang.feature.report.data

/**
 * 「本学期校园报告」纯 KMP 聚合引擎：
 * 仅汇总课表节律与非敏感校园足迹，彻底剔除财务余额与绩点等隐私字段。
 */
object SemesterReportGenerator {

    private val DAY_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun generate(
        studentName: String,
        studentId: String,
        semesterName: String,
        generatedDate: String,
        courses: List<SemesterCourseEntry>,
        libraryLoansCount: Int? = null,
        sevenMaRideCount: Int? = null,
        sevenMaTotalKm: Double? = null,
    ): SemesterReportSnapshot {
        val uniqueCourses = courses
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .size

        val dayCounts = IntArray(7)
        val buildingVisits = linkedMapOf<String, Int>()
        var totalSessions = 0
        var earlyMorningCount = 0
        var weekendSessions = 0

        for (course in courses) {
            val weekOccurrences = course.weeks.distinct().size.coerceAtLeast(1)
            val sectionSpan = (course.endSection - course.startSection + 1).coerceAtLeast(1)
            totalSessions += weekOccurrences * sectionSpan

            if (course.dayOfWeek in 1..7) {
                dayCounts[course.dayOfWeek - 1] += weekOccurrences
            }
            if (course.startSection == 1) {
                earlyMorningCount += weekOccurrences
            }
            if (course.dayOfWeek == 6 || course.dayOfWeek == 7) {
                weekendSessions += weekOccurrences
            }

            val building = extractBuildingName(course.location)
            if (building != null) {
                buildingVisits[building] = (buildingVisits[building] ?: 0) + weekOccurrences
            }
        }

        val maxDaySessions = dayCounts.maxOrNull() ?: 0
        val busiestDayIndex = if (maxDaySessions > 0) dayCounts.indexOfFirst { it == maxDaySessions } else -1
        val busiestDayOfWeek = if (busiestDayIndex >= 0) busiestDayIndex + 1 else null
        val busiestDayLabel = if (busiestDayIndex in DAY_LABELS.indices) DAY_LABELS[busiestDayIndex] else "--"

        val topBuildingEntry = buildingVisits.entries.maxByOrNull { it.value }
        val topBuilding = topBuildingEntry?.key
        val topBuildingVisits = topBuildingEntry?.value ?: 0

        val personaTag = resolvePersonaTag(
            earlyMorningCount = earlyMorningCount,
            totalSessions = totalSessions,
            weekendSessions = weekendSessions,
            libraryLoans = libraryLoansCount ?: 0,
            sevenMaRides = sevenMaRideCount ?: 0,
        )

        return SemesterReportSnapshot(
            studentName = studentName.trim().ifBlank { "南信学子" },
            studentId = studentId.trim(),
            semesterName = semesterName.trim().ifBlank { "本学期" },
            generatedDate = generatedDate.trim(),
            totalUniqueCourses = uniqueCourses,
            totalSemesterSessions = totalSessions,
            earlyMorningCount = earlyMorningCount,
            weekendSessionCount = weekendSessions,
            busiestDayOfWeek = busiestDayOfWeek,
            busiestDayLabel = busiestDayLabel,
            busiestDaySessions = maxDaySessions,
            topBuilding = topBuilding,
            topBuildingVisits = topBuildingVisits,
            weeklyDayDistribution = dayCounts.toList(),
            libraryLoansCount = libraryLoansCount?.takeIf { it > 0 },
            sevenMaRideCount = sevenMaRideCount?.takeIf { it > 0 },
            sevenMaTotalKm = sevenMaTotalKm?.takeIf { it > 0.0 },
            personaTag = personaTag,
        )
    }

    internal fun extractBuildingName(rawLocation: String): String? {
        val cleaned = rawLocation.trim()
        if (cleaned.isEmpty()) return null
        val buildingSuffixIndex = listOf('楼', '馆', '堂', '院', '场', '心')
            .map { cleaned.indexOf(it) }
            .filter { it >= 1 }
            .minOrNull()
        if (buildingSuffixIndex != null) {
            return cleaned.substring(0, buildingSuffixIndex + 1)
        }
        val prefix = cleaned.takeWhile { !it.isDigit() && it !in listOf(' ', '-', '_', '(', '（') }.trim()
        return prefix.ifEmpty { cleaned.take(6) }
    }

    private fun resolvePersonaTag(
        earlyMorningCount: Int,
        totalSessions: Int,
        weekendSessions: Int,
        libraryLoans: Int,
        sevenMaRides: Int,
    ): String = when {
        earlyMorningCount >= 40 -> "早八特种兵"
        totalSessions >= 320 -> "满课能量体"
        libraryLoans >= 8 -> "图书馆常客"
        sevenMaRides >= 20 -> "校园追风客"
        weekendSessions >= 8 -> "周末进修生"
        totalSessions > 0 -> "龙山漫步者"
        else -> "南信新程"
    }
}
