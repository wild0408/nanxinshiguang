package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot

@Immutable
data class EasterEggScheduleInsights(
    val totalCourses: Int = 0,
    val totalWeeklySessions: Int = 0,
    val earlyMorningCount: Int = 0,
    val topBuilding: String? = null,
    val busiestDayOfWeek: Int? = null,
    val busiestDaySessionCount: Int = 0,
    val earliestCourseName: String? = null,
    val earliestStartTime: String? = null,
    val currentWeek: Int? = null,
    val totalWeeks: Int? = null,
)

object EasterEggInsightsCalculator {
    private const val EARLY_MORNING_CUTOFF_MINUTES = 8 * 60 + 30
    private val BUILDING_SUFFIX_REGEX = Regex("""([\u4e00-\u9fa5]{2,}?(?:楼|馆|中心|场|园|院|厅|阁|座|轩))""")
    private val LEADING_TOKEN_REGEX = Regex("""^([\u4e00-\u9fa5]{2,})""")
    private val TIME_HH_MM_REGEX = Regex("""^(\d{1,2}):(\d{2})$""")

    fun compute(
        courses: List<Course>,
        timeSlots: List<TimeSlot>,
        currentWeek: Int?,
        totalWeeks: Int?,
    ): EasterEggScheduleInsights {
        if (courses.isEmpty()) {
            return EasterEggScheduleInsights(
                currentWeek = currentWeek,
                totalWeeks = totalWeeks,
            )
        }

        val slotMap = timeSlots.associateBy { it.number }
        val distinctCourseNames = courses
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        var earlyMorningCount = 0
        val buildingCounts = LinkedHashMap<String, Int>()
        val dayCounts = HashMap<Int, Int>()

        var earliestCourseName: String? = null
        var earliestStartTime: String? = null
        var earliestMinutes = Int.MAX_VALUE
        var earliestDay = Int.MAX_VALUE

        for (course in courses) {
            val resolvedStartTime = resolveStartTime(course, slotMap)
            val startMinutes = resolvedStartTime?.let(::parseMinutes)

            val isEarlyMorning = when {
                startMinutes != null -> startMinutes < EARLY_MORNING_CUTOFF_MINUTES
                !course.isCustomTime && course.startSection == 1 -> true
                else -> false
            }
            if (isEarlyMorning) {
                earlyMorningCount += 1
            }

            extractBuildingName(course.position)?.let { building ->
                buildingCounts[building] = (buildingCounts[building] ?: 0) + 1
            }

            if (course.day in 1..7) {
                dayCounts[course.day] = (dayCounts[course.day] ?: 0) + 1
            }

            val candidateName = course.name.trim()
            if (candidateName.isNotEmpty() && startMinutes != null && resolvedStartTime != null) {
                val isEarlier = startMinutes < earliestMinutes ||
                    (startMinutes == earliestMinutes && course.day < earliestDay)
                if (isEarlier) {
                    earliestMinutes = startMinutes
                    earliestDay = course.day
                    earliestCourseName = candidateName
                    earliestStartTime = resolvedStartTime
                }
            }
        }

        val topBuilding = buildingCounts.entries
            .maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value })
            ?.key

        val busiestEntry = dayCounts.entries
            .maxWithOrNull(
                compareBy<Map.Entry<Int, Int>> { it.value }
                    .thenByDescending { -it.key },
            )

        return EasterEggScheduleInsights(
            totalCourses = distinctCourseNames.size,
            totalWeeklySessions = courses.size,
            earlyMorningCount = earlyMorningCount,
            topBuilding = topBuilding,
            busiestDayOfWeek = busiestEntry?.key,
            busiestDaySessionCount = busiestEntry?.value ?: 0,
            earliestCourseName = earliestCourseName,
            earliestStartTime = earliestStartTime,
            currentWeek = currentWeek,
            totalWeeks = totalWeeks,
        )
    }

    fun extractBuildingName(rawPosition: String): String? {
        val trimmed = rawPosition.trim()
        if (trimmed.isEmpty()) return null

        val suffixMatch = BUILDING_SUFFIX_REGEX.find(trimmed)
        if (suffixMatch != null) {
            return suffixMatch.groupValues[1]
        }

        val leadingMatch = LEADING_TOKEN_REGEX.find(trimmed)
        if (leadingMatch != null) {
            return leadingMatch.groupValues[1]
        }

        return null
    }

    private fun resolveStartTime(course: Course, slotMap: Map<Int, TimeSlot>): String? {
        return if (course.isCustomTime) {
            course.customStartTime?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            val section = course.startSection ?: return null
            slotMap[section]?.startTime?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    private fun parseMinutes(timeStr: String): Int? {
        val match = TIME_HH_MM_REGEX.matchEntire(timeStr.trim()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }
}
