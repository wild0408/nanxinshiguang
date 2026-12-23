package com.wild0408.nanxinshiguang.feature.exam.data

import com.wild0408.nanxinshiguang.feature.portal.data.portalDisplayText
import com.wild0408.nanxinshiguang.feature.portal.data.portalRawText
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * 教务 `studentWdksapApp / cxxsksap` 考试安排行解析器（跨平台共享）。
 *
 * 兼容两种教务字段格式：
 * - 拆分字段：`KSRQ`、`KSKSSJ`、`KSJSSJ`；
 * - 合并字段：`KSSJ`，如 `2026-12-20 09:00-11:00`。
 */
object ExamScheduleParser {
    private val dateRegex = Regex("""(\d{4}-\d{2}-\d{2})""")
    private val timeRangeRegex = Regex("""(\d{1,2}:\d{2})(?::\d{2})?\s*[-~～至]\s*(\d{1,2}:\d{2})""")
    private val timeRegex = Regex("""^([01]?\d|2[0-3]):([0-5]\d)$""")

    fun parse(semesterCode: String, rows: JsonArray): List<ExamRecord> {
        val seenIds = HashSet<String>()
        val result = mutableListOf<ExamRecord>()

        rows.forEach { element ->
            val row = element as? JsonObject ?: return@forEach
            val arranged = row.portalRawText("SFAPSJ")
            if (!arranged.isNullOrEmpty() && arranged != "1") return@forEach

            val courseCode = row.portalRawText("KCH").orEmpty()
            val courseName = row.portalDisplayText("KCM").orEmpty().ifBlank { courseCode }
            if (courseName.isBlank()) return@forEach

            val combined = row.portalDisplayText("KSSJ").orEmpty()
            val date = (row.portalRawText("KSRQ") ?: row.portalDisplayText("KSRQ"))
                ?.let { dateRegex.find(it)?.groupValues?.getOrNull(1) }
                ?: dateRegex.find(combined)?.groupValues?.getOrNull(1)
            if (date == null || runCatching { LocalDate.parse(date) }.isFailure) return@forEach

            val range = timeRangeRegex.find(combined)
            val start = normalizeTime(row.portalRawText("KSKSSJ") ?: row.portalDisplayText("KSKSSJ"))
                ?: normalizeTime(range?.groupValues?.getOrNull(1))
            val end = normalizeTime(row.portalRawText("KSJSSJ") ?: row.portalDisplayText("KSJSSJ"))
                ?: normalizeTime(range?.groupValues?.getOrNull(2))
            if (start == null || end == null || end < start) return@forEach

            val location = row.portalDisplayText("JASMC", "KSDD", "JXLMC").orEmpty().ifBlank { "待定" }
            val seat = row.portalRawText("ZWH")?.let { "座位号 $it" }.orEmpty()
            val remark = listOf(seat, sanitizeRemark(row.portalRawText("BZ").orEmpty()))
                .filter { it.isNotBlank() }
                .joinToString("\n")

            // 同一门课可能存在多条不同时间/地点的考试记录，ID 必须覆盖区分字段，
            // 避免 LazyColumn 因重复 key 闪退。
            val id = listOf(semesterCode, courseCode.ifBlank { courseName }, date, start, end, location)
                .joinToString("|")
            if (!seenIds.add(id)) return@forEach

            result.add(
                ExamRecord(
                    id = id,
                    courseCode = courseCode,
                    courseName = courseName,
                    date = date,
                    startTime = start,
                    endTime = end,
                    location = location,
                    remark = remark,
                ),
            )
        }

        return result.sortedWith(
            compareBy<ExamRecord> { it.date }.thenBy { it.startTime }.thenBy { it.courseName },
        )
    }

    private fun normalizeTime(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val match = timeRegex.find(value) ?: return null
        val hour = match.groupValues[1].padStart(2, '0')
        val minute = match.groupValues[2]
        return "$hour:$minute"
    }

    private fun sanitizeRemark(raw: String): String = raw.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("考试审核通过生成") }
        .joinToString("\n")
}
