package com.wild0408.nanxinshiguang.feature.bulletin.data

import kotlinx.serialization.Serializable

/**
 * 南京信息工程大学信息公告（https://bulletin.nuist.edu.cn/）官方 16 个公开分类。
 * 高频学生关注分类靠前排列，便于横向胶囊栏快速切换。
 */
enum class BulletinCategory(
    val id: String,
    val label: String,
    val path: String,
) {
    ALL("all", "全部公告", ""),
    TEACHING_EXAM("jxks", "教学考试", "jxks.htm"),
    CAMPUS_ACTIVITY("xyhd", "校园活动", "xyhd.htm"),
    ACADEMIC_REPORT("xsbg", "学术报告", "xsbg.htm"),
    OFFICIAL_DOCUMENT("wjgg", "文件公告", "wjgg.htm"),
    INNOVATION("cxcy", "创新创业", "cxcy.htm"),
    ADMISSION_CAREER("zsjy", "招生就业", "zsjy.htm"),
    COLLEGE_NEWS("xydt", "学院动态", "xydt.htm"),
    MEETING_NOTICE("hytz2", "会议通知", "hytz2.htm"),
    RESEARCH("kyxx", "科研信息", "kyxx.htm"),
    LECTURE("ztjz", "专题讲座", "ztjz.htm"),
    SEMINAR("xsyt", "学术研讨", "xsyt.htm"),
    ORGANIZATION("zzrs", "组织人事", "zzrs.htm"),
    PARTY_ADMIN("dzsw", "党政事务", "dzsw.htm"),
    BIDDING("zbxx", "招标信息", "zbxx.htm"),
    OTHER("qt", "其他", "qt.htm");

    fun listUrl(): String = if (path.isEmpty()) BASE_URL else "$BASE_URL$path"

    companion object {
        const val BASE_URL = "https://bulletin.nuist.edu.cn/"

        val subscribableEntries: List<BulletinCategory>
            get() = entries.filter { it != ALL }

        fun fromId(id: String?): BulletinCategory =
            entries.firstOrNull { it.id == id } ?: ALL

        fun fromLabel(label: String?): BulletinCategory? {
            val clean = label?.trim()?.removePrefix("[")?.removeSuffix("]")?.trim().orEmpty()
            if (clean.isEmpty()) return null
            return entries.firstOrNull { it.label == clean }
        }
    }
}

enum class BulletinSearchScope(
    val paramValue: String,
    val label: String,
) {
    TITLE("0", "搜标题"),
    PUBLISHER("1", "搜单位"),
}

@Serializable
data class BulletinItem(
    val id: String,
    val title: String,
    val url: String,
    val categoryLabel: String,
    val publisher: String,
    val publishDate: String,
    val categoryId: String = BulletinCategory.ALL.id,
)

@Serializable
data class BulletinPage(
    val categoryId: String,
    val items: List<BulletinItem>,
    val totalCount: Int? = null,
    val nextPageUrl: String? = null,
)

sealed interface BulletinBlock {
    data class Heading(val text: String, val level: Int = 2) : BulletinBlock
    data class Paragraph(val text: String) : BulletinBlock
    data class Image(val url: String, val alt: String = "") : BulletinBlock
    data class EmbeddedPage(val url: String) : BulletinBlock
}

data class BulletinAttachment(
    val name: String,
    val url: String,
    val extension: String,
)

data class BulletinDetail(
    val url: String,
    val title: String,
    val publisher: String,
    val publishDate: String,
    val categoryLabel: String,
    val blocks: List<BulletinBlock>,
    val attachments: List<BulletinAttachment>,
    val isCampusRestricted: Boolean = false,
    val hasComplexTable: Boolean = false,
)

/**
 * 公告订阅配置：支持分类多选 + 自定义关键词 + 后台定时巡检通知。
 */
@Serializable
data class BulletinSubscriptionConfig(
    val categoryIds: Set<String> = emptySet(),
    val keywords: List<String> = emptyList(),
    val notifyEnabled: Boolean = false,
    val checkIntervalMinutes: Int = 60,
) {
    val hasRules: Boolean
        get() = categoryIds.isNotEmpty() || keywords.isNotEmpty()

    fun matches(item: BulletinItem): Boolean {
        if (!hasRules) return false
        val itemCategoryMatch = item.categoryId in categoryIds ||
            BulletinCategory.fromLabel(item.categoryLabel)?.id?.let { it in categoryIds } == true
        if (itemCategoryMatch) return true
        if (keywords.isEmpty()) return false
        val haystack = "${item.title} ${item.publisher} ${item.categoryLabel}"
        return keywords.any { kw -> kw.isNotBlank() && haystack.contains(kw, ignoreCase = true) }
    }
}
