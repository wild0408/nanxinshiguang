package com.wild0408.nanxinshiguang.feature.library.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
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
class KtorLibraryClient {
    private val client by lazy { HttpClientFactory.createDirectClient(requestTimeoutMs = 15_000L) }
    private val base = "https://elib.nuist.edu.cn/meta-local/opac"

    private fun HttpRequestBuilder.opac() {
        header("X-Hw-Lang", "zh_CN")
        header("X-Hw-explorer", "m")
        accept(ContentType.Application.Json)
    }

    private suspend fun book(bibId: String, section: String): String {
        require(bibId.isNotBlank() && bibId != "." && bibId != "..")
        val response = client.get("$base/bibs/${bibId.encodeURLPathPart()}/$section") { opac() }
        check(response.status.isSuccess()) { "图书馆返回 HTTP ${response.status.value}" }
        return response.bodyAsText()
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
        val raw = client.post("$base/search/") {
            opac()
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }.bodyAsText()
        LibraryParser.parseSearchPage(raw) ?: error("图书馆返回数据格式异常")
    }
}
