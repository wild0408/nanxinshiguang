package com.wild0408.nanxinshiguang.feature.bulletin.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import io.ktor.http.*
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText

/** 公开公告站的轻量跨平台读取器。公告页无需统一门户会话。 */
class BulletinPublicClient {
    private val client by lazy { HttpClientFactory.createDirectClient(requestTimeoutMs = 15_000L) }

    suspend fun fetch(category: BulletinCategory = BulletinCategory.ALL, page: String? = null): BulletinPage {
        val base = page ?: category.listUrl()
        require(base.startsWith(BulletinCategory.BASE_URL))
        val response = client.get(base)
        check(response.status.isSuccess()) { "公告站响应异常" }
        val html = response.bodyAsText()
        val result = parseHtml(html, base, category)
        check(result.items.isNotEmpty() || "暂无" in html || "没有记录" in html) { "未能读取公告列表" }
        return result
    }

    private fun resolve(base: String, raw: String): String? {
        val href = raw.trim().replace("&amp;", "&")
        if (href.isBlank() || href.startsWith("//") || href.startsWith("#")) return null
        if (':' in href.substringBefore('/')) return href.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val url = Url(base)
        val path = if (href.startsWith('/')) href else url.encodedPath.substringBeforeLast('/') + "/" + href
        val segments = mutableListOf<String>()
        for (part in path.split('/')) when (part) {
            ".", "" -> Unit
            ".." -> segments.removeLastOrNull()
            else -> segments.add(part)
        }
        return base.substringBefore("://") + "://" + base.substringAfter("://").substringBefore('/') + "/" + segments.joinToString("/")
    }

    /** 解析公告列表，独立于网络以便各宿主和单元测试复用。 */
    fun parseHtml(html: String, baseUrl: String, category: BulletinCategory = BulletinCategory.ALL): BulletinPage {
        val row = Regex("""<li\b[^>]*\bclass\s*=\s*[\"'][^\"']*\bnews\b[^\"']*[\"'][^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        val anchor = Regex("""<a\b([^>]*)>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val seen = linkedSetOf<String>()
        val rows = row.findAll(html).map { it.groupValues[1] }.toList().ifEmpty { anchor.findAll(html).map { it.value }.toList() }
        val items = rows.asSequence().mapNotNull { rowHtml ->
            val match = anchor.findAll(rowHtml).firstOrNull { candidate ->
                val candidateHref = attrs(candidate.groupValues[1])["href"].orEmpty()
                candidateHref.contains("wbnewsid=", ignoreCase = true) ||
                    Regex("(?:^|/)info/\\d+/\\d+\\.htm", RegexOption.IGNORE_CASE).containsMatchIn(candidateHref)
            } ?: return@mapNotNull null
            val anchorAttrs = attrs(match.groupValues[1])
            val href = anchorAttrs["href"].orEmpty()
            val title = strip(match.groupValues[2]).ifBlank { strip(anchorAttrs["title"].orEmpty()) }
            if (title.isBlank()) return@mapNotNull null
            val url = resolve(baseUrl, href) ?: return@mapNotNull null
            if (!seen.add(url)) return@mapNotNull null
            val categoryLabel = span(rowHtml, "wjj").removePrefix("[").removeSuffix("]").ifBlank { category.label }
            val publisher = span(rowHtml, "news_org")
            val publishDate = span(rowHtml, "news_date")
            BulletinItem(
                id = Regex("(?:wbnewsid=|/info/\\d+/)(\\d+)").find(url)?.groupValues?.get(1) ?: url,
                title = title, url = url, categoryLabel = categoryLabel,
                publisher = publisher, publishDate = publishDate, categoryId = BulletinCategory.fromLabel(categoryLabel)?.id ?: category.id,
            )
        }.take(50).toList()
        val next = anchor.findAll(html).firstOrNull { strip(it.groupValues[2]) in setOf("下页", "下一页") }
            ?.let { resolve(baseUrl, attrs(it.groupValues[1])["href"].orEmpty()) }
            ?.takeIf { it != baseUrl && it.startsWith(BulletinCategory.BASE_URL) }
        return BulletinPage(category.id, items, if (next == null) items.size else null, next)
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
