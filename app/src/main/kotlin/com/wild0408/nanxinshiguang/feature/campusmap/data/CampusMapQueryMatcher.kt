package com.wild0408.nanxinshiguang.feature.campusmap.data

/**
 * 教室/地点字符串到南信大校园地图 POI 的归一化与匹配工具。
 */
object CampusMapQueryMatcher {

    private val strongBuildingRegex = Regex(
        """^(.+?(?:实验楼|教学楼|体育场|体育馆|报告厅|综合楼|行政楼|图书馆|楼|馆|中心|广场|操场|礼堂|台))""",
    )
    private val trailingParenRegex = Regex("""(?:\s*[(（][^()（）]*[)）])+$""")
    private val trailingRoomRegex = Regex(
        """[\s\-－—_/#·]*(?:[A-Za-z]+[0-9A-Za-z\-－—#]*|[0-9]{2,}[A-Za-z0-9\-－—#]*)(?:室|教室|机房|实验室|层|号|F|f)?$""",
    )
    private val trailingZoneLettersRegex = Regex("""[\s\-－—_/#·]*[A-Za-z]+$""")
    private val trailingSeparatorsRegex = Regex("""[\s\-－—_/#·]+$""")

    private val chineseDigitMap = mapOf(
        '一' to '1',
        '二' to '2',
        '三' to '3',
        '四' to '4',
        '五' to '5',
        '六' to '6',
        '七' to '7',
        '八' to '8',
        '九' to '9',
    )

    fun extractCampusBuildingQuery(rawPosition: String): String {
        val trimmed = rawPosition.trim()
        if (trimmed.isEmpty()) return ""

        val buildingMatch = strongBuildingRegex.find(trimmed)
        if (buildingMatch != null) {
            return buildingMatch.groupValues[1].trim()
        }

        val withoutParen = trimmed.replace(trailingParenRegex, "").trim()
        val withoutRoom = withoutParen.replace(trailingRoomRegex, "").trim()
        val withoutZone = withoutRoom
            .replace(trailingZoneLettersRegex, "")
            .replace(trailingSeparatorsRegex, "")
            .trim()
        return withoutZone.ifBlank { withoutRoom.ifBlank { withoutParen.ifBlank { trimmed } } }
    }

    fun matchPoi(rawQuery: String, pois: List<CampusPoi>): CampusPoi? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty() || pois.isEmpty()) return null

        val extracted = extractCampusBuildingQuery(trimmed)
        val candidates = buildCandidateStems(trimmed, extracted)

        // 1. Exact title match
        for (stem in candidates) {
            pois.filter { it.title.equals(stem, ignoreCase = true) }
                .minWithOrNull(poiMatchComparator)
                ?.let { return it }
        }

        // 2. title == "${stem}楼" or title.startsWith(stem)
        for (stem in candidates) {
            if (!stem.endsWith("楼")) {
                pois.filter { it.title.equals("${stem}楼", ignoreCase = true) }
                    .minWithOrNull(poiMatchComparator)
                    ?.let { return it }
            }
            if (stem.length >= 2) {
                pois.filter { it.title.startsWith(stem, ignoreCase = true) }
                    .minWithOrNull(poiMatchComparator)
                    ?.let { return it }
            }
        }

        // 3. stem contains poi.title (longest match >= 2 chars)
        for (stem in candidates) {
            pois.filter { it.title.length >= 2 && stem.contains(it.title, ignoreCase = true) }
                .minWithOrNull(
                    compareByDescending<CampusPoi> { it.title.length }
                        .thenBy { it.buildingPriority() },
                )
                ?.let { return it }
        }

        // 4. poi.title contains stem (preferring teaching buildings / buildings)
        for (stem in candidates) {
            if (stem.length >= 2) {
                pois.filter { it.title.contains(stem, ignoreCase = true) }
                    .minWithOrNull(poiMatchComparator)
                    ?.let { return it }
            }
        }

        return null
    }

    private fun buildCandidateStems(trimmed: String, extracted: String): List<String> {
        val result = LinkedHashSet<String>()
        fun addWithNormalized(value: String) {
            val clean = value.trim()
            if (clean.isEmpty()) return
            result.add(clean)
            val normalizedDigits = normalizeChineseBuildingDigits(clean)
            if (normalizedDigits != clean) {
                result.add(normalizedDigits)
            }
        }

        addWithNormalized(extracted)
        if (extracted != trimmed) {
            addWithNormalized(trimmed)
        }
        if (extracted.endsWith("楼") && extracted.length >= 3) {
            addWithNormalized(extracted.removeSuffix("楼"))
        }
        return result.toList()
    }

    private fun normalizeChineseBuildingDigits(text: String): String =
        text.replace(Regex("""([一二三四五六七八九])号楼""")) { m ->
            val digit = chineseDigitMap[m.groupValues[1][0]] ?: m.groupValues[1][0]
            "${digit}号楼"
        }

    private fun CampusPoi.buildingPriority(): Int = when {
        isTeachingBuilding -> 0
        CampusMapGroup.BUILDING.matches(category) -> 1
        CampusMapGroup.SPORTS.matches(category) -> 2
        else -> 3
    }

    private val poiMatchComparator = compareBy<CampusPoi>(
        { it.buildingPriority() },
        { it.title.length },
    )
}
