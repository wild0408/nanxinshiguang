package com.wild0408.nanxinshiguang.feature.bulletin.data

/**
 * 信息公告 HTML 解析统一门面：转发至跨平台 [BulletinListParser] 与 [BulletinDetailParser]，
 * 供 Android / Desktop / iOS / HarmonyOS 共享唯一解析实现。
 */
object BulletinParser {

    fun parseListPage(
        html: String,
        baseUrl: String,
        categoryId: String,
    ): BulletinPage = BulletinListParser.parseListPage(
        html = html,
        baseUrl = baseUrl,
        categoryId = categoryId,
    )

    fun parseDetailPage(
        html: String,
        pageUrl: String,
        fallbackTitle: String = "",
        fallbackPublisher: String = "",
        fallbackDate: String = "",
        fallbackCategory: String = "",
    ): BulletinDetail = BulletinDetailParser.parseDetailPage(
        html = html,
        pageUrl = pageUrl,
        fallbackTitle = fallbackTitle,
        fallbackPublisher = fallbackPublisher,
        fallbackDate = fallbackDate,
        fallbackCategory = fallbackCategory,
    )
}
