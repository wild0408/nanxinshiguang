package com.wild0408.nanxinshiguang.feature.bulletin.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnHttpRoute
import io.ktor.http.*
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.client.statement.request
import kotlinx.coroutines.CancellationException

/** 公开公告站的轻量跨平台读取器。公告页无需统一门户会话。 */
class BulletinPublicClient(
    private val vpnRoute: CampusVpnHttpRoute? = null,
) {
    private val client by lazy { HttpClientFactory.createDirectClient(requestTimeoutMs = 15_000L) }

    private suspend fun <T> routed(url: String, block: suspend (io.ktor.client.HttpClient) -> T): T =
        if (vpnRoute != null) vpnRoute.execute(url, client) { block(it) } else block(client)

    suspend fun fetch(category: BulletinCategory = BulletinCategory.ALL, page: String? = null): BulletinPage {
        val base = page ?: category.listUrl()
        require(base.startsWith(BulletinCategory.BASE_URL))
        suspend fun loadOnce(): BulletinPage {
            val (status, html) = routed(base) { client ->
                val response = client.get(base)
                response.status.value to response.bodyAsText()
            }
            check(status in 200..299) { "公告站响应异常" }
            val result = parseHtml(html, base, category)
            check(result.items.isNotEmpty() || "暂无" in html || "没有记录" in html) { "未能读取公告列表" }
            return result
        }
        return try {
            loadOnce()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (vpnRoute == null) throw e
            vpnRoute.invalidateNetworkCache()
            loadOnce()
        }
    }

    /** 拉取并解析公告详情（兼容仅拿到 URL 的场景，缺省元信息可从详情页 HTML 自动补齐）。 */
    suspend fun fetchDetail(
        url: String,
        fallbackTitle: String = "",
        fallbackPublisher: String = "",
        fallbackDate: String = "",
        fallbackCategory: String = "",
    ): BulletinDetail {
        val target = normalizeBulletinUrl(url)
        require(target.startsWith("https://", ignoreCase = true) || target.startsWith("http://", ignoreCase = true)) {
            "公告链接格式无效"
        }
        require(isAllowedNuistHost(target)) { "不支持访问非南信大域名：${hostOf(target)}" }
        suspend fun loadOnce(): BulletinDetail {
            val (status, rawHtml, finalUrl) = routed(target) { client ->
                val response = client.get(target) {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    header(HttpHeaders.Accept, "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
                    header("Accept-Language", "zh-CN,zh;q=0.9")
                }
                val url = response.request.url.toString().takeIf { it.startsWith("http", ignoreCase = true) } ?: target
                Triple(response.status.value, response.bodyAsText(), url)
            }
            check(status in 200..299) { "公告详情响应异常（HTTP $status）" }
            // 公告站页面 meta 声明 UTF-8；Ktor bodyAsText() 会优先遵循响应头 Content-Type 中的 charset，
            // 缺省回落 UTF-8，与 Android BulletinClient.parseCharset 默认行为一致；这里额外剥离 UTF-8 BOM。
            val html = rawHtml.removePrefix("\uFEFF")
            return BulletinDetailParser.parseDetailPage(
                html = html,
                pageUrl = finalUrl,
                fallbackTitle = fallbackTitle,
                fallbackPublisher = fallbackPublisher,
                fallbackDate = fallbackDate,
                fallbackCategory = fallbackCategory,
            )
        }
        val first = try {
            loadOnce()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (vpnRoute == null) throw e
            vpnRoute.invalidateNetworkCache()
            return loadOnce()
        }
        if (first.isCampusRestricted && vpnRoute != null) {
            // 直连被重定向到认证页时，很可能是探测缓存误判校内；刷新后改走 VPN 再取一次正文。
            vpnRoute.invalidateNetworkCache()
            return try {
                loadOnce()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                first
            }
        }
        return first
    }

    /** 以列表条目中的标题/单位/日期/分类作为详情兜底元信息。 */
    suspend fun fetchDetail(item: BulletinItem): BulletinDetail = fetchDetail(
        url = item.url,
        fallbackTitle = item.title,
        fallbackPublisher = item.publisher,
        fallbackDate = item.publishDate,
        fallbackCategory = item.categoryLabel,
    )

    /**
     * 拉取公告正文图片字节（供共享 UI 解码显示）。
     * 仅允许南信大域名并自动将官网 http 图片升级为 https；失败或超限返回 null。
     */
    suspend fun fetchImageBytes(imageUrl: String, maxBytes: Int = MAX_IMAGE_BYTES): ByteArray? {
        val target = normalizeBulletinUrl(imageUrl)
        if (!target.startsWith("https://", ignoreCase = true) && !target.startsWith("http://", ignoreCase = true)) {
            return null
        }
        if (!isAllowedNuistHost(target)) return null
        val bytes = routed(target) { client ->
            val response = client.get(target) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Referrer, BulletinCategory.BASE_URL)
                header(HttpHeaders.Accept, "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            }
            if (!response.status.isSuccess()) ByteArray(0) else response.readRawBytes()
        }
        if (bytes.isEmpty() || bytes.size > maxBytes) return null
        return bytes
    }

    private fun normalizeBulletinUrl(url: String): String {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true)) return trimmed
        val host = hostOf(trimmed).lowercase()
        return if (host == "nuist.edu.cn" || host.endsWith(".nuist.edu.cn")) {
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }
    }

    private fun isAllowedNuistHost(url: String): Boolean {
        val host = hostOf(url).lowercase()
        return host == "nuist.edu.cn" || host.endsWith(".nuist.edu.cn")
    }

    private fun hostOf(url: String): String =
        url.substringAfter("://", "")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')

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

    private companion object {
        const val MAX_IMAGE_BYTES = 10 * 1024 * 1024
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}
