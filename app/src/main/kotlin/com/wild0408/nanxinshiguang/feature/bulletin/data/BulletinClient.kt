package com.wild0408.nanxinshiguang.feature.bulletin.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * 南京信息工程大学信息公告公开 HTTPS 客户端（零登录依赖）。
 */
@Single
class BulletinClient(
    /** 校园 VPN 网关：校外时公告站需要走隧道。 */
    private val vpnGateway: com.wild0408.nanxinshiguang.core.network.CampusVpnGateway,
    /** 校园网探测器：已在校内则直连，不建隧道。 */
    private val campusDetector: com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector,
) {

    /** 限制图片并发下载数，避免多图公告瞬间在 VPN 隧道上起 20+ 条并发 TCP 连接引发丢包重传。 */
    private val imageDownloadSemaphore = Semaphore(MAX_CONCURRENT_IMAGE_DOWNLOADS)

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_CONCURRENT_IMAGE_DOWNLOADS = 4
        private const val MAX_HTML_BYTES = 4 * 1024 * 1024
        private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024L
        private const val MAX_ATTACHMENT_BYTES = 30 * 1024 * 1024L
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }

    suspend fun fetchList(
        category: BulletinCategory,
        pageUrl: String? = null,
    ): BulletinPage = withContext(Dispatchers.IO) {
        val targetUrl = pageUrl?.takeIf { it.isNotBlank() } ?: category.listUrl()
        val (finalUrl, html) = fetchHtml(targetUrl)
        BulletinParser.parseListPage(
            html = html,
            baseUrl = finalUrl,
            categoryId = category.id,
        )
    }

    @OptIn(ExperimentalEncodingApi::class)
    suspend fun search(
        keyword: String,
        scope: BulletinSearchScope,
        pageUrl: String? = null,
    ): BulletinPage = withContext(Dispatchers.IO) {
        val targetUrl = pageUrl?.takeIf { it.isNotBlank() } ?: run {
            val encodedKeyword = URLEncoder.encode(
                Base64.encode(keyword.trim().toByteArray(Charsets.UTF_8)),
                "UTF-8",
            )
            "${BulletinCategory.BASE_URL}ssjgy.jsp?urltype=tree.TreeTempUrl&wbtreeid=1047&showkeycode=$encodedKeyword&searchCondition=${scope.paramValue}"
        }
        val (finalUrl, html) = fetchHtml(targetUrl)
        BulletinParser.parseListPage(
            html = html,
            baseUrl = finalUrl,
            categoryId = "search",
        )
    }

    suspend fun fetchDetail(item: BulletinItem): BulletinDetail = withContext(Dispatchers.IO) {
        val (finalUrl, html) = fetchHtml(item.url)
        BulletinParser.parseDetailPage(
            html = html,
            pageUrl = finalUrl,
            fallbackTitle = item.title,
            fallbackPublisher = item.publisher,
            fallbackDate = item.publishDate,
            fallbackCategory = item.categoryLabel,
        )
    }

    private data class FileHopResponse(
        val code: Int,
        val location: String?,
        val totalBytes: Long,
        val tooLarge: Boolean,
    )

    suspend fun downloadImage(
        imageUrl: String,
        cacheDir: File,
    ): File = withContext(Dispatchers.IO) {
        val normalizedUrl = upgradeNuistHttpToHttps(imageUrl)
        validateAllowedHost(normalizedUrl)
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val hash = normalizedUrl.hashCode().toUInt().toString(16)
        val outFile = File(cacheDir, "img_$hash.bin")
        if (outFile.exists() && outFile.length() > 0L) {
            return@withContext outFile
        }

        imageDownloadSemaphore.withPermit {
            if (outFile.exists() && outFile.length() > 0L) {
                return@withPermit outFile
            }
            val tempFile = File(cacheDir, "img_$hash.part")
            var currentUrl = normalizedUrl
            var hops = 0
            try {
                while (hops < 5) {
                    currentUrl = upgradeNuistHttpToHttps(currentUrl)
                    validateAllowedHost(currentUrl)
                    val hop = com.wild0408.nanxinshiguang.core.network.CampusRequest.executeWithConnection(
                        url = currentUrl,
                        gateway = vpnGateway,
                        detector = campusDetector,
                        timeoutMs = READ_TIMEOUT_MS,
                    ) { conn ->
                        conn.connectTimeout = CONNECT_TIMEOUT_MS
                        conn.readTimeout = READ_TIMEOUT_MS
                        conn.requestMethod = "GET"
                        conn.instanceFollowRedirects = false
                        conn.setRequestProperty("User-Agent", USER_AGENT)
                        conn.setRequestProperty("Referer", BulletinCategory.BASE_URL)
                        conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")

                        val code = conn.responseCode
                        if (code in 300..399) {
                            FileHopResponse(code, conn.getHeaderField("Location"), 0L, false)
                        } else if (code !in 200..299) {
                            FileHopResponse(code, null, 0L, false)
                        } else if (conn.contentLengthLong > MAX_IMAGE_BYTES) {
                            FileHopResponse(code, null, 0L, true)
                        } else {
                            var total = 0L
                            var exceeded = false
                            conn.inputStream.use { input ->
                                tempFile.outputStream().use { output ->
                                    val buf = ByteArray(16 * 1024)
                                    while (true) {
                                        val read = input.read(buf)
                                        if (read < 0) break
                                        total += read
                                        if (total > MAX_IMAGE_BYTES) {
                                            exceeded = true
                                            break
                                        }
                                        output.write(buf, 0, read)
                                    }
                                }
                            }
                            FileHopResponse(code, null, total, exceeded)
                        }
                    }
                    if (hop.code in 300..399) {
                        val loc = hop.location ?: throw IOException("图片重定向缺少目标地址")
                        currentUrl = URI(currentUrl).resolve(loc).toString()
                        hops++
                        continue
                    }
                    if (hop.code !in 200..299) {
                        throw IOException("图片加载失败（HTTP ${hop.code}）")
                    }
                    if (hop.tooLarge) {
                        throw IOException("图片超过 10MB 限制")
                    }
                    if (hop.totalBytes == 0L) throw IOException("图片内容为空")
                    if (!tempFile.renameTo(outFile)) {
                        tempFile.copyTo(outFile, overwrite = true)
                        tempFile.delete()
                    }
                    return@withPermit outFile
                }
                throw IOException("图片重定向次数过多")
            } finally {
                if (tempFile.exists()) tempFile.delete()
            }
        }
    }

    private fun upgradeNuistHttpToHttps(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            val host = runCatching { URI(trimmed).host?.lowercase() }.getOrNull().orEmpty()
            if (host == "nuist.edu.cn" || host.endsWith(".nuist.edu.cn")) {
                "https://" + trimmed.substring(7)
            } else {
                trimmed
            }
        } else {
            trimmed
        }
    }

    suspend fun downloadAttachment(
        attachment: BulletinAttachment,
        cacheDir: File,
    ): File = withContext(Dispatchers.IO) {
        validateAllowedHost(attachment.url)
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val safeName = buildSafeFileName(attachment)
        val outFile = File(cacheDir, safeName)
        if (outFile.exists() && outFile.length() > 0L) {
            return@withContext outFile
        }

        val tempFile = File(cacheDir, "$safeName.part")
        var currentUrl = attachment.url
        var hops = 0
        try {
            while (hops < 5) {
                validateAllowedHost(currentUrl)
                val hop = com.wild0408.nanxinshiguang.core.network.CampusRequest.executeWithConnection(
                    url = currentUrl,
                    gateway = vpnGateway,
                    detector = campusDetector,
                    timeoutMs = READ_TIMEOUT_MS,
                ) { conn ->
                    conn.connectTimeout = CONNECT_TIMEOUT_MS
                    conn.readTimeout = READ_TIMEOUT_MS
                    conn.requestMethod = "GET"
                    conn.instanceFollowRedirects = false
                    conn.setRequestProperty("User-Agent", USER_AGENT)
                    conn.setRequestProperty("Referer", BulletinCategory.BASE_URL)

                    val code = conn.responseCode
                    if (code in 300..399) {
                        FileHopResponse(code, conn.getHeaderField("Location"), 0L, false)
                    } else if (code !in 200..299) {
                        FileHopResponse(code, null, 0L, false)
                    } else if (conn.contentLengthLong > MAX_ATTACHMENT_BYTES) {
                        FileHopResponse(code, null, 0L, true)
                    } else {
                        var total = 0L
                        var exceeded = false
                        conn.inputStream.use { input ->
                            tempFile.outputStream().use { output ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read < 0) break
                                    total += read
                                    if (total > MAX_ATTACHMENT_BYTES) {
                                        exceeded = true
                                        break
                                    }
                                    output.write(buf, 0, read)
                                }
                            }
                        }
                        FileHopResponse(code, null, total, exceeded)
                    }
                }
                if (hop.code in 300..399) {
                    val loc = hop.location ?: throw IOException("附件重定向缺少目标地址")
                    currentUrl = URI(currentUrl).resolve(loc).toString()
                    hops++
                    continue
                }
                if (hop.code !in 200..299) {
                    throw IOException("下载附件失败（HTTP ${hop.code}）")
                }
                if (hop.tooLarge) {
                    throw IOException("附件超过 30MB 限制，请使用浏览器下载")
                }
                if (!tempFile.renameTo(outFile)) {
                    tempFile.copyTo(outFile, overwrite = true)
                    tempFile.delete()
                }
                return@withContext outFile
            }
            throw IOException("附件重定向次数过多")
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private data class HtmlHopResponse(
        val code: Int,
        val location: String?,
        val contentType: String?,
        val bytes: ByteArray?,
    )

    private suspend fun fetchHtml(url: String): Pair<String, String> {
        var currentUrl = url
        var hops = 0
        while (hops < 5) {
            validateAllowedHost(currentUrl)
            val hop = com.wild0408.nanxinshiguang.core.network.CampusRequest.executeWithConnection(
                url = currentUrl,
                gateway = vpnGateway,
                detector = campusDetector,
                timeoutMs = READ_TIMEOUT_MS,
            ) { conn ->
                conn.connectTimeout = CONNECT_TIMEOUT_MS
                conn.readTimeout = READ_TIMEOUT_MS
                conn.requestMethod = "GET"
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("User-Agent", USER_AGENT)
                conn.setRequestProperty("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
                conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")

                val code = conn.responseCode
                if (code in 300..399) {
                    HtmlHopResponse(
                        code = code,
                        location = conn.getHeaderField("Location"),
                        contentType = null,
                        bytes = null,
                    )
                } else if (code !in 200..299) {
                    HtmlHopResponse(
                        code = code,
                        location = null,
                        contentType = null,
                        bytes = null,
                    )
                } else {
                    val bytes = conn.inputStream.use { stream ->
                        val buffer = ByteArray(8192)
                        val out = java.io.ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val n = stream.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > MAX_HTML_BYTES) break
                            out.write(buffer, 0, n)
                        }
                        out.toByteArray()
                    }
                    HtmlHopResponse(
                        code = code,
                        location = null,
                        contentType = conn.contentType,
                        bytes = bytes,
                    )
                }
            }
            if (hop.code in 300..399) {
                val loc = hop.location ?: throw IOException("页面重定向缺少目标地址")
                currentUrl = URI(currentUrl).resolve(loc).toString()
                hops++
                continue
            }
            if (hop.code !in 200..299) {
                throw IOException("请求失败（HTTP ${hop.code}）")
            }
            val charset = parseCharset(hop.contentType)
            return currentUrl to String(hop.bytes ?: ByteArray(0), charset)
        }
        throw IOException("页面重定向次数过多")
    }

    private fun parseCharset(contentType: String?): Charset {
        val raw = contentType?.substringAfter("charset=", "")?.substringBefore(';')?.trim().orEmpty()
        return runCatching {
            if (raw.isNotEmpty()) Charset.forName(raw) else Charsets.UTF_8
        }.getOrDefault(Charsets.UTF_8)
    }

    private fun validateAllowedHost(url: String) {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull().orEmpty()
        if (host != "nuist.edu.cn" && !host.endsWith(".nuist.edu.cn")) {
            throw IOException("不支持访问非南信大域名：$host")
        }
    }

    private fun buildSafeFileName(attachment: BulletinAttachment): String {
        val hash = attachment.url.hashCode().toUInt().toString(16)
        val rawBase = attachment.name
            .replace(Regex("""[\\/:*?"<>|\r\n]"""), "_")
            .trim()
            .take(48)
            .ifEmpty { "attachment" }
        val ext = attachment.extension.lowercase().takeIf { it != "file" && it.isNotBlank() }
        val withExt = if (ext != null && !rawBase.endsWith(".$ext", ignoreCase = true)) {
            "$rawBase.$ext"
        } else {
            rawBase
        }
        return "${hash}_$withExt"
    }
}
