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
        val row = Regex("""<a[^>]+href=[\"']([^\"']*(?:wbnewsid=\\d+|/info/\\d+/\\d+\\.htm)[^\"']*)[\"'][^>]*>([\\s\\S]*?)</a>""", RegexOption.IGNORE_CASE)
        val seen = linkedSetOf<String>()
        val items = row.findAll(html).mapNotNull { m ->
            val href = m.groupValues[1]
            val title = strip(m.groupValues[2])
            if (title.isBlank()) return@mapNotNull null
            val url = when {
                href.startsWith("http://") || href.startsWith("https://") -> href
                href.startsWith("/") -> BulletinCategory.BASE_URL.trimEnd('/') + href
                else -> BulletinCategory.BASE_URL + href.trimStart('/')
            }
            if (!seen.add(url)) return@mapNotNull null
            BulletinItem(
                id = Regex("(?:wbnewsid=|/info/\\d+/)(\\d+)").find(url)?.groupValues?.get(1) ?: url,
                title = title, url = url, categoryLabel = category.label,
                publisher = "", publishDate = "", categoryId = category.id,
            )
        }.take(50).toList()
        return BulletinPage(category.id, items, items.size, null)
    }

    private fun strip(raw: String): String = raw.replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace(Regex("\\s+"), " ").trim()
}
