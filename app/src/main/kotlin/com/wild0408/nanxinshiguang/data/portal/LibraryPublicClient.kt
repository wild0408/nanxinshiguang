package com.wild0408.nanxinshiguang.data.portal

import com.wild0408.nanxinshiguang.data.model.LibraryBookDetail
import com.wild0408.nanxinshiguang.data.model.LibraryBookSummary
import com.wild0408.nanxinshiguang.data.model.LibraryHolding
import com.wild0408.nanxinshiguang.data.model.LibraryPage
import com.wild0408.nanxinshiguang.data.model.LibrarySearchField
import com.wild0408.nanxinshiguang.data.parser.LibraryParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private const val LIBRARY_OPAC_BASE = "https://elib.nuist.edu.cn/meta-local/opac"
private const val LIBRARY_USER_AGENT = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/128.0.0.0 Mobile Safari/537.36"
private const val MAX_COVER_BYTES = 2 * 1024 * 1024
private val DANGDANG_COVER_HOST = Regex("""^img3m[0-9]\.ddimg\.cn$""")

/**
 * 南信大图书馆公开馆藏检索与书目详情客户端（无需登录）。
 */
object LibraryPublicClient {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 隧道网关提供者，由 DI 在启动时注入。
     *
     * 之所以用函数而不是构造参数：本客户端是无状态 object，
     * 且书籍检索/封面下载都不该因缺少网关而失败。
     */
    var vpnGatewayProvider: (() -> com.wild0408.nanxinshiguang.data.network.CampusVpnGateway)? = null

    /** 校园网探测器提供者；已在校园网内时直连，不建隧道。 */
    var campusDetectorProvider: (() -> com.wild0408.nanxinshiguang.data.network.CampusNetworkDetector)? = null

    private fun vpnGateway(): com.wild0408.nanxinshiguang.data.network.CampusVpnGateway =
        vpnGatewayProvider?.invoke()
            ?: com.wild0408.nanxinshiguang.data.network.CampusVpnGateway(
                tunnel = com.wild0408.nanxinshiguang.data.network.UnavailableVpnTunnel,
            )

    suspend fun search(
        keyword: String,
        field: LibrarySearchField,
        page: Int = 1,
        pageSize: Int = 20,
    ): Result<LibraryPage<LibraryBookSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = keyword.trim()
            require(trimmed.isNotEmpty()) { "请输入检索关键词" }
            val payload = buildJsonObject {
                put("queryFieldList", buildJsonArray {
                    add(buildJsonObject {
                        put("logic", 0)
                        put("field", field.apiField)
                        put("values", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(trimmed)) })
                        put("operator", field.apiOperator)
                    })
                })
                put("sortField", "relevance")
                put("sortType", "desc")
                put("indexName", "idx.opac")
                put("collapseField", "groupId")
                put("filterFieldList", buildJsonArray {})
                put("page", page)
                put("pageSize", pageSize)
            }.toString()

            val body = execute("POST", "$LIBRARY_OPAC_BASE/search/", payload)
            LibraryParser.parseSearchPage(body)
                ?: throw IOException("馆藏检索返回了无法解析的响应")
        }
    }

    suspend fun fetchBookDetail(bibId: String): Result<LibraryBookDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val encodedId = URLEncoder.encode(bibId, StandardCharsets.UTF_8.name())
            val body = execute("GET", "$LIBRARY_OPAC_BASE/bibs/$encodedId/infos", null)
            LibraryParser.parseBookDetail(bibId, body)
                ?: throw IOException("书目详情返回了无法解析的响应")
        }
    }

    suspend fun fetchHoldings(bibId: String): Result<List<LibraryHolding>> = withContext(Dispatchers.IO) {
        runCatching {
            val encodedId = URLEncoder.encode(bibId, StandardCharsets.UTF_8.name())
            val body = execute("GET", "$LIBRARY_OPAC_BASE/bibs/$encodedId/holdings", null)
            LibraryParser.parseHoldings(body)
                ?: throw IOException("馆藏副本返回了无法解析的响应")
        }
    }

    suspend fun fetchCover(bibId: String, isbns: List<String>): ByteArray? = withContext(Dispatchers.IO) {
        if (bibId.isBlank() || isbns.isEmpty()) return@withContext null
        runCatching {
            val payload = buildJsonObject {
                put("isbns", buildJsonArray { isbns.forEach { add(JsonPrimitive(it)) } })
                put("bibIds", buildJsonArray { add(JsonPrimitive(bibId)) })
            }.toString()
            val body = execute("POST", "$LIBRARY_OPAC_BASE/search/extend3?coversOnly=true", payload)
            val root = json.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
            if (root["code"]?.jsonPrimitive?.intOrNull != 0) return@runCatching null
            val data = root["data"] as? JsonObject ?: return@runCatching null
            val covers = data[bibId] as? JsonArray ?: return@runCatching null
            for (el in covers) {
                val rawUrl = (el as? JsonObject)?.get("imageUrl")?.jsonPrimitive?.contentOrNull?.trim()
                    ?: continue
                val normalized = sanitizeCoverUrl(rawUrl) ?: continue
                val bytes = downloadCoverBytes(normalized)
                if (bytes != null && bytes.isNotEmpty()) return@runCatching bytes
            }
            null
        }.getOrNull()
    }

    private fun sanitizeCoverUrl(raw: String): String? {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!uri.userInfo.isNullOrEmpty()) return null
        if (uri.port != -1 && uri.port != 443 && uri.port != 80) return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme.isNotEmpty() && scheme != "http" && scheme != "https") return null
        val allowedHost = host == "elib.nuist.edu.cn" || host == "img.hwlsp.cn" || DANGDANG_COVER_HOST.matches(host)
        if (!allowedHost) return null
        val path = uri.rawPath.orEmpty()
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        return "https://$host$path$query"
    }

    private fun downloadCoverBytes(url: String): ByteArray? = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 5_000
            conn.readTimeout = 6_000
            conn.instanceFollowRedirects = false
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", LIBRARY_USER_AGENT)
            conn.setRequestProperty("Connection", "close")
            if (conn.responseCode !in 200..299) return@runCatching null
            val contentType = conn.contentType?.lowercase().orEmpty()
            if (!contentType.startsWith("image/")) return@runCatching null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    if (out.size() + read > MAX_COVER_BYTES) return@runCatching null
                    out.write(buf, 0, read)
                }
                out.toByteArray().takeIf { it.isNotEmpty() }
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun execute(method: String, url: String, jsonBody: String?): String {
        var lastError: Exception? = null
        repeat(2) { attempt ->
            // 图书馆站点在校外需要走校园 VPN；隧道不可用时自动回退直连。
            val conn = com.wild0408.nanxinshiguang.data.network.CampusRequest.openConnection(
                url = url,
                gateway = vpnGateway(),
                detector = campusDetectorProvider?.invoke(),
                timeoutMs = 8_000,
            )
            try {
                conn.instanceFollowRedirects = false
                conn.requestMethod = method
                conn.setRequestProperty("User-Agent", LIBRARY_USER_AGENT)
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("X-Hw-Lang", "zh_CN")
                conn.setRequestProperty("X-Hw-explorer", "m")
                conn.setRequestProperty("Connection", "close")
                if (jsonBody != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    conn.outputStream.use { it.write(jsonBody.toByteArray(StandardCharsets.UTF_8)) }
                }
                val status = conn.responseCode
                val stream = if (status >= 400) conn.errorStream else conn.inputStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    throw IOException("图书馆接口返回 HTTP $status")
                }
                return text
            } catch (e: IOException) {
                lastError = e
                if (attempt == 1) throw e
            } finally {
                conn.disconnect()
            }
        }
        throw lastError ?: IOException("图书馆请求失败")
    }
}
