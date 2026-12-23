package com.wild0408.nanxinshiguang.feature.bulletin.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText

/** 公开公告站的轻量跨平台读取器。公告页无需统一门户会话。 */
class BulletinPublicClient {
    private val client by lazy { HttpClientFactory.createDirectClient(requestTimeoutMs = 15_000L) }

    suspend fun fetch(category: BulletinCategory = BulletinCategory.ALL): BulletinPage {
        val base = category.listUrl()
        val html = client.get(base).bodyAsText()
        return parseHtml(html, base, category)
    }

    /** 解析公告列表，独立于网络以便各宿主和单元测试复用。 */
    fun parseHtml(html: String, baseUrl: String, category: BulletinCategory = BulletinCategory.ALL): BulletinPage {
        val row = Regex("""<li\b[^>]*\bclass\s*=\s*[\"'][^\"']*\bnews\b[^\"']*[\"'][^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        val anchor = Regex("""<a\b([^>]*)>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val seen = linkedSetOf<String>()
        val rows = row.findAll(html).map { it.groupValues[1] }.toList().ifEmpty { listOf(html) }
        val items = rows.asSequence().mapNotNull { rowHtml ->
            val match = anchor.findAll(rowHtml).firstOrNull { candidate ->
                val candidateHref = attrs(candidate.groupValues[1])["href"].orEmpty()
                candidateHref.contains("wbnewsid=", ignoreCase = true) ||
                    Regex("/info/\\d+/\\d+\\.htm", RegexOption.IGNORE_CASE).containsMatchIn(candidateHref)
            } ?: return@mapNotNull null
            val anchorAttrs = attrs(match.groupValues[1])
            val href = anchorAttrs["href"].orEmpty()
            val title = strip(match.groupValues[2]).ifBlank { strip(anchorAttrs["title"].orEmpty()) }
            if (title.isBlank()) return@mapNotNull null
            val url = when {
                href.startsWith("http://") || href.startsWith("https://") -> href
                href.startsWith("/") -> baseUrl.substringBefore("//") + "//" + baseUrl.substringAfter("//").substringBefore('/').trimEnd('/') + href
                else -> baseUrl.substringBeforeLast('/') + "/" + href.trimStart('/')
            }
            if (!seen.add(url)) return@mapNotNull null
            val categoryLabel = span(rowHtml, "wjj").removePrefix("[").removeSuffix("]").ifBlank { category.label }
            val publisher = span(rowHtml, "news_org")
            val publishDate = span(rowHtml, "news_date")
            BulletinItem(
                id = Regex("(?:wbnewsid=|/info/\\d+/)(\\d+)").find(url)?.groupValues?.get(1) ?: url,
                title = title, url = url, categoryLabel = categoryLabel,
                publisher = publisher, publishDate = publishDate, categoryId = category.id,
            )
        }.take(50).toList()
        return BulletinPage(category.id, items, items.size, null)
    }

    private fun strip(raw: String): String = raw.replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"")
        .replace(Regex("&#(\\d+);")) { it.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: it.value }
        .replace(Regex("\\s+"), " ").trim()

    private fun span(html: String, className: String): String =
        Regex("""<span\b[^>]*\bclass\s*=\s*[\"'][^\"']*\b$className\b[^\"']*[\"'][^>]*>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.let(::strip).orEmpty()

    private fun attrs(tag: String): Map<String, String> =
        Regex("""([\w:-]+)\s*=\s*[\"']([^\"']*)[\"']""").findAll(tag)
            .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
}
