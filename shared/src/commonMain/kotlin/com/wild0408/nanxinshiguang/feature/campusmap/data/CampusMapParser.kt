package com.wild0408.nanxinshiguang.feature.campusmap.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

object CampusMapParser {

    private val json = Json { ignoreUnknownKeys = true }
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun parseMainCampusPois(rawJson: String): List<CampusPoi> {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return emptyList()
        val data = root["data"]?.jsonArray ?: return emptyList()

        val result = mutableListOf<CampusPoi>()
        val seenIds = mutableSetOf<Long>()

        for (element in data) {
            val obj = element as? JsonObject ?: continue
            val campus = obj.stringField("xiaoqu")
            // 首期只加载校本部（xiaoqu == "1"）
            if (campus != "1") continue

            val id = (obj["id"] as? JsonPrimitive)?.longOrNull ?: continue
            if (!seenIds.add(id)) continue

            val title = cleanText(obj.stringField("title"))
            if (title.isEmpty()) continue

            val x = obj.floatField("lng") ?: continue
            val y = obj.floatField("lat") ?: continue
            if (x < 0f || x > CampusMapProjection.MAP_SIZE || y < 0f || y > CampusMapProjection.MAP_SIZE) {
                continue
            }

            result += CampusPoi(
                id = id,
                title = title,
                x = x,
                y = y,
                category = obj.stringField("category"),
                brief = cleanText(obj.stringField("brief")),
                address = cleanText(obj.stringField("address")),
                img = obj.stringField("img"),
                thumbImg = obj.stringField("thumbimg"),
                pano = obj.stringField("pano"),
            )
        }
        return result
    }

    fun parseWalkRoute(
        rawText: String,
        fromLabel: String,
        toPoi: CampusPoi,
    ): CampusWalkRoute? {
        val parts = rawText.trim().split("|")
        if (parts.size < 2) return null
        val xs = parts[0].split(",").mapNotNull { it.trim().toFloatOrNull() }
        val ys = parts[1].split(",").mapNotNull { it.trim().toFloatOrNull() }
        val count = minOf(xs.size, ys.size)
        if (count < 2) return null

        val points = List(count) { idx -> CampusMapPoint(xs[idx], ys[idx]) }
        return CampusWalkRoute(
            fromLabel = fromLabel,
            toPoi = toPoi,
            points = points,
            distanceMeters = CampusMapProjection.estimateWalkDistanceMeters(points),
        )
    }

    fun parseLngLatToPixel(rawJson: String): CampusMapPoint? {
        val obj = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val x = obj.floatField("x") ?: return null
        val y = obj.floatField("y") ?: return null
        if (x < 0f || x > CampusMapProjection.MAP_SIZE || y < 0f || y > CampusMapProjection.MAP_SIZE) {
            return null
        }
        return CampusMapPoint(x, y)
    }

    private fun JsonObject.stringField(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.floatField(key: String): Float? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return prim.doubleOrNull?.toFloat() ?: prim.contentOrNull?.trim()?.toFloatOrNull()
    }

    private fun cleanText(raw: String): String {
        if (raw.isEmpty()) return ""
        val noTags = HTML_TAG_REGEX.replace(raw, " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
        return WHITESPACE_REGEX.replace(noTags, " ").trim()
    }
}
