package com.wild0408.nanxinshiguang.feature.bulletin.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnHttpRoute
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** 单跳 HTML 响应，供不同平台传输层（Ktor / Android CampusRequest）统一接入。 */
data class BulletinHtmlHop(
    val code: Int,
    val location: String?,
    val body: String,
)

/** 单跳二进制响应（图片/附件），供不同平台传输层统一接入。 */
data class BulletinBinaryHop(
    val code: Int,
    val location: String?,
    val bytes: ByteArray,
    val tooLarge: Boolean,
)

/** 公告单跳 HTTP 传输端口：默认由 Ktor + [CampusVpnHttpRoute] 实现，Android 可注入基于 `CampusRequest` 的隧道传输。 */
interface BulletinHttpTransport {
    suspend fun getHtml(url: String, userAgent: String, accept: String): BulletinHtmlHop
    suspend fun getBinary(
        url: String,
        userAgent: String,
        referer: String,
        accept: String,
        maxBytes: Int,
    ): BulletinBinaryHop

    fun invalidateNetworkCache() {}
}

/**
 * 信息公告远程数据源接口：生产实现为 [BulletinPublicClient]，缓存仓库与单元测试可替换为假实现。
 */
interface BulletinDataSource {
    suspend fun fetch(category: BulletinCategory, page: String?): BulletinPage
    suspend fun search(keyword: String, scope: BulletinSearchScope, pageUrl: String?): BulletinPage
    suspend fun fetchDetail(item: BulletinItem): BulletinDetail
    suspend fun fetchDetail(
        url: String,
        fallbackTitle: String,
        fallbackPublisher: String,
        fallbackDate: String,
        fallbackCategory: String,
    ): BulletinDetail
    suspend fun downloadImageBytes(imageUrl: String): ByteArray
    suspend fun downloadAttachmentBytes(attachment: BulletinAttachment): ByteArray
}

/** 公开公告站的轻量跨平台读取器。公告页无需统一门户会话。 */
class BulletinPublicClient(
    private val vpnRoute: CampusVpnHttpRoute? = null,
    private val customTransport: BulletinHttpTransport? = null,
) : BulletinDataSource {
    // 与 Android BulletinClient 对齐：手动跟随重定向，逐跳校验南信大域名并限制跳转次数。
    private val client by lazy {
        HttpClientFactory.createDirectClient(
            connectTimeoutMs = CONNECT_TIMEOUT_MS,
            requestTimeoutMs = READ_TIMEOUT_MS,
            socketTimeoutMs = READ_TIMEOUT_MS,
            followRedirects = false,
        )
    }

    /** 限制图片并发下载数，避免多图公告瞬间在 VPN 隧道上起 20+ 条并发 TCP 连接引发丢包重传。 */
    private val imageDownloadSemaphore = Semaphore(MAX_CONCURRENT_IMAGE_DOWNLOADS)

    private val hasNetworkRetry: Boolean
        get() = vpnRoute != null || customTransport != null

    private fun invalidateNetworkCache() {
        vpnRoute?.invalidateNetworkCache()
        customTransport?.invalidateNetworkCache()
    }

    private suspend fun <T> routed(
        url: String,
        block: suspend (HttpClient) -> T,
    ): T = if (vpnRoute != null) vpnRoute.execute(url, client) { block(it) } else block(client)

    override suspend fun fetch(category: BulletinCategory, page: String?): BulletinPage {
        val target = normalizeBulletinUrl(page?.takeIf { it.isNotBlank() } ?: category.listUrl())
        suspend fun loadOnce(): Pair<BulletinPage, Boolean> {
            val (finalUrl, html) = fetchHtml(target, HTML_ACCEPT)
            val cleaned = html.removePrefix(BOM)
            val parsed = BulletinListParser.parseListPage(cleaned, finalUrl, category.id)
            val restricted = parsed.items.isEmpty() && looksLikeCampusAuthPage(finalUrl, cleaned)
            return parsed to restricted
        }

        val first = try {
            loadOnce()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (!hasNetworkRetry) throw e
            invalidateNetworkCache()
            return loadOnce().first
        }
        if (first.second && hasNetworkRetry) {
            invalidateNetworkCache()
            return try {
                loadOnce().first
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                first.first
            }
        }
        return first.first
    }

    override suspend fun search(keyword: String, scope: BulletinSearchScope, pageUrl: String?): BulletinPage {
        val target = normalizeBulletinUrl(pageUrl?.takeIf { it.isNotBlank() } ?: buildSearchUrl(keyword, scope))
        suspend fun loadOnce(): BulletinPage {
            val (finalUrl, html) = fetchHtml(target, HTML_ACCEPT)
            return BulletinListParser.parseListPage(html.removePrefix(BOM), finalUrl, "search")
        }
        return try {
            loadOnce()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (!hasNetworkRetry) throw e
            invalidateNetworkCache()
            loadOnce()
        }
    }

    /** 拉取并解析公告详情（兼容仅拿到 URL 的场景，缺省元信息可从详情页 HTML 自动补齐）。 */
    override suspend fun fetchDetail(
        url: String,
        fallbackTitle: String,
        fallbackPublisher: String,
        fallbackDate: String,
        fallbackCategory: String,
    ): BulletinDetail {
        val target = normalizeBulletinUrl(url)
        require(target.startsWith("https://", ignoreCase = true) || target.startsWith("http://", ignoreCase = true)) {
            "公告链接格式无效"
        }
        validateAllowedHost(target)
        suspend fun loadOnce(): BulletinDetail {
            val (finalUrl, rawHtml) = fetchHtml(target, HTML_ACCEPT)
            val html = rawHtml.removePrefix(BOM)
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
            if (!hasNetworkRetry) throw e
            invalidateNetworkCache()
            return loadOnce()
        }
        if (first.isCampusRestricted && hasNetworkRetry) {
            // 直连被重定向到认证页时，很可能是探测缓存误判校内；刷新后改走 VPN 再取一次正文。
            invalidateNetworkCache()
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
    override suspend fun fetchDetail(item: BulletinItem): BulletinDetail = fetchDetail(
        url = item.url,
        fallbackTitle = item.title,
        fallbackPublisher = item.publisher,
        fallbackDate = item.publishDate,
        fallbackCategory = item.categoryLabel,
    )

    /**
     * 拉取公告正文图片字节。仅允许南信大域名，自动将官网 http 图片升级为 https；
     * 与 Android 一致支持并发限流（最多 4 路）、5 跳重定向、10MB 上限以及空内容检测，失败抛出简短中文错误。
     */
    override suspend fun downloadImageBytes(imageUrl: String): ByteArray =
        imageDownloadSemaphore.withPermit {
            downloadBinary(
                rawUrl = imageUrl,
                maxBytes = MAX_IMAGE_BYTES.toInt(),
                accept = IMAGE_ACCEPT,
                kind = BinaryKind.IMAGE,
            )
        }

    /**
     * 拉取公告附件字节：与 Android 一致支持 5 跳重定向、30MB 上限。
     */
    override suspend fun downloadAttachmentBytes(attachment: BulletinAttachment): ByteArray =
        downloadBinary(
            rawUrl = attachment.url,
            maxBytes = MAX_ATTACHMENT_BYTES.toInt(),
            accept = "*/*",
            kind = BinaryKind.ATTACHMENT,
        )

    /** 兼容旧调用：图片拉取失败返回 null。 */
    suspend fun fetchImageBytes(imageUrl: String, maxBytes: Int = MAX_IMAGE_BYTES.toInt()): ByteArray? {
        require(maxBytes > 0)
        return try {
            imageDownloadSemaphore.withPermit {
                downloadBinary(
                    rawUrl = imageUrl,
                    maxBytes = maxBytes,
                    accept = IMAGE_ACCEPT,
                    kind = BinaryKind.IMAGE,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    private enum class BinaryKind(val label: String, val httpFailurePrefix: String) {
        IMAGE("图片", "图片加载失败"),
        ATTACHMENT("附件", "下载附件失败"),
    }

    private suspend fun downloadBinary(
        rawUrl: String,
        maxBytes: Int,
        accept: String,
        kind: BinaryKind,
    ): ByteArray {
        var currentUrl = normalizeBulletinUrl(rawUrl)
        var hops = 0
        while (hops < MAX_REDIRECTS) {
            validateAllowedHost(currentUrl)
            val hop = if (customTransport != null) {
                customTransport.getBinary(
                    url = currentUrl,
                    userAgent = USER_AGENT,
                    referer = BulletinCategory.BASE_URL,
                    accept = accept,
                    maxBytes = maxBytes,
                )
            } else {
                routed(currentUrl) { client ->
                    val response = client.get(currentUrl) {
                        header(HttpHeaders.UserAgent, USER_AGENT)
                        header(HttpHeaders.Referrer, BulletinCategory.BASE_URL)
                        header(HttpHeaders.Accept, accept)
                    }
                    val code = response.status.value
                    when {
                        code in 300..399 -> BulletinBinaryHop(
                            code = code,
                            location = response.headers[HttpHeaders.Location],
                            bytes = ByteArray(0),
                            tooLarge = false,
                        )
                        code !in 200..299 -> BulletinBinaryHop(
                            code = code,
                            location = null,
                            bytes = ByteArray(0),
                            tooLarge = false,
                        )
                        else -> {
                            val declaredLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                            if (declaredLength != null && declaredLength > maxBytes) {
                                BulletinBinaryHop(code, null, ByteArray(0), tooLarge = true)
                            } else {
                                val bytes = response.readRawBytes()
                                BulletinBinaryHop(code, null, bytes, tooLarge = bytes.size > maxBytes)
                            }
                        }
                    }
                }
            }
            when {
                hop.code in 300..399 -> {
                    val location = hop.location?.takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("${kind.label}重定向缺少目标地址")
                    val resolved = BulletinDetailParser.resolveUrl(location, currentUrl)
                        ?: throw IllegalStateException("${kind.label}重定向地址非法")
                    currentUrl = normalizeBulletinUrl(resolved)
                    hops++
                }
                hop.code !in 200..299 -> throw IllegalStateException("${kind.httpFailurePrefix}（HTTP ${hop.code}）")
                hop.tooLarge -> throw IllegalStateException(
                    if (kind == BinaryKind.IMAGE) {
                        "图片超过 ${maxBytes / (1024 * 1024)}MB 限制"
                    } else {
                        "附件超过 ${maxBytes / (1024 * 1024)}MB 限制，请使用浏览器下载"
                    },
                )
                kind == BinaryKind.IMAGE && hop.bytes.isEmpty() -> throw IllegalStateException("图片内容为空")
                else -> return hop.bytes
            }
        }
        throw IllegalStateException("${kind.label}重定向次数过多")
    }

    private suspend fun fetchHtml(targetUrl: String, accept: String): Pair<String, String> {
        var currentUrl = normalizeBulletinUrl(targetUrl)
        var hops = 0
        while (hops < MAX_REDIRECTS) {
            validateAllowedHost(currentUrl)
            val hop = if (customTransport != null) {
                customTransport.getHtml(
                    url = currentUrl,
                    userAgent = USER_AGENT,
                    accept = accept,
                )
            } else {
                routed(currentUrl) { client ->
                    val response = client.get(currentUrl) {
                        header(HttpHeaders.UserAgent, USER_AGENT)
                        header(HttpHeaders.Accept, accept)
                        header("Accept-Language", "zh-CN,zh;q=0.9")
                    }
                    val code = response.status.value
                    val location = response.headers[HttpHeaders.Location]
                    val body = if (code in 200..299) response.bodyAsText() else ""
                    BulletinHtmlHop(code, location, body)
                }
            }
            if (hop.code in 300..399) {
                val location = hop.location?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("页面重定向缺少目标地址")
                currentUrl = normalizeBulletinUrl(
                    BulletinDetailParser.resolveUrl(location, currentUrl)
                        ?: throw IllegalStateException("页面重定向地址非法"),
                )
                hops++
                continue
            }
            if (hop.code !in 200..299) throw IllegalStateException("请求失败（HTTP ${hop.code}）")
            return currentUrl to hop.body
        }
        throw IllegalStateException("页面重定向次数过多")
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

    private fun validateAllowedHost(url: String) {
        val host = hostOf(url).lowercase()
        if (host != "nuist.edu.cn" && !host.endsWith(".nuist.edu.cn")) {
            throw IllegalStateException("不支持访问非南信大域名：$host")
        }
    }

    private fun hostOf(url: String): String =
        url.substringAfter("://", "")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')

    /** 解析公告列表，独立于网络以便各宿主和单元测试复用（委托给与 Android 对齐的 [BulletinListParser]）。 */
    fun parseHtml(
        html: String,
        baseUrl: String,
        category: BulletinCategory = BulletinCategory.ALL,
    ): BulletinPage = BulletinListParser.parseListPage(html, baseUrl, category.id)

    /**
     * 构造全站搜索地址（与 Android `BulletinClient.search` 一致）：
     * 关键词 UTF-8 → 标准 Base64 → application/x-www-form-urlencoded 编码。
     */
    @OptIn(ExperimentalEncodingApi::class)
    internal fun buildSearchUrl(keyword: String, scope: BulletinSearchScope): String {
        val base64 = Base64.encode(keyword.trim().encodeToByteArray())
        val encodedKeyword = urlEncodeFormComponent(base64)
        return "${BulletinCategory.BASE_URL}ssjgy.jsp?urltype=tree.TreeTempUrl&wbtreeid=1047" +
            "&showkeycode=$encodedKeyword&searchCondition=${scope.paramValue}"
    }

    private fun urlEncodeFormComponent(value: String): String {
        val safe = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.*"
        val bytes = value.encodeToByteArray()
        val hex = "0123456789ABCDEF"
        val out = StringBuilder(bytes.size * 3)
        for (byte in bytes) {
            val code = byte.toInt() and 0xFF
            val ch = code.toChar()
            when {
                code < 128 && ch in safe -> out.append(ch)
                ch == ' ' -> out.append('+')
                else -> {
                    out.append('%')
                    out.append(hex[code shr 4])
                    out.append(hex[code and 0x0F])
                }
            }
        }
        return out.toString()
    }

    private fun looksLikeCampusAuthPage(finalUrl: String, html: String): Boolean {
        if (finalUrl.contains("/authserver/login", ignoreCase = true)) return true
        if (AUTH_MARKER in html) return true
        if (html.length < 300 && html.contains("统一身份认证")) return true
        return false
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 12_000L
        const val READ_TIMEOUT_MS = 15_000L
        const val MAX_CONCURRENT_IMAGE_DOWNLOADS = 4
        const val MAX_REDIRECTS = 5
        const val MAX_IMAGE_BYTES = 10 * 1024 * 1024L
        const val MAX_ATTACHMENT_BYTES = 30 * 1024 * 1024L
        const val BOM = "\uFEFF"
        const val AUTH_MARKER = "/system/resource/code/auth/auth.htm"
        const val HTML_ACCEPT = "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8"
        const val IMAGE_ACCEPT = "image/avif,image/webp,image/apng,image/*,*/*;q=0.8"
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}
