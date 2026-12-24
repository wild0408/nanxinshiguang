package com.wild0408.nanxinshiguang.feature.library.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnHttpRoute
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 南信大图书馆公开检索客户端，不需要统一门户登录。 */
class KtorLibraryClient(
    private val vpnRoute: CampusVpnHttpRoute? = null,
) {
    private val client by lazy { HttpClientFactory.createDirectClient(requestTimeoutMs = 15_000L) }
    private val base = "https://elib.nuist.edu.cn/meta-local/opac"

    private suspend fun <T> routed(url: String, block: suspend (io.ktor.client.HttpClient) -> T): T =
        if (vpnRoute != null) vpnRoute.execute(url, client) { block(it) } else block(client)

    private fun HttpRequestBuilder.opac() {
        header("X-Hw-Lang", "zh_CN")
        header("X-Hw-explorer", "m")
        accept(ContentType.Application.Json)
    }

    private suspend fun book(bibId: String, section: String): String {
        require(bibId.isNotBlank() && bibId != "." && bibId != "..")
        val url = "$base/bibs/${bibId.encodeURLPathPart()}/$section"
        val (status, text) = routed(url) { client ->
            val response = client.get(url) { opac() }
            response.status.value to response.bodyAsText()
        }
        check(status in 200..299) { "图书馆返回 HTTP $status" }
        return text
    }

    suspend fun detail(id: String) = LibraryParser.parseBookDetail(id, book(id, "infos"))
        ?: error("无法解析书目详情")

    suspend fun holdings(id: String) = LibraryParser.parseHoldings(book(id, "holdings"))
        ?: error("无法解析馆藏副本")

    suspend fun search(
        keyword: String,
        field: LibrarySearchField = LibrarySearchField.KEYWORD,
        page: Int = 1,
        pageSize: Int = 20,
    ): Result<LibraryPage<LibraryBookSummary>> = runCatching {
        require(keyword.isNotBlank()) { "请输入检索关键词" }
        val body = buildJsonObject {
            put("queryFieldList", buildJsonArray {
                add(buildJsonObject {
                    put("logic", 0)
                    put("field", field.apiField)
                    put("values", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(keyword.trim())) })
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
        val searchUrl = "$base/search/"
        val raw = routed(searchUrl) { client ->
            client.post(searchUrl) {
                opac()
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }.bodyAsText()
        }
        LibraryParser.parseSearchPage(raw) ?: error("图书馆返回数据格式异常")
    }
}
