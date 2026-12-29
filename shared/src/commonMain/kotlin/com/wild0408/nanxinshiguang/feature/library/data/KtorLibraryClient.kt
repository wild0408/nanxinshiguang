package com.wild0408.nanxinshiguang.feature.library.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnHttpRoute
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

/** 图书馆单跳 HTTP 传输端口：默认由 Ktor + [CampusVpnHttpRoute] 实现，Android 可注入基于 `CampusRequest` 的隧道传输。 */
interface LibraryHttpTransport {
    suspend fun executeOpac(method: String, url: String, jsonBody: String?): Pair<Int, String>
    suspend fun downloadCover(url: String, userAgent: String, maxBytes: Int): ByteArray?
}

/** 南信大图书馆公开检索客户端，不需要统一门户登录。 */
class KtorLibraryClient(
    private val vpnRoute: CampusVpnHttpRoute? = null,
    private val customTransport: LibraryHttpTransport? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client by lazy {
        HttpClientFactory.createDirectClient(
            requestTimeoutMs = 15_000L,
            followRedirects = false,
        )
    }
    private val base = "https://elib.nuist.edu.cn/meta-local/opac"

    private suspend fun <T> routed(url: String, block: suspend (HttpClient) -> T): T =
        if (vpnRoute != null) vpnRoute.execute(url, client) { block(it) } else block(client)

    private fun HttpRequestBuilder.opac() {
        header(HttpHeaders.UserAgent, LIBRARY_USER_AGENT)
        header("X-Hw-Lang", "zh_CN")
        header("X-Hw-explorer", "m")
        accept(ContentType.Application.Json)
    }

    private suspend fun executeOpac(method: String, url: String, jsonBody: String? = null): String {
        val (status, text) = if (customTransport != null) {
            customTransport.executeOpac(method, url, jsonBody)
        } else {
            routed(url) { http ->
                val response = if (method == "POST") {
                    http.post(url) {
                        opac()
                        if (jsonBody != null) {
                            contentType(ContentType.Application.Json)
                            setBody(jsonBody)
                        }
                    }
                } else {
                    http.get(url) { opac() }
                }
                response.status.value to response.bodyAsText()
            }
        }
        check(status in 200..299) { "图书馆接口返回 HTTP $status" }
        return text
    }

    private suspend fun book(bibId: String, section: String): String {
        require(bibId.isNotBlank() && bibId != "." && bibId != "..")
        val url = "$base/bibs/${bibId.encodeURLPathPart()}/$section"
        return executeOpac("GET", url)
    }

    suspend fun detail(id: String): LibraryBookDetail =
        LibraryParser.parseBookDetail(id, book(id, "infos"))
            ?: error("书目详情返回了无法解析的响应")

    suspend fun holdings(id: String): List<LibraryHolding> =
        LibraryParser.parseHoldings(book(id, "holdings"))
            ?: error("馆藏副本返回了无法解析的响应")

    suspend fun fetchBookDetail(bibId: String): Result<LibraryBookDetail> = try {
        Result.success(detail(bibId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    suspend fun fetchHoldings(bibId: String): Result<List<LibraryHolding>> = try {
        Result.success(holdings(bibId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    /**
     * 拉取图书封面：只允许南信大图书馆/合作封面域名，限制 2MB、不跟随重定向且响应类型必须为图片。
     */
    suspend fun fetchCover(bibId: String, isbns: List<String>): ByteArray? {
        if (bibId.isBlank() || isbns.isEmpty()) return null
        return try {
            val payload = buildJsonObject {
                put("isbns", buildJsonArray { isbns.forEach { add(JsonPrimitive(it)) } })
                put("bibIds", buildJsonArray { add(JsonPrimitive(bibId)) })
            }.toString()
            val raw = executeOpac("POST", "$base/search/extend3?coversOnly=true", payload)
            val root = json.parseToJsonElement(raw) as? JsonObject ?: return null
            if (root["code"]?.jsonPrimitive?.intOrNull != 0) return null
            val data = root["data"] as? JsonObject ?: return null
            val covers = data[bibId] as? JsonArray ?: return null
            for (el in covers) {
                val rawUrl = (el as? JsonObject)?.get("imageUrl")?.jsonPrimitive?.contentOrNull?.trim()
                    ?: continue
                val normalized = sanitizeCoverUrl(rawUrl) ?: continue
                val bytes = downloadCoverBytes(normalized)
                if (bytes != null && bytes.isNotEmpty()) return bytes
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * 批量拉取检索结果页的图书封面（单次 `extend3?coversOnly=true` + 并发下载）。
     * @param items `(bibId, isbn)` 列表
     */
    suspend fun fetchCoversBatch(items: List<Pair<String, String>>): Map<String, ByteArray> {
        val valid = items.filter { (bibId, isbn) -> bibId.isNotBlank() && isbn.isNotBlank() }
        if (valid.isEmpty()) return emptyMap()
        return try {
            val payload = buildJsonObject {
                put("isbns", buildJsonArray { valid.forEach { (_, isbn) -> add(JsonPrimitive(isbn)) } })
                put("bibIds", buildJsonArray { valid.forEach { (bibId, _) -> add(JsonPrimitive(bibId)) } })
            }.toString()
            val raw = executeOpac("POST", "$base/search/extend3?coversOnly=true", payload)
            val root = json.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
            if (root["code"]?.jsonPrimitive?.intOrNull != 0) return emptyMap()
            val data = root["data"] as? JsonObject ?: return emptyMap()
            coroutineScope {
                valid.map { (bibId, _) ->
                    async {
                        val covers = data[bibId] as? JsonArray ?: return@async null
                        for (el in covers) {
                            val rawUrl = (el as? JsonObject)?.get("imageUrl")?.jsonPrimitive?.contentOrNull?.trim()
                                ?: continue
                            val normalized = sanitizeCoverUrl(rawUrl) ?: continue
                            val bytes = downloadCoverBytes(normalized)
                            if (bytes != null && bytes.isNotEmpty()) return@async bibId to bytes
                        }
                        null
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    internal fun sanitizeCoverUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "https://elib.nuist.edu.cn$trimmed"
            else -> trimmed
        }
        val schemeSeparator = withScheme.indexOf("://")
        if (schemeSeparator <= 0) return null
        val scheme = withScheme.substring(0, schemeSeparator).lowercase()
        if (scheme != "http" && scheme != "https") return null
        val afterScheme = withScheme.substring(schemeSeparator + 3)
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.isBlank() || '@' in authority) return null
        val host = authority.substringBefore(':').lowercase()
        val portText = authority.substringAfter(':', "")
        if (portText.isNotEmpty() && portText != "80" && portText != "443") return null
        val allowed = host == "elib.nuist.edu.cn" ||
            host == "cover.duxiu.com" ||
            host.endsWith(".hwlsp.cn") ||
            host.endsWith(".ddimg.cn") ||
            host.endsWith(".360buyimg.com") ||
            host.endsWith(".doubanio.com") ||
            host.endsWith(".chaoxing.com")
        if (!allowed) return null
        val pathAndQuery = afterScheme.substring(authority.length)
        return "https://$host$pathAndQuery"
    }

    private suspend fun downloadCoverBytes(url: String): ByteArray? {
        if (customTransport != null) {
            return customTransport.downloadCover(url, LIBRARY_USER_AGENT, MAX_COVER_BYTES)
        }
        return try {
            val response = client.get(url) {
                header(HttpHeaders.UserAgent, LIBRARY_USER_AGENT)
            }
            if (response.status.value !in 200..299) return null
            val contentType = response.contentType()?.toString()?.lowercase().orEmpty()
            if (!contentType.startsWith("image/")) return null
            val declared = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
            if (declared != null && declared > MAX_COVER_BYTES) return null
            val bytes = response.readRawBytes()
            bytes.takeIf { it.isNotEmpty() && it.size <= MAX_COVER_BYTES }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun search(
        keyword: String,
        field: LibrarySearchField = LibrarySearchField.KEYWORD,
        page: Int = 1,
        pageSize: Int = 20,
    ): Result<LibraryPage<LibraryBookSummary>> = try {
        val trimmed = keyword.trim()
        require(trimmed.isNotEmpty()) { "请输入检索关键词" }
        val body = buildJsonObject {
            put("queryFieldList", buildJsonArray {
                add(buildJsonObject {
                    put("logic", 0)
                    put("field", field.apiField)
                    put("values", buildJsonArray { add(JsonPrimitive(trimmed)) })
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
        }
        val raw = executeOpac("POST", "$base/search/", body.toString())
        val parsed = LibraryParser.parseSearchPage(raw) ?: error("馆藏检索返回了无法解析的响应")
        Result.success(parsed)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    private companion object {
        const val MAX_COVER_BYTES = 2 * 1024 * 1024
        const val LIBRARY_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/128.0.0.0 Mobile Safari/537.36"
    }
}
