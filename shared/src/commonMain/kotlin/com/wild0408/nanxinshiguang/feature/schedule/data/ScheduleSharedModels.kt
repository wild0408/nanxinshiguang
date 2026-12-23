package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.isoDayNumber
import kotlinx.serialization.Serializable

/**
 * 浅色和深色模式下的 ARGB 颜色对（纯 Kotlin 跨平台模型）。
 */
data class DualColor(
    val lightArgb: Int,
    val darkArgb: Int,
)

val DEFAULT_SCHEDULE_COLOR_MAPS: List<DualColor> = listOf(
    DualColor(lightArgb = 0xFFFFCC99.toInt(), darkArgb = 0xFF663300.toInt()),
    DualColor(lightArgb = 0xFFFFE699.toInt(), darkArgb = 0xFF664D00.toInt()),
    DualColor(lightArgb = 0xFFE6FF99.toInt(), darkArgb = 0xFF4D6600.toInt()),
    DualColor(lightArgb = 0xFFCCFF99.toInt(), darkArgb = 0xFF336600.toInt()),
    DualColor(lightArgb = 0xFF99FFB3.toInt(), darkArgb = 0xFF00661A.toInt()),
    DualColor(lightArgb = 0xFF99FFE6.toInt(), darkArgb = 0xFF00664D.toInt()),
    DualColor(lightArgb = 0xFF99FFFF.toInt(), darkArgb = 0xFF006666.toInt()),
    DualColor(lightArgb = 0xFF99E6FF.toInt(), darkArgb = 0xFF004D66.toInt()),
    DualColor(lightArgb = 0xFFB399FF.toInt(), darkArgb = 0xFF1A0066.toInt()),
    DualColor(lightArgb = 0xFFFF99E6.toInt(), darkArgb = 0xFF66004D.toInt()),
    DualColor(lightArgb = 0xFFFF99CC.toInt(), darkArgb = 0xFF660033.toInt()),
    DualColor(lightArgb = 0xFFFF99B3.toInt(), darkArgb = 0xFF66001A.toInt()),
)

enum class ScheduleBorderType {
    NONE,
    SOLID,
    DASHED,
}

enum class ScheduleGridMode {
    SECTION_MODE,
    TIME_24H_MODE,
}

/** 跨平台课表节次时间段模型（与 Room TimeSlot 解耦）。 */
@Serializable
data class ScheduleTimeSlotModel(
    val number: Int,
    val startTime: String,
    val endTime: String,
)

/** 跨平台课表课程条目模型（与 Room Course/CourseWithWeeks 解耦）。 */
@Serializable
data class ScheduleCourseItem(
    val id: String,
    val name: String,
    val teacher: String = "",
    val position: String = "",
    val day: Int,
    val startSection: Int? = null,
    val endSection: Int? = null,
    val isCustomTime: Boolean = false,
    val customStartTime: String? = null,
    val customEndTime: String? = null,
    val colorInt: Int = 0,
    val remark: String? = null,
    val weeks: List<Int> = emptyList(),
)

/** 跨平台周课表合并渲染块（供 Android / Desktop / iOS / 鸿蒙共用）。 */
data class ScheduleMergedBlock(
    val day: Int,
    val startSection: Float,
    val endSection: Float,
    val courses: List<ScheduleCourseItem>,
    val needsProportionalRendering: Boolean = false,
    val isVisualDemoted: Boolean = false,
    val nonActiveRanges: List<Pair<Float, Float>> = emptyList(),
    val clusterCourses: List<ScheduleCourseItem> = emptyList(),
)

/**
 * 跨平台纯 Kotlin 考试日期与虚拟课程映射工具。
 */
object ScheduleExamDateUtils {

    const val EXAM_COURSE_ID_PREFIX = "exam:"
    private val HH_MM_REGEX = Regex("""^\d{2}:\d{2}$""")

    fun isExamCourseId(id: String): Boolean = id.startsWith(EXAM_COURSE_ID_PREFIX)

    fun examIdFromCourseId(courseId: String): String? =
        courseId.takeIf(::isExamCourseId)?.removePrefix(EXAM_COURSE_ID_PREFIX)

    fun parseExamDate(exam: ExamRecord): LocalDate? {
        val raw = exam.date.trim()
        if (raw.isEmpty()) return null
        return runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    fun parseTimeMinutes(raw: String): Int? {
        if (!HH_MM_REGEX.matches(raw)) return null
        val hour = raw.substring(0, 2).toIntOrNull() ?: return null
        val minute = raw.substring(3, 5).toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun weekMondayOf(date: LocalDate, firstDayOfWeek: DayOfWeek): LocalDate {
        val currentDay = date.dayOfWeek.isoDayNumber
        val targetDay = firstDayOfWeek.isoDayNumber
        val daysToSubtract = if (currentDay >= targetDay) {
            currentDay - targetDay
        } else {
            7 - (targetDay - currentDay)
        }
        return LocalDate.fromEpochDays(date.toEpochDays() - daysToSubtract)
    }

    fun toVirtualScheduleCourseItem(
        exam: ExamRecord,
        weekNumber: Int = 0,
    ): ScheduleCourseItem? {
        val date = parseExamDate(exam) ?: return null
        val startStr = exam.startTime.trim()
        val endStr = exam.endTime.trim()
        val startMinutes = parseTimeMinutes(startStr) ?: return null
        val endMinutes = parseTimeMinutes(endStr) ?: return null
        if (endMinutes <= startMinutes) return null

        val cleanRemark = exam.remark.trim()
        return ScheduleCourseItem(
            id = "$EXAM_COURSE_ID_PREFIX${exam.id}",
            name = exam.courseName.trim(),
            teacher = cleanRemark,
            position = exam.location.trim(),
            day = date.dayOfWeek.isoDayNumber,
            startSection = null,
            endSection = null,
            isCustomTime = true,
            customStartTime = startStr,
            customEndTime = endStr,
            colorInt = -1,
            remark = cleanRemark.ifBlank { null },
            weeks = if (weekNumber > 0) listOf(weekNumber) else emptyList(),
        )
    }

    fun examsByWeekMonday(
        exams: List<ExamRecord>,
        firstDayOfWeek: DayOfWeek,
    ): Map<LocalDate, List<ExamRecord>> {
        if (exams.isEmpty()) return emptyMap()
        val grouped = LinkedHashMap<LocalDate, MutableList<Pair<LocalDate, ExamRecord>>>()
        for (exam in exams) {
            val date = parseExamDate(exam) ?: continue
            val weekStart = weekMondayOf(date, firstDayOfWeek)
            grouped.getOrPut(weekStart) { mutableListOf() }.add(date to exam)
        }
        return grouped.mapValues { (_, list) ->
            list.sortedWith(
                compareBy<Pair<LocalDate, ExamRecord>> { it.first }
                    .thenBy { parseTimeMinutes(it.second.startTime.trim()) ?: Int.MAX_VALUE }
                    .thenBy { it.second.startTime.trim() }
                    .thenBy { it.second.courseName },
            ).map { it.second }
        }
    }

    fun examsOnDate(
        exams: List<ExamRecord>,
        date: LocalDate,
    ): List<ExamRecord> {
        if (exams.isEmpty()) return emptyList()
        return exams
            .filter { parseExamDate(it) == date }
            .sortedWith(
                compareBy<ExamRecord> { parseTimeMinutes(it.startTime.trim()) ?: Int.MAX_VALUE }
                    .thenBy { it.startTime.trim() }
                    .thenBy { parseTimeMinutes(it.endTime.trim()) ?: Int.MAX_VALUE }
                    .thenBy { it.courseName },
            )
    }
}

private data class NormalizedSharedCourse(
    val raw: ScheduleCourseItem,
    val start: Float,
    val end: Float,
)

fun timeToSharedGridScale(
    time: LocalTime,
    timeSlots: List<ScheduleTimeSlotModel>,
    mode: ScheduleGridMode,
): Float = when (mode) {
    ScheduleGridMode.TIME_24H_MODE -> 1.0f + (time.hour * 60 + time.minute).toFloat() / 60f
    ScheduleGridMode.SECTION_MODE -> {
        if (timeSlots.isEmpty()) {
            1.0f
        } else {
            val sortedSlots = timeSlots.sortedBy { it.number }
            val firstSlotStart = LocalTime.parse(sortedSlots.first().startTime)
            val lastSlotEnd = LocalTime.parse(sortedSlots.last().endTime)
            when {
                time <= firstSlotStart -> 1.0f
                time >= lastSlotEnd -> (sortedSlots.size + 1).toFloat()
                else -> {
                    val currentSlot = sortedSlots.find {
                        time in LocalTime.parse(it.startTime)..LocalTime.parse(it.endTime)
                    }
                    if (currentSlot != null) {
                        val sTime = LocalTime.parse(currentSlot.startTime)
                        val eTime = LocalTime.parse(currentSlot.endTime)
                        val duration = ((eTime.toSecondOfDay() - sTime.toSecondOfDay()) / 60).coerceAtLeast(1)
                        val elapsed = (time.toSecondOfDay() - sTime.toSecondOfDay()) / 60
                        currentSlot.number.toFloat() + (elapsed.toFloat() / duration)
                    } else {
                        sortedSlots.find { LocalTime.parse(it.startTime) > time }?.number?.toFloat()
                            ?: (sortedSlots.size + 1).toFloat()
                    }
                }
            }
        }
    }
}

/**
 * 跨平台无损展平课表排版调度引擎（与 Room 解耦，Android / Desktop / iOS / 鸿蒙共用）。
 */
fun mergeScheduleCourseItems(
    courses: List<ScheduleCourseItem>,
    timeSlots: List<ScheduleTimeSlotModel>,
    currentWeek: Int,
    mode: ScheduleGridMode = ScheduleGridMode.SECTION_MODE,
): List<ScheduleMergedBlock> {
    if (timeSlots.isEmpty() && mode == ScheduleGridMode.SECTION_MODE) return emptyList()

    val maxSection = if (mode == ScheduleGridMode.TIME_24H_MODE) 24f else timeSlots.size.toFloat()
    val limit = maxSection + 1.0f
    val minSafeHeight = if (mode == ScheduleGridMode.TIME_24H_MODE) 0.0f else 0.3f

    val normalizedList = courses.mapNotNull { c ->
        try {
            val (sTime, eTime) = if (c.isCustomTime) {
                LocalTime.parse(c.customStartTime ?: return@mapNotNull null) to
                    LocalTime.parse(c.customEndTime ?: return@mapNotNull null)
            } else {
                val startSlot = timeSlots.find { it.number == c.startSection } ?: return@mapNotNull null
                val endSlot = timeSlots.find { it.number == c.endSection } ?: return@mapNotNull null
                LocalTime.parse(startSlot.startTime) to LocalTime.parse(endSlot.endTime)
            }
            var finalStart = timeToSharedGridScale(sTime, timeSlots, mode)
            var finalEnd = timeToSharedGridScale(eTime, timeSlots, mode)
            if (finalStart >= limit) {
                finalEnd = limit
                finalStart = limit - minSafeHeight
            } else if (finalEnd <= 1.0f) {
                finalStart = 1.0f
                finalEnd = 1.0f + minSafeHeight
            }
            if (finalEnd - finalStart < minSafeHeight) {
                if (finalEnd + minSafeHeight <= limit) {
                    finalEnd = finalStart + minSafeHeight
                } else {
                    finalStart = finalEnd - minSafeHeight
                }
            }
            NormalizedSharedCourse(
                raw = c,
                start = finalStart.coerceIn(1.0f, limit - 0.1f),
                end = finalEnd.coerceIn(1.0f + 0.1f, limit),
            )
        } catch (_: Exception) {
            null
        }
    }

    val result = mutableListOf<ScheduleMergedBlock>()
    normalizedList.groupBy { it.raw.day }.forEach { (day, dailyCourses) ->
        if (dailyCourses.isEmpty()) return@forEach
        val sorted = dailyCourses.sortedWith(
            compareBy<NormalizedSharedCourse> { it.start }
                .thenByDescending { ScheduleExamDateUtils.isExamCourseId(it.raw.id) }
                .thenByDescending { it.end - it.start },
        )
        val clusters = mutableListOf<MutableList<NormalizedSharedCourse>>()
        for (item in sorted) {
            val targetCluster = clusters.find { cluster ->
                cluster.any { existing ->
                    item.start < existing.end - 0.01f && item.end > existing.start + 0.01f
                }
            }
            if (targetCluster != null) targetCluster.add(item) else clusters.add(mutableListOf(item))
        }
        for (cluster in clusters) {
            val columnEnds = mutableListOf<Float>()
            val itemToColumnIndex = mutableMapOf<NormalizedSharedCourse, Int>()
            for (item in cluster) {
                var assigned = -1
                for (i in columnEnds.indices) {
                    if (columnEnds[i] <= item.start + 0.01f) {
                        columnEnds[i] = item.end
                        assigned = i
                        break
                    }
                }
                if (assigned == -1) {
                    columnEnds.add(item.end)
                    assigned = columnEnds.size - 1
                }
                itemToColumnIndex[item] = assigned
            }
            val sortedClusterCourses = cluster.sortedWith(
                compareByDescending<NormalizedSharedCourse> { ScheduleExamDateUtils.isExamCourseId(it.raw.id) }
                    .thenBy { it.start }
                    .thenBy { itemToColumnIndex[it] ?: 0 },
            ).map { it.raw }
            val totalSubColumns = columnEnds.size
            for (item in cluster) {
                val c = item.raw
                val isExam = ScheduleExamDateUtils.isExamCourseId(c.id)
                val isCurrentWeekActive = isExam || currentWeek in c.weeks
                val myCol = itemToColumnIndex[item] ?: 0
                result.add(
                    ScheduleMergedBlock(
                        day = day,
                        startSection = (item.start - 1f).coerceIn(0f, maxSection),
                        endSection = (item.end - 1f).coerceIn(0f, maxSection),
                        courses = listOf(c),
                        needsProportionalRendering = (mode == ScheduleGridMode.TIME_24H_MODE) || c.isCustomTime,
                        isVisualDemoted = !isCurrentWeekActive,
                        nonActiveRanges = listOf(myCol.toFloat() to totalSubColumns.toFloat()),
                        clusterCourses = sortedClusterCourses,
                    ),
                )
            }
        }
    }
    return result
}
