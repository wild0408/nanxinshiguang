package com.wild0408.nanxinshiguang.data.parser

import com.wild0408.nanxinshiguang.data.model.LibraryBookDetail
import com.wild0408.nanxinshiguang.data.model.LibraryBookSummary
import com.wild0408.nanxinshiguang.data.model.LibraryHolding
import com.wild0408.nanxinshiguang.data.model.LibraryLoanItem
import com.wild0408.nanxinshiguang.data.model.LibraryPage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

object LibraryParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val htmlBreakRegex = Regex("""<br\s*/?>|</(?:p|div|li)\s*>""", RegexOption.IGNORE_CASE)
    private val htmlTagRegex = Regex("""<!--[\s\S]*?-->|<(?:[^>"']|"[^"]*"|'[^']*')*>""")
    private val datePrefixRegex = Regex("""^\d{4}-\d{2}-\d{2}""")
    private val isbnRegex = Regex("""(?<![0-9-])(?:97[89][ -]?)?(?:[0-9][ -]?){9}[0-9Xx](?![0-9-])""")
    private val pageRegex = Regex("""([0-9０-９]+)\s*(?:[页頁](?!\s*[图圖]版)|pages?\b|pp?\b)""", RegexOption.IGNORE_CASE)
    private val entityMap = mapOf(
        "&amp;" to "&",
        "&lt;" to "<",
        "&gt;" to ">",
        "&quot;" to "\"",
        "&apos;" to "'",
        "&nbsp;" to " ",
        "&ensp;" to " ",
        "&emsp;" to " ",
        "&middot;" to "·",
        "&ndash;" to "–",
        "&mdash;" to "—",
        "&hellip;" to "…",
        "&ldquo;" to "“",
        "&rdquo;" to "”",
    )

    fun parseSearchPage(rawJson: String): LibraryPage<LibraryBookSummary>? {
        val data = extractSuccessData(rawJson) ?: return null
        val total = data["total"].asInt() ?: return null
        val rawList = data["dataList"]
        val list = when (rawList) {
            is JsonArray -> rawList
            null, kotlinx.serialization.json.JsonNull -> JsonArray(emptyList())
            else -> return null
        }
        val books = list.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val bibId = obj["bibId"].asCleanText()
            val title = obj["title"].asCleanText()
            if (bibId.isBlank() && title.isBlank()) return@mapNotNull null
            LibraryBookSummary(
                bibId = bibId,
                title = title.ifBlank { "未命名书目" },
                author = obj["author"].asCleanText(),
                publisher = obj["publisher"].asCleanText(),
                pubYear = obj["pub_year"].asCleanText(),
                callNumber = obj["callno"].asCleanText(),
                totalCopies = obj["itemCount"].asInt(),
                availableCopies = obj["circCount"].asInt(),
            )
        }
        return LibraryPage(items = books, total = total)
    }

    fun parseBookDetail(bibId: String, rawJson: String): LibraryBookDetail? {
        val data = extractSuccessData(rawJson) ?: return null
        val rootMap = data["map"] as? JsonObject ?: return null
        val baseMap = ((rootMap["baseInfo"] as? JsonObject)?.get("map") as? JsonObject).orEmpty()
        val detailMap = ((rootMap["detailInfo"] as? JsonObject)?.get("map") as? JsonObject).orEmpty()

        val fields = linkedMapOf<String, String>()
        detailMap.forEach { (k, v) ->
            val cleaned = cleanHtmlText(v.asCleanText())
            if (cleaned.isNotBlank()) fields[k] = cleaned
        }

        val rawTitle = cleanHtmlText(baseMap["title"].asCleanText()).ifBlank {
            fields["题名/责任者"]?.substringBefore('/')?.substringBefore('／')?.trim().orEmpty()
        }
        val rawAuthor = cleanHtmlText(baseMap["author"].asCleanText()).ifBlank {
            fields["个人责任者"].orEmpty()
        }
        val publisher = cleanHtmlText(baseMap["publisher"].asCleanText()).ifBlank {
            fields["出版发行项"].orEmpty()
        }

        val isbnSources = listOf(
            cleanHtmlText(baseMap["isbn"].asCleanText()),
            fields["ISBN"].orEmpty(),
            fields["ISBN及定价"].orEmpty(),
        )
        val isbnDedup = linkedMapOf<String, String>()
        isbnSources.forEach { src ->
            isbnRegex.findAll(src).forEach { m ->
                val normalized = m.value.replace(" ", "").uppercase()
                isbnDedup.putIfAbsent(normalized.replace("-", ""), normalized)
            }
        }

        val isbnAndPrice = fields["ISBN及定价"].orEmpty()
        val price = fields["图书定价"]
            ?: fields["定价"]
            ?: Regex("""(?:CNY|RMB|[¥￥])\s*([0-9]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)
                .find(isbnAndPrice)?.groupValues?.getOrNull(1)?.let { "¥$it" }
            ?: ""

        val extent = fields["载体形态项"] ?: fields["载体形态"] ?: fields["页数"] ?: ""
        val pageCount = pageRegex.find(extent)?.groupValues?.getOrNull(1)?.let { digits ->
            val half = digits.map { ch ->
                if (ch in '０'..'９') (ch.code - 0xFEE0).toChar() else ch
            }.joinToString("")
            "${half}页"
        }

        val summary = fields["提要文摘附注"]
            ?: fields["内容提要"]
            ?: fields["附注"]
            ?: ""

        return LibraryBookDetail(
            bibId = bibId,
            title = rawTitle.ifBlank { "书目详情" },
            author = rawAuthor,
            publisher = publisher,
            isbns = isbnDedup.values.toList(),
            price = price,
            pageCount = pageCount,
            summary = summary,
            fields = fields,
        )
    }

    fun parseHoldings(rawJson: String): List<LibraryHolding>? {
        val data = extractSuccessData(rawJson) ?: return null
        val holdingsEl = data["holdings"] ?: return emptyList()
        val array = when (holdingsEl) {
            is JsonArray -> holdingsEl
            is JsonPrimitive -> {
                val content = holdingsEl.contentOrNull.orEmpty().trim()
                if (content.isBlank()) return emptyList()
                runCatching { json.parseToJsonElement(content) as? JsonArray }.getOrNull() ?: return null
            }
            else -> return null
        }
        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            LibraryHolding(
                libraryName = obj["library"].asCleanText(),
                location = obj["locationName"].asCleanText().ifBlank { obj["location"].asCleanText() },
                callNumber = obj["callNo"].asCleanText(),
                shelfMark = obj["shelfMark"].asCleanText(),
                status = obj["status"].asCleanText().ifBlank { "未知状态" },
            )
        }
    }

    fun parseLoansPage(rawJson: String): LibraryPage<LibraryLoanItem>? {
        val data = extractSuccessData(rawJson) ?: return null
        val total = data["total"].asInt() ?: return null
        val rawItems = data["items"]
        val array = when (rawItems) {
            is JsonArray -> rawItems
            null, kotlinx.serialization.json.JsonNull -> JsonArray(emptyList())
            else -> return null
        }
        val loans = array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val attrs = obj["bibAttrs"] as? JsonObject
            val statusCode = obj["loanStatus"].asCleanText()
            val statusLabel = when (statusCode.lowercase()) {
                "overdue" -> "已逾期"
                "soon" -> "即将到期"
                else -> "借阅中"
            }
            LibraryLoanItem(
                bibId = obj["bibId"].asCleanText(),
                title = attrs?.get("title").asCleanText().ifBlank { "未命名图书" },
                author = attrs?.get("author").asCleanText(),
                location = obj["location"].asCleanText(),
                loanDate = extractDate(obj["loanDate"].asCleanText()),
                dueDate = extractDate(obj["dueDate"].asCleanText()),
                statusCode = statusCode,
                statusLabel = statusLabel,
            )
        }
        return LibraryPage(items = loans, total = total)
    }

    private fun extractSuccessData(rawJson: String): JsonObject? {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return null
        if (root["code"].asInt() != 0) return null
        return root["data"] as? JsonObject
    }

    private fun extractDate(raw: String): String =
        datePrefixRegex.find(raw)?.value ?: raw

    private fun cleanHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw.replace(htmlBreakRegex, "\n").replace(htmlTagRegex, "")
        entityMap.forEach { (entity, replacement) ->
            if (text.contains(entity)) text = text.replace(entity, replacement)
        }
        return text
            .replace(Regex("""[^\S\n]+"""), " ")
            .replace(Regex(""" *\n+ *"""), "\n")
            .trim()
    }

    private fun JsonElement?.asCleanText(): String = when (this) {
        is JsonPrimitive -> contentOrNull?.trim().orEmpty()
        is JsonArray -> mapNotNull { it.asCleanText().takeIf(String::isNotBlank) }.joinToString("、")
        else -> ""
    }

    private fun JsonElement?.asInt(): Int? = when (this) {
        is JsonPrimitive -> intOrNull ?: contentOrNull?.trim()?.toIntOrNull()
        else -> null
    }
}
