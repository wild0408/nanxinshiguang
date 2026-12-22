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
        const val CURRENT_SCHEMA_VERSION = 1

        fun defaultItems(): List<ServiceLayoutItem> = listOf(
            ServiceLayoutItem(
                id = ServiceCardType.CAMPUS_CARD.name,
                type = ServiceCardType.CAMPUS_CARD,
                span = ServiceCardSpan.TWO_BY_TWO,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.ELECTRICITY.name,
                type = ServiceCardType.ELECTRICITY,
                span = ServiceCardSpan.TWO_BY_TWO,
            ),
            ServiceLayoutItem(
                id = "section_${ServiceSectionPresets.ACADEMIC}",
                type = ServiceCardType.SECTION_HEADER,
                span = ServiceCardSpan.FOUR_BY_ONE,
                sectionPresetKey = ServiceSectionPresets.ACADEMIC,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.GRADE.name,
                type = ServiceCardType.GRADE,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.EXAM.name,
                type = ServiceCardType.EXAM,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.FREE_CLASSROOM.name,
                type = ServiceCardType.FREE_CLASSROOM,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.POCKET_UNI.name,
                type = ServiceCardType.POCKET_UNI,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = "section_${ServiceSectionPresets.CAMPUS_LIFE}",
                type = ServiceCardType.SECTION_HEADER,
                span = ServiceCardSpan.FOUR_BY_ONE,
                sectionPresetKey = ServiceSectionPresets.CAMPUS_LIFE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.SEVEN_MA.name,
                type = ServiceCardType.SEVEN_MA,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.EXPRESS.name,
                type = ServiceCardType.EXPRESS,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.CAMPUS_MAP.name,
                type = ServiceCardType.CAMPUS_MAP,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.BUS_MAP.name,
                type = ServiceCardType.BUS_MAP,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.BOOKING.name,
                type = ServiceCardType.BOOKING,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.LIBRARY.name,
                type = ServiceCardType.LIBRARY,
                span = ServiceCardSpan.TWO_BY_ONE,
            ),
            ServiceLayoutItem(
                id = "section_${ServiceSectionPresets.BULLETIN}",
                type = ServiceCardType.SECTION_HEADER,
                span = ServiceCardSpan.FOUR_BY_ONE,
                sectionPresetKey = ServiceSectionPresets.BULLETIN,
            ),
            ServiceLayoutItem(
                id = ServiceCardType.BULLETIN.name,
                type = ServiceCardType.BULLETIN,
                span = ServiceCardSpan.FOUR_BY_THREE,
            ),
        )

        fun defaultConfig(): ServiceLayoutConfig = ServiceLayoutConfig(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            items = defaultItems(),
            knownFunctionalTypes = ServiceCardType.functionalTypes,
        )
    }
}
