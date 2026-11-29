package com.wild0408.nanxinshiguang.data.parser

import com.wild0408.nanxinshiguang.data.model.InnovationCreditItem
import com.wild0408.nanxinshiguang.data.model.InnovationCreditSnapshot

/**
 * 南信大创新创业学分子系统（`cxxf.nuist.edu.cn`）HTML 表格解析器。
 */
object InnovationCreditParser {

    const val SUMMARY_TABLE_ID = "c_app_page_index_SummaryQuery_table"
    const val DETAIL_TABLE_ID = "c_app_page_index_Summary_table"

    fun parse(
        summaryHtml: String,
        detailHtml: String,
        fetchedAtMillis: Long,
    ): InnovationCreditSnapshot? {
        val summaryRows = parseHtmlTableById(summaryHtml, SUMMARY_TABLE_ID) ?: return null
        val detailRows = parseHtmlTableById(detailHtml, DETAIL_TABLE_ID) ?: return null

        val firstSummary = summaryRows.firstOrNull().orEmpty()
        val total = firstSummary["总学分"]?.trim().orEmpty().ifEmpty { "0" }
        val grade = firstSummary["成绩"]?.trim().orEmpty()

        val items = detailRows.mapNotNull { row ->
            val name = row["项目名称"]?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            InnovationCreditItem(
                name = name,
                date = row["取得成果日期"]?.trim().orEmpty(),
                category1 = row["认定大类"]?.trim().orEmpty(),
                category2 = row["认定小类"]?.trim().orEmpty(),
                level = row["获奖等级或排名"]?.trim().orEmpty(),
                standardScore = row["参照分值"]?.trim().orEmpty(),
                score = row["实际分值"]?.trim().orEmpty(),
                batch = row["所属批次"]?.trim().orEmpty(),
                status = row["状态"]?.trim().orEmpty(),
            )
        }

        return InnovationCreditSnapshot(
            totalScore = total,
            gradeText = grade,
            items = items,
            fetchedAtMillis = fetchedAtMillis,
        )
    }

    internal fun parseHtmlTableById(html: String, tableId: String): List<Map<String, String>>? {
        val tableOpen = Regex(
            "<table\\b[^>]*\\bid\\s*=\\s*[\"']${Regex.escape(tableId)}[\"'][^>]*>",
            RegexOption.IGNORE_CASE,
        ).find(html) ?: return null
        val closeIdx = html.indexOf("</table>", startIndex = tableOpen.range.last + 1, ignoreCase = true)
        if (closeIdx < 0) return null
        val tableBody = html.substring(tableOpen.range.last + 1, closeIdx)

        val rowRegex = Regex("<tr\\b[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val cellRegex = Regex("<t[hd]\\b[^>]*>(.*?)</t[hd]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        val rows = rowRegex.findAll(tableBody).map { m ->
            cellRegex.findAll(m.groupValues[1]).map { c -> stripHtml(c.groupValues[1]) }.toList()
        }.filter { it.isNotEmpty() }.toList()

        if (rows.isEmpty()) return emptyList()
        val headers = rows.first()
        return rows.drop(1).map { cells ->
            buildMap {
                headers.forEachIndexed { idx, header ->
                    if (header.isNotEmpty() && idx < cells.size) {
                        put(header, cells[idx])
                    }
                }
            }
        }
    }

    private val htmlTagRegex = Regex("""<(?:[^>"']|"[^"]*"|'[^']*')*>""")

    private fun stripHtml(raw: String): String {
        val noTags = raw.replace(htmlTagRegex, " ")
        return noTags
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
