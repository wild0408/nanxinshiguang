package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWeek
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

/**
 * 纯 Kotlin 考试-课表映射工具（零 Android / Compose 依赖，可直接在 JVM 单元测试）。
 *
 * 负责将教务同步的 [ExamRecord] 转换为课表渲染层可消费的虚拟 [CourseWithWeeks]，
 * 并提供按周起始日分组及按自然日查询的纯函数。
 */
object ScheduleExamMapper {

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

    /**
     * 将任意日期对齐到所属周的起始日（由 [firstDayOfWeek] 决定，如周一或周日）。
     */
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

    /**
     * 将单场考试转换为虚拟 [CourseWithWeeks]。
     * 若日期非法、起止时间不符合 `HH:mm` 或 `endTime <= startTime`，返回 `null`。
     */
    fun toVirtualCourseWithWeeks(
        exam: ExamRecord,
        courseTableId: String,
        weekNumber: Int = 0,
    ): CourseWithWeeks? {
        val date = parseExamDate(exam) ?: return null
        val startStr = exam.startTime.trim()
        val endStr = exam.endTime.trim()
        val startMinutes = parseTimeMinutes(startStr) ?: return null
        val endMinutes = parseTimeMinutes(endStr) ?: return null
        if (endMinutes <= startMinutes) return null

        val virtualId = "$EXAM_COURSE_ID_PREFIX${exam.id}"
        val cleanRemark = exam.remark.trim()
        val course = Course(
            id = virtualId,
            courseTableId = courseTableId,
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
        )
        val weeks = if (weekNumber > 0) {
            listOf(CourseWeek(courseId = virtualId, weekNumber = weekNumber))
        } else {
            emptyList()
        }
        return CourseWithWeeks(course = course, weeks = weeks)
    }

    /**
     * 按所属周起始日（[weekMondayOf]）对考试进行分组，自动忽略日期非法的记录；
     * 组内按考试日期、开始时间、课程名稳定排序。
     */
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

    /**
     * 返回指定自然日 [date] 的全部考试，按开始时间升序排列。
     */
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

    private fun parseTimeMinutes(raw: String): Int? {
        if (!HH_MM_REGEX.matches(raw)) return null
        val hour = raw.substring(0, 2).toIntOrNull() ?: return null
        val minute = raw.substring(3, 5).toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }
}
