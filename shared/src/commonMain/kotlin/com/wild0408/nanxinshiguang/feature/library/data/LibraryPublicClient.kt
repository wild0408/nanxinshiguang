package com.wild0408.nanxinshiguang.feature.library.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 南信大图书馆公开检索客户端，不需要统一门户登录。 */
class LibraryPublicClient {
    private val client by lazy { HttpClientFactory.createDirectClient(requestTimeoutMs = 15_000L) }
    private val json = Json { ignoreUnknownKeys = true }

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
        val raw = client.post("https://elib.nuist.edu.cn/meta-local/opac/search/") {
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }.bodyAsText()
        LibraryParser.parseSearchPage(raw) ?: error("图书馆返回数据格式异常")
    }
}
