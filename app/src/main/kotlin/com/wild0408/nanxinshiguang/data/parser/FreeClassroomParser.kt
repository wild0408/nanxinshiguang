package com.wild0408.nanxinshiguang.data.parser

import com.wild0408.nanxinshiguang.data.model.CampusBuilding
import com.wild0408.nanxinshiguang.data.model.ClassroomOccupancy
import com.wild0408.nanxinshiguang.data.model.ClassroomPeriodGroup
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * 教务 EMAP 空闲教室（kxjas）响应解析器。
 */
object FreeClassroomParser {

    fun parseBuildings(rows: JsonArray?): List<CampusBuilding> {
        if (rows == null) return emptyList()
        return rows.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val code = obj.str("JXLDM")
            if (code.isEmpty()) return@mapNotNull null
            val name = obj.str("JXLMC").ifEmpty { code }
            CampusBuilding(code = code, name = name)
        }
    }

    fun parsePeriodGroups(rows: JsonArray?): List<ClassroomPeriodGroup> {
        if (rows == null) return ClassroomPeriodGroup.Defaults
        val parsed = rows.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val start = obj.str("KSJC").toIntOrNull() ?: return@mapNotNull null
            val end = obj.str("JSJC").toIntOrNull() ?: return@mapNotNull null
            if (end < start) return@mapNotNull null
            ClassroomPeriodGroup(
                start = start,
                end = end,
                startTime = obj.str("KSSJ"),
                endTime = obj.str("JSSJ"),
            )
        }.sortedBy { it.start }
        return parsed.ifEmpty { ClassroomPeriodGroup.Defaults }
    }

    fun parseClassrooms(rows: JsonArray?, maxPeriod: Int = 11): List<ClassroomOccupancy> {
        if (rows == null) return emptyList()
        return rows.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val name = obj.str("JASMC")
            if (name.isEmpty()) return@mapNotNull null
            val roomType = obj.str("JASLXMC").ifEmpty { obj.str("JASLXDM_DISPLAY") }
            if (roomType.contains("办公室") || roomType.contains("休息室")) return@mapNotNull null

            val floor = obj.str("LC").toIntOrNull()
                ?: Regex("(\\d)\\d{2}").find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: 1
            val seats = obj.str("SKZWS").toIntOrNull() ?: obj.str("ZWS").toIntOrNull() ?: 0
            val occupied = mutableSetOf<Int>()
            for (p in 1..maxPeriod.coerceIn(1, 14)) {
                val cell = obj.str("JC$p")
                if (isOccupiedCell(cell)) occupied.add(p)
            }
            ClassroomOccupancy(
                name = name,
                floor = floor,
                seats = seats,
                roomType = roomType,
                occupiedPeriods = occupied,
            )
        }
    }

    /** `JCx` 字段形如 `1_01,0_04`，仅当包含 `1_` 开头条目时表示该小节被占用。 */
    internal fun isOccupiedCell(raw: String): Boolean {
        if (raw.isBlank()) return false
        return raw.split(',').any { token ->
            token.trim().startsWith("1_")
        }
    }

    private fun JsonObject.str(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
}
