package com.wild0408.nanxinshiguang.feature.servicehub.data

import kotlinx.serialization.Serializable

/**
 * 服务页卡片的逻辑网格尺寸（以手机 4 列为基准）。
 */
@Serializable
enum class ServiceCardSpan(
    val cols: Int,
    val rows: Int,
    val label: String,
) {
    ONE_BY_ONE(cols = 1, rows = 1, label = "1×1"),
    TWO_BY_ONE(cols = 2, rows = 1, label = "2×1"),
    TWO_BY_TWO(cols = 2, rows = 2, label = "2×2"),
    FOUR_BY_ONE(cols = 4, rows = 1, label = "4×1"),
    FOUR_BY_TWO(cols = 4, rows = 2, label = "4×2"),
    FOUR_BY_THREE(cols = 4, rows = 3, label = "4×3"),
}

/**
 * 卡片库分类（与原有服务页分区一一对应）。
 */
enum class ServiceCardCategory {
    ASSETS,
    ACADEMIC,
    CAMPUS_LIFE,
    BULLETIN,
    SECTION,
}

/**
 * 服务页所有可用卡片类型。
 */
@Serializable
enum class ServiceCardType(
    val category: ServiceCardCategory,
    val defaultSpan: ServiceCardSpan,
    val supportedSpans: List<ServiceCardSpan>,
    val allowMultiple: Boolean = false,
) {
    CAMPUS_CARD(
        category = ServiceCardCategory.ASSETS,
        defaultSpan = ServiceCardSpan.TWO_BY_TWO,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
            ServiceCardSpan.FOUR_BY_ONE,
            ServiceCardSpan.FOUR_BY_TWO,
        ),
    ),
    ELECTRICITY(
        category = ServiceCardCategory.ASSETS,
        defaultSpan = ServiceCardSpan.TWO_BY_TWO,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
            ServiceCardSpan.FOUR_BY_ONE,
            ServiceCardSpan.FOUR_BY_TWO,
        ),
    ),
    WEATHER(
        category = ServiceCardCategory.CAMPUS_LIFE,
        defaultSpan = ServiceCardSpan.FOUR_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
            ServiceCardSpan.FOUR_BY_ONE,
            ServiceCardSpan.FOUR_BY_TWO,
        ),
    ),
    NOW_ACTION(
        category = ServiceCardCategory.ASSETS,
        defaultSpan = ServiceCardSpan.FOUR_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
            ServiceCardSpan.FOUR_BY_ONE,
            ServiceCardSpan.FOUR_BY_TWO,
        ),
    ),
    GRADE(
        category = ServiceCardCategory.ACADEMIC,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
            ServiceCardSpan.FOUR_BY_TWO,
        ),
    ),
    EXAM(
        category = ServiceCardCategory.ACADEMIC,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
            ServiceCardSpan.FOUR_BY_ONE,
            ServiceCardSpan.FOUR_BY_TWO,
        ),
    ),
    FREE_CLASSROOM(
        category = ServiceCardCategory.ACADEMIC,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
        ),
    ),
    POCKET_UNI(
        category = ServiceCardCategory.ACADEMIC,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
        ),
    ),
    SEVEN_MA(
        category = ServiceCardCategory.CAMPUS_LIFE,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
            ServiceCardSpan.FOUR_BY_ONE,
            ServiceCardSpan.FOUR_BY_TWO,
        ),
    ),
    EXPRESS(
        category = ServiceCardCategory.CAMPUS_LIFE,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.TWO_BY_TWO,
            ServiceCardSpan.FOUR_BY_ONE,
            ServiceCardSpan.FOUR_BY_TWO,
        ),
    ),
    CAMPUS_MAP(
        category = ServiceCardCategory.CAMPUS_LIFE,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
        ),
    ),
    BUS_MAP(
        category = ServiceCardCategory.CAMPUS_LIFE,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
        ),
    ),
    BOOKING(
        category = ServiceCardCategory.CAMPUS_LIFE,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
        ),
    ),
    LIBRARY(
        category = ServiceCardCategory.CAMPUS_LIFE,
        defaultSpan = ServiceCardSpan.TWO_BY_ONE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
        ),
    ),
    BULLETIN(
        category = ServiceCardCategory.BULLETIN,
        defaultSpan = ServiceCardSpan.FOUR_BY_THREE,
        supportedSpans = listOf(
            ServiceCardSpan.ONE_BY_ONE,
            ServiceCardSpan.TWO_BY_ONE,
            ServiceCardSpan.FOUR_BY_ONE,
            ServiceCardSpan.FOUR_BY_TWO,
            ServiceCardSpan.FOUR_BY_THREE,
        ),
    ),
    SECTION_HEADER(
        category = ServiceCardCategory.SECTION,
        defaultSpan = ServiceCardSpan.FOUR_BY_ONE,
        supportedSpans = listOf(ServiceCardSpan.FOUR_BY_ONE),
        allowMultiple = true,
    );

    val isSectionHeader: Boolean
        get() = this == SECTION_HEADER

    val isResizable: Boolean
        get() = supportedSpans.size > 1

    fun normalizeSpan(candidate: ServiceCardSpan): ServiceCardSpan {
        return if (candidate in supportedSpans) candidate else defaultSpan
    }

    companion object {
        val functionalTypes: List<ServiceCardType> = entries.filter { !it.isSectionHeader }
    }
}

/**
 * 预置分区标题键，确保三语自动本地化。
 */
object ServiceSectionPresets {
    const val ASSETS = "assets"
    const val ACADEMIC = "academic"
    const val CAMPUS_LIFE = "campus_life"
    const val BULLETIN = "bulletin"

    val allPresetKeys: List<String> = listOf(ASSETS, ACADEMIC, CAMPUS_LIFE, BULLETIN)
}

/**
 * 画布上的单个卡片实例。
 */
@Serializable
data class ServiceLayoutItem(
    val id: String,
    val type: ServiceCardType,
    val span: ServiceCardSpan = type.defaultSpan,
    val sectionPresetKey: String? = null,
    val customTitle: String? = null,
) {
    val normalizedSpan: ServiceCardSpan
        get() = type.normalizeSpan(span)
}

/**
 * 持久化到磁盘的服务页布局配置。
 *
 * [knownFunctionalTypes] 记录用户已经见过的业务卡片类型：
 * - 用户手动删除某张卡片后不会在下次启动时擅自复活；
 * - 应用未来版本新增新服务卡片时，可检测到未出现在 [knownFunctionalTypes] 中并自动追加到画布末尾。
 */
@Serializable
data class ServiceLayoutConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val items: List<ServiceLayoutItem> = defaultItems(),
    val knownFunctionalTypes: List<ServiceCardType> = ServiceCardType.functionalTypes,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 3

        fun defaultItems(): List<ServiceLayoutItem> = presetItems(ServiceLayoutPreset.BALANCED)

        fun presetItems(preset: ServiceLayoutPreset): List<ServiceLayoutItem> = when (preset) {
            ServiceLayoutPreset.BALANCED -> listOf(
                ServiceLayoutItem(ServiceCardType.WEATHER.name, ServiceCardType.WEATHER, ServiceCardSpan.FOUR_BY_ONE),
                ServiceLayoutItem(ServiceCardType.NOW_ACTION.name, ServiceCardType.NOW_ACTION, ServiceCardSpan.FOUR_BY_ONE),
                ServiceLayoutItem(ServiceCardType.CAMPUS_CARD.name, ServiceCardType.CAMPUS_CARD, ServiceCardSpan.TWO_BY_TWO),
                ServiceLayoutItem(ServiceCardType.ELECTRICITY.name, ServiceCardType.ELECTRICITY, ServiceCardSpan.TWO_BY_TWO),
                ServiceLayoutItem(
                    id = "section_${ServiceSectionPresets.ACADEMIC}",
                    type = ServiceCardType.SECTION_HEADER,
                    span = ServiceCardSpan.FOUR_BY_ONE,
                    sectionPresetKey = ServiceSectionPresets.ACADEMIC,
                ),
                ServiceLayoutItem(ServiceCardType.GRADE.name, ServiceCardType.GRADE, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.EXAM.name, ServiceCardType.EXAM, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.FREE_CLASSROOM.name, ServiceCardType.FREE_CLASSROOM, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.POCKET_UNI.name, ServiceCardType.POCKET_UNI, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(
                    id = "section_${ServiceSectionPresets.CAMPUS_LIFE}",
                    type = ServiceCardType.SECTION_HEADER,
                    span = ServiceCardSpan.FOUR_BY_ONE,
                    sectionPresetKey = ServiceSectionPresets.CAMPUS_LIFE,
                ),
                ServiceLayoutItem(ServiceCardType.SEVEN_MA.name, ServiceCardType.SEVEN_MA, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.EXPRESS.name, ServiceCardType.EXPRESS, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.CAMPUS_MAP.name, ServiceCardType.CAMPUS_MAP, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.BUS_MAP.name, ServiceCardType.BUS_MAP, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.BOOKING.name, ServiceCardType.BOOKING, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.LIBRARY.name, ServiceCardType.LIBRARY, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(
                    id = "section_${ServiceSectionPresets.BULLETIN}",
                    type = ServiceCardType.SECTION_HEADER,
                    span = ServiceCardSpan.FOUR_BY_ONE,
                    sectionPresetKey = ServiceSectionPresets.BULLETIN,
                ),
                ServiceLayoutItem(ServiceCardType.BULLETIN.name, ServiceCardType.BULLETIN, ServiceCardSpan.FOUR_BY_THREE),
            )

            ServiceLayoutPreset.MINIMAL_ICONS -> listOf(
                ServiceLayoutItem(ServiceCardType.WEATHER.name, ServiceCardType.WEATHER, ServiceCardSpan.FOUR_BY_ONE),
                ServiceLayoutItem(ServiceCardType.NOW_ACTION.name, ServiceCardType.NOW_ACTION, ServiceCardSpan.FOUR_BY_ONE),
                ServiceLayoutItem(ServiceCardType.CAMPUS_CARD.name, ServiceCardType.CAMPUS_CARD, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.ELECTRICITY.name, ServiceCardType.ELECTRICITY, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.EXPRESS.name, ServiceCardType.EXPRESS, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.SEVEN_MA.name, ServiceCardType.SEVEN_MA, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.CAMPUS_MAP.name, ServiceCardType.CAMPUS_MAP, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.BUS_MAP.name, ServiceCardType.BUS_MAP, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.GRADE.name, ServiceCardType.GRADE, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.EXAM.name, ServiceCardType.EXAM, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.FREE_CLASSROOM.name, ServiceCardType.FREE_CLASSROOM, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.POCKET_UNI.name, ServiceCardType.POCKET_UNI, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.BOOKING.name, ServiceCardType.BOOKING, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.LIBRARY.name, ServiceCardType.LIBRARY, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.BULLETIN.name, ServiceCardType.BULLETIN, ServiceCardSpan.TWO_BY_ONE),
            )

            ServiceLayoutPreset.DASHBOARD_RICH -> listOf(
                ServiceLayoutItem(ServiceCardType.WEATHER.name, ServiceCardType.WEATHER, ServiceCardSpan.FOUR_BY_TWO),
                ServiceLayoutItem(ServiceCardType.NOW_ACTION.name, ServiceCardType.NOW_ACTION, ServiceCardSpan.FOUR_BY_TWO),
                ServiceLayoutItem(ServiceCardType.CAMPUS_CARD.name, ServiceCardType.CAMPUS_CARD, ServiceCardSpan.TWO_BY_TWO),
                ServiceLayoutItem(ServiceCardType.ELECTRICITY.name, ServiceCardType.ELECTRICITY, ServiceCardSpan.TWO_BY_TWO),
                ServiceLayoutItem(ServiceCardType.EXPRESS.name, ServiceCardType.EXPRESS, ServiceCardSpan.FOUR_BY_TWO),
                ServiceLayoutItem(ServiceCardType.SEVEN_MA.name, ServiceCardType.SEVEN_MA, ServiceCardSpan.FOUR_BY_TWO),
                ServiceLayoutItem(ServiceCardType.GRADE.name, ServiceCardType.GRADE, ServiceCardSpan.FOUR_BY_TWO),
                ServiceLayoutItem(ServiceCardType.EXAM.name, ServiceCardType.EXAM, ServiceCardSpan.TWO_BY_TWO),
                ServiceLayoutItem(ServiceCardType.POCKET_UNI.name, ServiceCardType.POCKET_UNI, ServiceCardSpan.TWO_BY_TWO),
                ServiceLayoutItem(ServiceCardType.CAMPUS_MAP.name, ServiceCardType.CAMPUS_MAP, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.BUS_MAP.name, ServiceCardType.BUS_MAP, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.FREE_CLASSROOM.name, ServiceCardType.FREE_CLASSROOM, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.LIBRARY.name, ServiceCardType.LIBRARY, ServiceCardSpan.ONE_BY_ONE),
                ServiceLayoutItem(ServiceCardType.BULLETIN.name, ServiceCardType.BULLETIN, ServiceCardSpan.FOUR_BY_TWO),
            )

            ServiceLayoutPreset.EXAM_SPRINT -> listOf(
                ServiceLayoutItem(ServiceCardType.NOW_ACTION.name, ServiceCardType.NOW_ACTION, ServiceCardSpan.FOUR_BY_ONE),
                ServiceLayoutItem(ServiceCardType.EXAM.name, ServiceCardType.EXAM, ServiceCardSpan.FOUR_BY_TWO),
                ServiceLayoutItem(ServiceCardType.FREE_CLASSROOM.name, ServiceCardType.FREE_CLASSROOM, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.LIBRARY.name, ServiceCardType.LIBRARY, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.GRADE.name, ServiceCardType.GRADE, ServiceCardSpan.FOUR_BY_TWO),
                ServiceLayoutItem(ServiceCardType.WEATHER.name, ServiceCardType.WEATHER, ServiceCardSpan.FOUR_BY_ONE),
                ServiceLayoutItem(ServiceCardType.CAMPUS_CARD.name, ServiceCardType.CAMPUS_CARD, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.ELECTRICITY.name, ServiceCardType.ELECTRICITY, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.EXPRESS.name, ServiceCardType.EXPRESS, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.SEVEN_MA.name, ServiceCardType.SEVEN_MA, ServiceCardSpan.TWO_BY_ONE),
                ServiceLayoutItem(ServiceCardType.BULLETIN.name, ServiceCardType.BULLETIN, ServiceCardSpan.FOUR_BY_TWO),
            )
        }

        fun defaultConfig(): ServiceLayoutConfig = ServiceLayoutConfig(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            items = defaultItems(),
            knownFunctionalTypes = ServiceCardType.functionalTypes,
        )
    }
}

/**
 * 服务页官方一键 Bento 布局预设。
 */
enum class ServiceLayoutPreset {
    BALANCED,
    MINIMAL_ICONS,
    DASHBOARD_RICH,
    EXAM_SPRINT,
}

/**
 * 紧凑布局分享码编解码器（前缀 `NXSG1:`），便于室友间一键复制/导入同款 Bento 桌面布局。
 */
object ServiceLayoutCodec {
    private const val PREFIX = "NXSG1:"

    private val typeToCode = mapOf(
        ServiceCardType.WEATHER to "W",
        ServiceCardType.NOW_ACTION to "N",
        ServiceCardType.CAMPUS_CARD to "C",
        ServiceCardType.ELECTRICITY to "E",
        ServiceCardType.GRADE to "G",
        ServiceCardType.EXAM to "X",
        ServiceCardType.FREE_CLASSROOM to "R",
        ServiceCardType.POCKET_UNI to "P",
        ServiceCardType.SEVEN_MA to "7",
        ServiceCardType.EXPRESS to "D",
        ServiceCardType.CAMPUS_MAP to "M",
        ServiceCardType.BUS_MAP to "B",
        ServiceCardType.BOOKING to "K",
        ServiceCardType.LIBRARY to "L",
        ServiceCardType.BULLETIN to "I",
    )
    private val codeToType = typeToCode.entries.associate { (k, v) -> v to k }

    private val spanToCode = mapOf(
        ServiceCardSpan.ONE_BY_ONE to "11",
        ServiceCardSpan.TWO_BY_ONE to "21",
        ServiceCardSpan.TWO_BY_TWO to "22",
        ServiceCardSpan.FOUR_BY_ONE to "41",
        ServiceCardSpan.FOUR_BY_TWO to "42",
        ServiceCardSpan.FOUR_BY_THREE to "43",
    )
    private val codeToSpan = spanToCode.entries.associate { (k, v) -> v to k }

    fun encode(items: List<ServiceLayoutItem>): String {
        val tokens = items.mapNotNull { item ->
            if (item.type == ServiceCardType.SECTION_HEADER) {
                val custom = item.customTitle?.trim()?.replace(",", " ")?.replace(":", " ")?.take(16)
                when {
                    !custom.isNullOrBlank() -> "SC:$custom"
                    !item.sectionPresetKey.isNullOrBlank() -> "SP:${item.sectionPresetKey}"
                    else -> null
                }
            } else {
                val tc = typeToCode[item.type] ?: return@mapNotNull null
                val sc = spanToCode[item.normalizedSpan] ?: return@mapNotNull null
                "$tc$sc"
            }
        }
        return PREFIX + tokens.joinToString(",")
    }

    fun decode(raw: String): List<ServiceLayoutItem>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith(PREFIX, ignoreCase = true)) return null
        val payload = trimmed.substring(PREFIX.length).trim()
        if (payload.isEmpty()) return null

        val result = mutableListOf<ServiceLayoutItem>()
        val seenTypes = mutableSetOf<ServiceCardType>()
        var customIdx = 0

        for (token in payload.split(',')) {
            val t = token.trim()
            if (t.isEmpty()) continue
            when {
                t.startsWith("SP:") -> {
                    val key = t.substring(3).trim()
                    if (key in ServiceSectionPresets.allPresetKeys) {
                        val id = if (result.none { it.id == "section_$key" }) "section_$key" else "section_${key}_${++customIdx}"
                        result.add(
                            ServiceLayoutItem(
                                id = id,
                                type = ServiceCardType.SECTION_HEADER,
                                span = ServiceCardSpan.FOUR_BY_ONE,
                                sectionPresetKey = key,
                            ),
                        )
                    }
                }
                t.startsWith("SC:") -> {
                    val title = t.substring(3).trim().take(16)
                    if (title.isNotEmpty()) {
                        result.add(
                            ServiceLayoutItem(
                                id = "section_imp_${++customIdx}",
                                type = ServiceCardType.SECTION_HEADER,
                                span = ServiceCardSpan.FOUR_BY_ONE,
                                customTitle = title,
                            ),
                        )
                    }
                }
                t.length == 3 -> {
                    val type = codeToType[t.substring(0, 1)] ?: continue
                    val span = codeToSpan[t.substring(1, 3)] ?: type.defaultSpan
                    if (type in seenTypes) continue
                    seenTypes.add(type)
                    result.add(
                        ServiceLayoutItem(
                            id = type.name,
                            type = type,
                            span = type.normalizeSpan(span),
                        ),
                    )
                }
            }
        }

        return result.takeIf { it.isNotEmpty() }
    }
}
