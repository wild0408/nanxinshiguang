package com.wild0408.nanxinshiguang.data.parser

import com.wild0408.nanxinshiguang.data.model.ExamRecord
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

sealed interface ExamParseOutcome {
    data class Success(val records: List<ExamRecord>) : ExamParseOutcome
    data class Invalid(val reason: String) : ExamParseOutcome
}

/**
 * 教务「我的考试安排」（studentWdksapApp / cxxsksap）纯 Kotlin 响应解析器。
 */
object ExamParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val timeRegex = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    fun parse(body: String, expectedTermCode: String? = null): ExamParseOutcome {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return ExamParseOutcome.Invalid("返回体不是有效 JSON")
        if (root.textOf("code") != "0") {
            return ExamParseOutcome.Invalid("接口返回错误码: ${root.textOf("code")}")
        }
        val datas = root["datas"] as? JsonObject
            ?: return ExamParseOutcome.Invalid("缺少 datas 字段")
        val section = datas["cxxsksap"] as? JsonObject
            ?: return ExamParseOutcome.Invalid("缺少 cxxsksap 字段")
        val rows = section["rows"] as? JsonArray
            ?: return ExamParseOutcome.Invalid("缺少 rows 列表")

        val targetTerm = expectedTermCode?.trim().orEmpty()
        val seenIds = mutableSetOf<String>()
        val results = mutableListOf<ExamRecord>()

        rows.forEach { elem ->
            val row = elem as? JsonObject ?: return@forEach
            if (targetTerm.isNotEmpty()) {
                val rowTerm = row.textOf("XNXQDM")
                if (rowTerm.isNotEmpty() && rowTerm != targetTerm) return@forEach
            }
            if (row.textOf("SFAPSJ") != "1") return@forEach

            val dateStr = row.textOf("KSRQ")
            val startStr = row.textOf("KSKSSJ")
            val endStr = row.textOf("KSJSSJ")
            if (dateStr.isEmpty() || startStr.isEmpty() || endStr.isEmpty()) return@forEach
            if (runCatching { LocalDate.parse(dateStr) }.isFailure) return@forEach
            if (!timeRegex.matches(startStr) || !timeRegex.matches(endStr) || endStr < startStr) return@forEach

            val code = row.textOf("KCH")
            val name = row.textOf("KCM").ifEmpty { code }
            if (name.isEmpty()) return@forEach

            val room = row.textOf("JASMC")
            val building = row.textOf("JXLMC")
            val location = room.ifEmpty { building }
            val remark = sanitizeRemark(row.textOf("BZ"))
            val id = "${code.ifEmpty { name }}|$dateStr|$startStr"

            if (seenIds.add(id)) {
                results.add(
                    ExamRecord(
                        id = id,
                        courseCode = code,
                        courseName = name,
                        date = dateStr,
                        startTime = startStr,
                        endTime = endStr,
                        location = location,
                        remark = remark,
                    ),
                )
            }
        }

        val sorted = results.sortedWith(compareBy<ExamRecord> { it.date }.thenBy { it.startTime }.thenBy { it.courseName })
        return ExamParseOutcome.Success(sorted)
    }

    internal fun sanitizeRemark(raw: String): String {
        if (raw.isBlank()) return ""
        return raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("考试审核通过生成") }
            .joinToString("\n")
    }

    private fun JsonObject.textOf(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
