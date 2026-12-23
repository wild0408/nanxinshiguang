package com.wild0408.nanxinshiguang.feature.portal.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * 统一门户/教务 EMAP 课表行解析出的课程数据（与 UI、Android 无关的纯数据，跨平台共享）。
 */
data class PortalCourseRow(
    val name: String,
    val teacher: String,
    val position: String,
    val day: Int,
    val startSection: Int,
    val endSection: Int,
    val weeks: List<Int>,
)

fun parsePortalCourseRow(element: JsonElement): PortalCourseRow? {
    val obj = element as? JsonObject ?: return null
    val name = obj.portalDisplayText("KCM") ?: return null
    val day = obj.portalRawText("SKXQ")?.toIntOrNull()?.takeIf { it in 1..7 } ?: return null
    val startSection = obj.portalRawText("KSJC")?.toIntOrNull()?.takeIf { it > 0 } ?: return null
    val endSection = obj.portalRawText("JSJC")?.toIntOrNull()?.takeIf { it >= startSection } ?: return null
    val weeks = obj.portalRawText("SKZC").orEmpty().mapIndexedNotNull { weekIndex, value ->
        (weekIndex + 1).takeIf { value == '1' }
    }
    if (weeks.isEmpty()) return null

    val campus = obj.portalDisplayText("XXXQDM").orEmpty()
    val room = obj.portalDisplayText("JASMC").orEmpty()
    val position = when {
        campus.isNotBlank() && room.isNotBlank() -> "$room（$campus）"
        room.isNotBlank() -> room
        campus.isNotBlank() -> campus
        else -> "待定"
    }
    val teacher = obj.portalDisplayText("SKJS").orEmpty()
        .split(Regex("[\\/、,，]"))
        .firstOrNull()
        ?.trim()
        .orEmpty()
        .ifBlank { "未知" }

    return PortalCourseRow(
        name = name,
        teacher = teacher,
        position = position,
        day = day,
        startSection = startSection,
        endSection = endSection,
        weeks = weeks,
    )
}

/** 优先读取 `KEY_DISPLAY`，其次 `KEY`；空串与 "null" 都视为无值。 */
fun JsonObject.portalDisplayText(vararg keys: String): String? = keys.asSequence()
    .mapNotNull { key ->
        sequenceOf("${key}_DISPLAY", key).mapNotNull { candidate ->
            runCatching { this[candidate]?.jsonPrimitive?.contentOrNull?.trim() }.getOrNull()
        }.firstOrNull { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }
    .firstOrNull()

/** 只读取原始键（不尝试 `_DISPLAY`）。 */
fun JsonObject.portalRawText(vararg keys: String): String? = keys.asSequence()
    .mapNotNull { key ->
        runCatching {
            val primitive = this[key] as? JsonPrimitive
            primitive?.contentOrNull?.trim()
        }.getOrNull()
    }
    .firstOrNull { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

/** 从 `datas.<name>.rows` 取出数组，不存在时返回 null。 */
fun JsonObject.portalSectionRows(name: String): JsonArray? =
    ((this["datas"] as? JsonObject)?.get(name) as? JsonObject)?.let { it["rows"] as? JsonArray }
