package com.wild0408.nanxinshiguang.feature.report.data

import kotlin.math.roundToInt

/**
 * 「本学期校园报告」纯 KMP 聚合引擎：
 * 汇总课表、一卡通、图书馆、7MA 骑行与成绩数据，生成可展示与可导出长图的学期快照。
 */
object SemesterReportGenerator {

    private val DAY_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun generate(
        studentName: String,
        studentId: String,
        semesterName: String,
        generatedDate: String,
        courses: List<SemesterCourseEntry>,
        campusCardBalanceYuan: Double? = null,
        campusCardMonthExpenseYuan: Double? = null,
        campusCardTopCategory: String? = null,
        libraryCurrentLoans: Int? = null,
        libraryHistoryCount: Int? = null,
        sevenMaRideCount: Int? = null,
        sevenMaTotalKm: Double? = null,
        gpa: Double? = null,
        totalCredits: Double? = null,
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
        val busiestDayLabel = if (busiestDayIndex in DAY_LABELS.indices) DAY_LABELS[busiestDayIndex] else "暂无"

        val topBuildingEntry = buildingVisits.entries.maxByOrNull { it.value }
        val topBuilding = topBuildingEntry?.key
        val topBuildingVisits = topBuildingEntry?.value ?: 0

        val (personaTitle, personaSubtitle) = resolvePersona(
            earlyMorningCount = earlyMorningCount,
            totalSessions = totalSessions,
            weekendSessions = weekendSessions,
            libraryLoans = (libraryCurrentLoans ?: 0) + (libraryHistoryCount ?: 0),
            sevenMaRides = sevenMaRideCount ?: 0,
            gpa = gpa,
        )

        val highlights = buildList {
            if (earlyMorningCount > 0) {
                add(SemesterReportHighlight("早八出勤", "${earlyMorningCount} 次"))
            }
            if (topBuilding != null) {
                add(SemesterReportHighlight("最常去", topBuilding))
            }
            if (busiestDayOfWeek != null) {
                add(SemesterReportHighlight("最忙星期", busiestDayLabel))
            }
            if (weekendSessions > 0) {
                add(SemesterReportHighlight("周末加练", "${weekendSessions} 次"))
            }
            if (gpa != null && gpa > 0.0) {
                val rounded = (gpa * 100.0).roundToInt() / 100.0
                add(SemesterReportHighlight("平均绩点", rounded.toString()))
            }
            if (sevenMaTotalKm != null && sevenMaTotalKm > 0.0) {
                val rounded = (sevenMaTotalKm * 10.0).roundToInt() / 10.0
                add(SemesterReportHighlight("骑行里程", "${rounded} km"))
            }
        }.take(4)

        return SemesterReportSnapshot(
            studentName = studentName.trim().ifBlank { "南信学子" },
            studentId = studentId.trim(),
            semesterName = semesterName.trim().ifBlank { "当前学期" },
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
            campusCardBalanceYuan = campusCardBalanceYuan,
            campusCardMonthExpenseYuan = campusCardMonthExpenseYuan,
            campusCardTopCategory = campusCardTopCategory?.takeIf { it.isNotBlank() },
            libraryCurrentLoans = libraryCurrentLoans,
            libraryHistoryCount = libraryHistoryCount,
            sevenMaRideCount = sevenMaRideCount,
            sevenMaTotalKm = sevenMaTotalKm,
            gpa = gpa,
            totalCredits = totalCredits,
            personaTitle = personaTitle,
            personaSubtitle = personaSubtitle,
            highlights = highlights,
        )
    }

    /**
     * 从教室字符串中提取教学楼名称，例如：
     * - `明德楼S302` -> `明德楼`
     * - `尚贤楼204` -> `尚贤楼`
     * - `中苑操场` -> `中苑操场`
     */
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

    private fun resolvePersona(
        earlyMorningCount: Int,
        totalSessions: Int,
        weekendSessions: Int,
        libraryLoans: Int,
        sevenMaRides: Int,
        gpa: Double?,
    ): Pair<String, String> = when {
        gpa != null && gpa >= 4.0 ->
            "满绩领航者" to "绩点稳居前列，每一份专注都在发光"
        earlyMorningCount >= 40 ->
            "早八特种兵" to "龙山清晨的第一缕风，见证了你的 $earlyMorningCount 次早八"
        totalSessions >= 320 ->
            "满课能量体" to "本学期累计 $totalSessions 节课时，脚步从未停歇"
        libraryLoans >= 8 ->
            "图书馆常驻客" to "书页翻动之间，悄悄把学期过得丰盈"
        sevenMaRides >= 20 ->
            "校园追风骑士" to "穿梭在东西中三苑之间，把校园风景踩在脚下"
        weekendSessions >= 8 ->
            "周末进修生" to "连周末也在充实自己，未来定不负耕耘"
        totalSessions > 0 ->
            "松弛感漫步者" to "张弛有度，在龙山校园里按自己的节奏前行"
        else ->
            "南信新程启航" to "导入课表或绑定门户，解锁你的专属学期记忆"
    }
}
