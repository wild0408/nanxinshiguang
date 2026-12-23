package com.wild0408.nanxinshiguang.feature.exam.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class ExamScheduleParserTest {
    @Test
    fun parsesSplitAndCombinedFieldsAndKeepsDistinctExams() {
        val rows = JsonArray(
            listOf(
                row(
                    "KCH" to "13000498",
                    "KCM" to "高等数学A",
                    "SFAPSJ" to "1",
                    "KSRQ" to "2026-12-20",
                    "KSKSSJ" to "09:00",
                    "KSJSSJ" to "11:00",
                    "JASMC" to "明德楼N204",
                ),
                row(
                    "KCH" to "13000498",
                    "KCM" to "高等数学A",
                    "SFAPSJ" to "1",
                    "KSRQ" to "2026-12-20",
                    "KSKSSJ" to "09:00",
                    "KSJSSJ" to "11:00",
                    "JASMC" to "明德楼N204",
                ),
                row(
                    "KCH" to "13000498",
                    "KCM" to "高等数学A",
                    "SFAPSJ" to "1",
                    "KSSJ" to "2026-12-22 14:00-16:00",
                    "JXLMC" to "文德楼",
                ),
                row(
                    "KCH" to "MATH101",
                    "KCM" to "未排考",
                    "SFAPSJ" to "0",
                    "KSRQ" to "",
                ),
            ),
        )

        val records = ExamScheduleParser.parse("2026-2027-1", rows)
        assertEquals(2, records.size)
        assertEquals(listOf("09:00", "14:00"), records.map { it.startTime })
        assertEquals(2, records.map { it.id }.distinct().size)
        assertEquals("2026-12-22", records[1].date)
        assertEquals("文德楼", records[1].location)
    }

    private fun row(vararg pairs: Pair<String, String>): JsonObject =
        JsonObject(pairs.associate { (key, value) -> key to JsonPrimitive(value) })
}
