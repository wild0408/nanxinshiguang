package com.wild0408.nanxinshiguang.feature.bulletin.data

/**
 * 南京信息工程大学信息公告列表页解析器，与 Android `BulletinParser.parseListPage` 完全对齐：
 * - 解析 `li.news` 公告行、`wjj` 分类、`news_org` 发布单位、`news_date` 发布日期；
 * - 解析 `wp_paging` 分页栏的 `总共 N` 总数与「下页/下一页」链接；
 * - 公告 ID 统一采用 Android 规则：`wb_<id>` / `info_<栏目>_<id>` / `url_<hash>`。
 */
object BulletinListParser {

    private val LI_NEWS_REGEX = Regex(
        """<li\b[^>]*\bclass\s*=\s*["'][^"']*\bnews\b[^"']*["'][^>]*>([\s\S]*?)</li>""",
        RegexOption.IGNORE_CASE,
    )
    private val ANCHOR_REGEX = Regex(
        """<a\b([^>]*)>([\s\S]*?)</a>""",
        RegexOption.IGNORE_CASE,
    )
    private val WJJ_SPAN_REGEX = Regex(
        """<span\b[^>]*\bclass\s*=\s*["'][^"']*\bwjj\b[^"']*["'][^>]*>([\s\S]*?)</span>""",
        RegexOption.IGNORE_CASE,
    )
    private val ORG_SPAN_REGEX = Regex(
        """<span\b[^>]*\bclass\s*=\s*["'][^"']*\bnews_org\b[^"']*["'][^>]*>([\s\S]*?)</span>""",
        RegexOption.IGNORE_CASE,
    )
    private val DATE_SPAN_REGEX = Regex(
        """<span\b[^>]*\bclass\s*=\s*["'][^"']*\bnews_date\b[^"']*["'][^>]*>([\s\S]*?)</span>""",
        RegexOption.IGNORE_CASE,
    )
    private val PAGING_DIV_REGEX = Regex(
        """<div\b[^>]*\bclass\s*=\s*["'][^"']*\bwp_paging\b[^"']*["'][^>]*>([\s\S]*?)</div>""",
        RegexOption.IGNORE_CASE,
    )
    private val TOTAL_COUNT_REGEX = Regex("""总共\s*(\d+)""")
    private val ARTICLE_URL_HINT_REGEX = Regex(
        """(wbnewsid=\d+|(?:^|/)info/\d+/\d+\.htm)""",
        RegexOption.IGNORE_CASE,
    )
    private val WBNEWSID_REGEX = Regex("""wbnewsid=(\d+)""", RegexOption.IGNORE_CASE)
    private val INFO_ID_REGEX = Regex("""/info/(\d+)/(\d+)\.htm""", RegexOption.IGNORE_CASE)
    private val HTML_COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
    private val TAG_REGEX = Regex("""<[^>]+>""")
    private val ATTR_REGEX = Regex("""([\w:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun parseListPage(
        html: String,
        baseUrl: String,
        categoryId: String,
    ): BulletinPage {
        val cleaned = HTML_COMMENT_REGEX.replace(html, "")
        val items = mutableListOf<BulletinItem>()
        val seenUrls = mutableSetOf<String>()

        for (match in LI_NEWS_REGEX.findAll(cleaned)) {
            val rowHtml = match.groupValues[1]
            val articleAnchor = ANCHOR_REGEX.findAll(rowHtml).firstOrNull { anchorMatch ->
                val attrs = parseAttributes(anchorMatch.groupValues[1])
                val href = attrs["href"].orEmpty()
                ARTICLE_URL_HINT_REGEX.containsMatchIn(href)
            } ?: continue

            val attrs = parseAttributes(articleAnchor.groupValues[1])
            val resolvedUrl = BulletinDetailParser.resolveUrl(attrs["href"], baseUrl) ?: continue
            if (!seenUrls.add(resolvedUrl)) continue

            val rawTitle = attrs["title"]?.takeIf { it.isNotBlank() }
                ?: stripTags(articleAnchor.groupValues[2])
            val title = normalizeInlineText(rawTitle)
            if (title.isEmpty()) continue

            val categoryLabel = WJJ_SPAN_REGEX.find(rowHtml)?.groupValues?.get(1)
                ?.let { normalizeInlineText(stripTags(it)).removePrefix("[").removeSuffix("]").trim() }
                .orEmpty()
                .ifEmpty {
                    if (categoryId != BulletinCategory.ALL.id) BulletinCategory.fromId(categoryId).label else ""
                }

            val publisher = ORG_SPAN_REGEX.find(rowHtml)?.groupValues?.get(1)
                ?.let { normalizeInlineText(stripTags(it)) }
                .orEmpty()

            val publishDate = DATE_SPAN_REGEX.find(rowHtml)?.groupValues?.get(1)
                ?.let { normalizeInlineText(stripTags(it)) }
                .orEmpty()

            val resolvedCategoryId = if (categoryId != BulletinCategory.ALL.id) {
                categoryId
            } else {
                BulletinCategory.fromLabel(categoryLabel)?.id ?: BulletinCategory.ALL.id
            }

            items += BulletinItem(
                id = extractArticleId(resolvedUrl),
                title = title,
                url = resolvedUrl,
                categoryLabel = categoryLabel,
                publisher = publisher,
                publishDate = publishDate,
                categoryId = resolvedCategoryId,
            )
        }

        // 兼容极简/非标准列表页：没有 li.news 结构时回退扫描独立公告链接。
        if (items.isEmpty()) {
            for (anchorMatch in ANCHOR_REGEX.findAll(cleaned)) {
                val attrs = parseAttributes(anchorMatch.groupValues[1])
                val href = attrs["href"].orEmpty()
                if (!ARTICLE_URL_HINT_REGEX.containsMatchIn(href)) continue
                val resolvedUrl = BulletinDetailParser.resolveUrl(href, baseUrl) ?: continue
                if (!seenUrls.add(resolvedUrl)) continue
                val title = normalizeInlineText(stripTags(anchorMatch.groupValues[2]))
                    .ifEmpty { normalizeInlineText(attrs["title"].orEmpty()) }
                if (title.isEmpty()) continue
                val categoryLabel = if (categoryId != BulletinCategory.ALL.id) {
                    BulletinCategory.fromId(categoryId).label
                } else {
                    ""
                }
                items += BulletinItem(
                    id = extractArticleId(resolvedUrl),
                    title = title,
                    url = resolvedUrl,
                    categoryLabel = categoryLabel,
                    publisher = "",
                    publishDate = "",
                    categoryId = if (categoryId != BulletinCategory.ALL.id) {
                        categoryId
                    } else {
                        BulletinCategory.ALL.id
                    },
                )
            }
        }

        // 标准列表页分页栏；若页面为兼容旧版/极简结构而没有 wp_paging，回退在全页查找「下页/下一页」。
        val pagingHtml = PAGING_DIV_REGEX.find(cleaned)?.groupValues?.get(1).orEmpty()
        val totalCount = TOTAL_COUNT_REGEX.find(pagingHtml)?.groupValues?.get(1)?.toIntOrNull()
        val nextPageUrl = findNextPageLink(pagingHtml, baseUrl)
            ?: if (pagingHtml.isEmpty()) findNextPageLink(cleaned, baseUrl) else null

        return BulletinPage(
            categoryId = categoryId,
            items = items,
            totalCount = totalCount,
            nextPageUrl = nextPageUrl,
        )
    }

    private fun findNextPageLink(scopeHtml: String, baseUrl: String): String? {
        if (scopeHtml.isBlank()) return null
        return ANCHOR_REGEX.findAll(scopeHtml).firstOrNull { anchorMatch ->
            val label = normalizeInlineText(stripTags(anchorMatch.groupValues[2]))
            label == "下页" || label == "下一页"
        }?.let { anchorMatch ->
            val href = parseAttributes(anchorMatch.groupValues[1])["href"]
            BulletinDetailParser.resolveUrl(href, baseUrl)
        }
    }

    internal fun extractArticleId(url: String): String {
        WBNEWSID_REGEX.find(url)?.groupValues?.get(1)?.let { return "wb_$it" }
        INFO_ID_REGEX.find(url)?.let { return "info_${it.groupValues[1]}_${it.groupValues[2]}" }
        return "url_${url.hashCode().toUInt().toString(16)}"
    }

    private fun parseAttributes(raw: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (match in ATTR_REGEX.findAll(raw)) {
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            map[key] = BulletinDetailParser.decodeEntities(value)
        }
        return map
    }

    private fun stripTags(html: String): String =
        BulletinDetailParser.decodeEntities(TAG_REGEX.replace(html, " "))

    private fun normalizeInlineText(text: String): String =
        WHITESPACE_REGEX.replace(text.replace('\u00A0', ' '), " ").trim()
}
