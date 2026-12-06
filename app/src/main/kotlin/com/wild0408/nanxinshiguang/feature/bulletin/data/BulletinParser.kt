package com.wild0408.nanxinshiguang.feature.bulletin.data

import java.net.URI

/**
 * 南京信息工程大学信息公告（https://bulletin.nuist.edu.cn/）纯 Kotlin HTML 解析器。
 * 零三方解析库依赖，支持列表分页、正文结构化提取、附件识别与校内网受限检测。
 */
object BulletinParser {

    private val LI_NEWS_REGEX = Regex(
        """<li\b[^>]*\bclass\s*=\s*["'][^"']*\bnews\b[^"']*["'][^>]*>([\s\S]*?)</li>""",
        RegexOption.IGNORE_CASE,
    )
    private val ANCHOR_REGEX = Regex(
        """<a\b([^>]*)>([\s\S]*?)</a>""",
        RegexOption.IGNORE_CASE,
    )
    private val SPAN_BY_CLASS_TEMPLATE = """<span\b[^>]*\bclass\s*=\s*["'][^"']*\b%s\b[^"']*["'][^>]*>([\s\S]*?)</span>"""
    private val WJJ_SPAN_REGEX = Regex(SPAN_BY_CLASS_TEMPLATE.format("wjj"), RegexOption.IGNORE_CASE)
    private val ORG_SPAN_REGEX = Regex(SPAN_BY_CLASS_TEMPLATE.format("news_org"), RegexOption.IGNORE_CASE)
    private val DATE_SPAN_REGEX = Regex(SPAN_BY_CLASS_TEMPLATE.format("news_date"), RegexOption.IGNORE_CASE)
    private val PAGING_DIV_REGEX = Regex(
        """<div\b[^>]*\bclass\s*=\s*["'][^"']*\bwp_paging\b[^"']*["'][^>]*>([\s\S]*?)</div>""",
        RegexOption.IGNORE_CASE,
    )
    private val TOTAL_COUNT_REGEX = Regex("""总共\s*(\d+)""")
    private val ARTICLE_URL_HINT_REGEX = Regex("""(wbnewsid=\d+|(?:^|/)info/\d+/\d+\.htm)""", RegexOption.IGNORE_CASE)
    private val WBNEWSID_REGEX = Regex("""wbnewsid=(\d+)""", RegexOption.IGNORE_CASE)
    private val INFO_ID_REGEX = Regex("""/info/(\d+)/(\d+)\.htm""", RegexOption.IGNORE_CASE)

    private val SCRIPT_STYLE_REGEX = Regex(
        """<(script|style|noscript)\b[^>]*>[\s\S]*?</\1>""",
        RegexOption.IGNORE_CASE,
    )
    private val HTML_COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
    private val TAG_REGEX = Regex("""<[^>]+>""")
    private val ATTR_REGEX = Regex("""([\w:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""")
    private val IMG_REGEX = Regex("""<img\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val IFRAME_REGEX = Regex("""<iframe\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val TABLE_REGEX = Regex("""<table\b""", RegexOption.IGNORE_CASE)
    private val TITLE_TAG_REGEX = Regex("""<title\b[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
    private val H_TAG_REGEX = Regex("""<(h[1-4])\b[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
    private val ATTACHMENT_EXT_REGEX = Regex(
        """\.(pdf|docx?|xlsx?|pptx?|zip|rar|7z|txt|wps|jpe?g|png|gif|bmp|webp|heic|heif|svg|csv|md)(?:$|[?#])""",
        RegexOption.IGNORE_CASE,
    )
    private val ATTACHMENT_HREF_HINT_REGEX = Regex(
        """(download\.jsp|downloadattachurl|system/_content/download)""",
        RegexOption.IGNORE_CASE,
    )
    /** 站内 pdf.js 预览器：正文只嵌入一个 iframe，真实文件地址在 file 参数里。 */
    private val PDFJS_VIEWER_REGEX = Regex(
        """(?:pdfjs/viewer\.html|pdfjs/web/viewer\.html)""",
        RegexOption.IGNORE_CASE,
    )
    private val PDFJS_FILE_PARAM_REGEX = Regex(
        """[?&]file=([^&"']+)""",
        RegexOption.IGNORE_CASE,
    )
    private val NUMERIC_ENTITY_REGEX = Regex("""&#(x[0-9a-fA-F]+|\d+);""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun parseListPage(
        html: String,
        baseUrl: String,
        categoryId: String,
    ): BulletinPage {
        val cleaned = HTML_COMMENT_REGEX.replace(html, "")
        val items = mutableListOf<BulletinItem>()
        val seenUrls = mutableSetOf<String>()

        for (match in LI_NEWS_REGEX.findAll(cleaned)) {
            val rowHtml = match.groupValues[1]
            val articleAnchor = ANCHOR_REGEX.findAll(rowHtml).firstOrNull { anchorMatch ->
                val attrs = parseAttributes(anchorMatch.groupValues[1])
                val href = attrs["href"].orEmpty()
                ARTICLE_URL_HINT_REGEX.containsMatchIn(href)
            } ?: continue

            val attrs = parseAttributes(articleAnchor.groupValues[1])
            val resolvedUrl = resolveUrl(attrs["href"], baseUrl) ?: continue
            if (!seenUrls.add(resolvedUrl)) continue

            val rawTitle = attrs["title"]?.takeIf { it.isNotBlank() }
                ?: stripTags(articleAnchor.groupValues[2])
            val title = normalizeInlineText(rawTitle)
            if (title.isEmpty()) continue

            val categoryLabel = WJJ_SPAN_REGEX.find(rowHtml)?.groupValues?.get(1)
                ?.let { normalizeInlineText(stripTags(it)).removePrefix("[").removeSuffix("]").trim() }
                .orEmpty()
                .ifEmpty {
                    if (categoryId != BulletinCategory.ALL.id) BulletinCategory.fromId(categoryId).label else ""
                }

            val publisher = ORG_SPAN_REGEX.find(rowHtml)?.groupValues?.get(1)
                ?.let { normalizeInlineText(stripTags(it)) }
                .orEmpty()

            val publishDate = DATE_SPAN_REGEX.find(rowHtml)?.groupValues?.get(1)
                ?.let { normalizeInlineText(stripTags(it)) }
                .orEmpty()

            val resolvedCategoryId = if (categoryId != BulletinCategory.ALL.id) {
                categoryId
            } else {
                BulletinCategory.fromLabel(categoryLabel)?.id ?: BulletinCategory.ALL.id
            }

            items += BulletinItem(
                id = extractArticleId(resolvedUrl),
                title = title,
                url = resolvedUrl,
                categoryLabel = categoryLabel,
                publisher = publisher,
                publishDate = publishDate,
                categoryId = resolvedCategoryId,
            )
        }

        val pagingHtml = PAGING_DIV_REGEX.find(cleaned)?.groupValues?.get(1).orEmpty()
        val totalCount = TOTAL_COUNT_REGEX.find(pagingHtml)?.groupValues?.get(1)?.toIntOrNull()
        val nextPageUrl = ANCHOR_REGEX.findAll(pagingHtml).firstOrNull { anchorMatch ->
            val label = normalizeInlineText(stripTags(anchorMatch.groupValues[2]))
            label == "下页" || label == "下一页"
        }?.let { anchorMatch ->
            val href = parseAttributes(anchorMatch.groupValues[1])["href"]
            resolveUrl(href, baseUrl)
        }

        return BulletinPage(
            categoryId = categoryId,
            items = items,
            totalCount = totalCount,
            nextPageUrl = nextPageUrl,
        )
    }

    fun parseDetailPage(
        html: String,
        pageUrl: String,
        fallbackTitle: String = "",
        fallbackPublisher: String = "",
        fallbackDate: String = "",
        fallbackCategory: String = "",
    ): BulletinDetail {
        val noScripts = SCRIPT_STYLE_REGEX.replace(HTML_COMMENT_REGEX.replace(html, ""), "")
        val plainAll = normalizeInlineText(stripTags(noScripts))

        val title = fallbackTitle.ifBlank {
            H_TAG_REGEX.find(noScripts)?.groupValues?.get(2)?.let { normalizeInlineText(stripTags(it)) }
                ?.takeIf { it.isNotBlank() }
                ?: TITLE_TAG_REGEX.find(noScripts)?.groupValues?.get(1)
                    ?.let { normalizeInlineText(stripTags(it)).substringBefore("-").trim() }
                ?: "信息公告"
        }

        if (isCampusRestrictedText(plainAll)) {
            return BulletinDetail(
                url = pageUrl,
                title = title,
                publisher = fallbackPublisher,
                publishDate = fallbackDate,
                categoryLabel = fallbackCategory,
                blocks = emptyList(),
                attachments = emptyList(),
                isCampusRestricted = true,
                hasComplexTable = false,
            )
        }

        val contentHtml = extractPreferredElementHtml(
            noScripts,
            listOf("vsb_content", "wp_articlecontent", "article-content", "article_content", "article-body"),
        ) ?: extractTagBody(noScripts, "article") ?: noScripts

        val attachmentScopeHtml = extractFormOrArticleScope(noScripts) ?: contentHtml
        val attachments = extractAttachments(attachmentScopeHtml, pageUrl)
        val hasComplexTable = TABLE_REGEX.containsMatchIn(contentHtml)
        var blocks = extractContentBlocks(contentHtml, pageUrl)

        // 正文只有一个 pdf.js 内嵌页时，正文区不会产出任何块。
        // 给出明确提示，把阅读动作引到已还原成附件的 PDF 上。
        if (blocks.isEmpty() && attachments.any { it.extension == "pdf" }) {
            blocks = listOf(BulletinBlock.Paragraph("本公告正文以 PDF 形式发布，请点击下方附件在线预览。"))
        }

        return BulletinDetail(
            url = pageUrl,
            title = title,
            publisher = fallbackPublisher,
            publishDate = fallbackDate,
            categoryLabel = fallbackCategory,
            blocks = blocks,
            attachments = attachments,
            isCampusRestricted = false,
            hasComplexTable = hasComplexTable,
        )
    }

    private fun isCampusRestrictedText(text: String): Boolean {
        if (text.contains("该信息仅允许校内地址访问") || text.contains("仅允许校内地址访问")) return true
        if (text.contains("请通过 VPN", ignoreCase = true) || text.contains("请通过vpn", ignoreCase = true)) return true
        return text.length < 300 && (text.contains("统一身份认证") || text.contains("登录后访问"))
    }

    private fun extractFormOrArticleScope(html: String): String? {
        val formStart = Regex(
            """<form\b[^>]*\bname\s*=\s*["']_newscontent_fromname["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        ).find(html)
        if (formStart != null) {
            return extractBalancedBlock(html, formStart.range.first, "form")
        }
        return extractTagBody(html, "article")
    }

    private fun extractPreferredElementHtml(html: String, markers: List<String>): String? {
        for (marker in markers) {
            val regex = Regex(
                """<(div|section|article)\b[^>]*(?:id|class)\s*=\s*["'][^"']*\b${Regex.escape(marker)}\b[^"']*["'][^>]*>""",
                RegexOption.IGNORE_CASE,
            )
            val match = regex.find(html)
            if (match != null) {
                val tagName = match.groupValues[1].lowercase()
                val block = extractBalancedBlock(html, match.range.first, tagName)
                if (!block.isNullOrBlank()) return block
            }
        }
        return null
    }

    private fun extractTagBody(html: String, tagName: String): String? {
        val start = Regex("""<$tagName\b[^>]*>""", RegexOption.IGNORE_CASE).find(html) ?: return null
        return extractBalancedBlock(html, start.range.first, tagName)
    }

    private fun extractBalancedBlock(html: String, startIndex: Int, tagName: String): String? {
        val tagPattern = Regex("""<(/?)$tagName\b[^>]*>""", RegexOption.IGNORE_CASE)
        var depth = 0
        for (match in tagPattern.findAll(html, startIndex)) {
            val isClosing = match.groupValues[1] == "/"
            val isSelfClosing = !isClosing && match.value.trimEnd().endsWith("/>")
            if (!isClosing && !isSelfClosing) {
                depth++
            } else if (isClosing) {
                depth--
                if (depth <= 0) {
                    return html.substring(startIndex, match.range.last + 1)
                }
            }
        }
        return html.substring(startIndex)
    }

    private fun extractContentBlocks(contentHtml: String, pageUrl: String): List<BulletinBlock> {
        val blocks = mutableListOf<BulletinBlock>()
        val seenImages = mutableSetOf<String>()

        for (iframeMatch in IFRAME_REGEX.findAll(contentHtml)) {
            val rawSrc = parseAttributes(iframeMatch.groupValues[1])["src"] ?: continue
            val src = resolveUrl(rawSrc, pageUrl) ?: continue
            // 站内 pdf.js 预览器无法在 WebView 里正常阅读（脚本 + 画布跨域），
            // 这里还原出真实 PDF 地址，交给附件预览用 PdfRenderer 渲染。
            if (PDFJS_VIEWER_REGEX.containsMatchIn(src)) continue
            blocks += BulletinBlock.EmbeddedPage(src)
        }

        // 按顺序扫描段落、标题、列表项、表格行及图片
        val segmentRegex = Regex(
            """<(h[1-4])\b[^>]*>([\s\S]*?)</\1>|<img\b([^>]*)>|<(p|li|tr)\b[^>]*>([\s\S]*?)</\4>""",
            RegexOption.IGNORE_CASE,
        )

        val matchedSegments = segmentRegex.findAll(contentHtml).toList()
        if (matchedSegments.isEmpty()) {
            val fallback = normalizeParagraphText(stripTagsWithBreaks(contentHtml))
            if (fallback.isNotEmpty()) {
                fallback.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach {
                    blocks += BulletinBlock.Paragraph(it)
                }
            }
            return blocks
        }

        for (match in matchedSegments) {
            val headingTag = match.groupValues[1]
            val headingBody = match.groupValues[2]
            val imgAttrsRaw = match.groupValues[3]
            val blockTag = match.groupValues[4]
            val blockBody = match.groupValues[5]

            when {
                headingTag.isNotEmpty() -> {
                    val text = normalizeInlineText(stripTags(headingBody))
                    if (text.isNotEmpty()) {
                        val level = headingTag.substring(1).toIntOrNull() ?: 2
                        blocks += BulletinBlock.Heading(text = text, level = level)
                    }
                }

                imgAttrsRaw.isNotEmpty() -> {
                    appendImageIfValid(imgAttrsRaw, pageUrl, seenImages, blocks)
                }

                blockTag.isNotEmpty() -> {
                    // 先提取段落内部嵌图
                    for (imgMatch in IMG_REGEX.findAll(blockBody)) {
                        appendImageIfValid(imgMatch.groupValues[1], pageUrl, seenImages, blocks)
                    }
                    val text = normalizeParagraphText(stripTagsWithBreaks(blockBody))
                    if (text.isNotEmpty() && !isDuplicateOfLastParagraph(blocks, text)) {
                        val prefix = if (blockTag.equals("li", ignoreCase = true)) "• " else ""
                        blocks += BulletinBlock.Paragraph(prefix + text)
                    }
                }
            }
        }
        return blocks
    }

    private fun appendImageIfValid(
        attrsRaw: String,
        pageUrl: String,
        seenImages: MutableSet<String>,
        blocks: MutableList<BulletinBlock>,
    ) {
        val attrs = parseAttributes(attrsRaw)
        val rawSrc = attrs["src"]?.takeIf { it.isNotBlank() }
            ?: attrs["data-src"]?.takeIf { it.isNotBlank() }
            ?: return
        if (rawSrc.startsWith("data:", ignoreCase = true)) return
        val resolved = resolveUrl(rawSrc, pageUrl) ?: return
        val lower = resolved.lowercase()
        // 过滤常见极小图标/装饰图
        if (lower.endsWith(".ico") || lower.contains("spacer.gif") || lower.contains("icon_")) return
        if (seenImages.add(resolved)) {
            blocks += BulletinBlock.Image(url = resolved, alt = normalizeInlineText(attrs["alt"].orEmpty()))
        }
    }

    private fun isDuplicateOfLastParagraph(blocks: List<BulletinBlock>, text: String): Boolean {
        val last = blocks.lastOrNull() as? BulletinBlock.Paragraph ?: return false
        return last.text == text
    }

    private fun extractAttachments(scopeHtml: String, pageUrl: String): List<BulletinAttachment> {
        val attachments = mutableListOf<BulletinAttachment>()
        val seenUrls = mutableSetOf<String>()

        for (match in ANCHOR_REGEX.findAll(scopeHtml)) {
            val attrs = parseAttributes(match.groupValues[1])
            val href = attrs["href"]?.trim().orEmpty()
            if (href.isEmpty() || href.startsWith("javascript:", ignoreCase = true) || href.startsWith("#")) {
                continue
            }
            val resolved = resolveUrl(href, pageUrl) ?: continue
            val isAttachment = ATTACHMENT_EXT_REGEX.containsMatchIn(resolved) ||
                ATTACHMENT_HREF_HINT_REGEX.containsMatchIn(resolved)
            if (!isAttachment) continue
            if (!seenUrls.add(resolved)) continue

            val label = normalizeInlineText(stripTags(match.groupValues[2]))
                .ifEmpty { attrs["title"]?.let(::normalizeInlineText).orEmpty() }
                .ifEmpty { resolved.substringAfterLast('/').substringBefore('?').ifEmpty { "附件文件" } }

            val ext = ATTACHMENT_EXT_REGEX.find(resolved)?.groupValues?.get(1)?.lowercase()
                ?: ATTACHMENT_EXT_REGEX.find(label)?.groupValues?.get(1)?.lowercase()
                ?: "file"

            attachments += BulletinAttachment(
                name = label,
                url = resolved,
                extension = ext,
            )
        }

        // 正文只嵌了一个 pdf.js 预览器时（常见于「关于…的通知」类公告），
        // 页面上没有任何 <a> 指向 PDF，需要从 iframe 的 file 参数还原出真实地址。
        for (iframeMatch in IFRAME_REGEX.findAll(scopeHtml)) {
            val rawSrc = parseAttributes(iframeMatch.groupValues[1])["src"] ?: continue
            if (!PDFJS_VIEWER_REGEX.containsMatchIn(rawSrc)) continue
            val fileParam = PDFJS_FILE_PARAM_REGEX.find(rawSrc)?.groupValues?.get(1) ?: continue
            val pdfUrl = resolveUrl(fileParam, pageUrl) ?: continue
            if (!seenUrls.add(pdfUrl)) continue
            val fileName = pdfUrl.substringAfterLast('/').substringBefore('?').ifEmpty { "公告正文.pdf" }
            attachments += BulletinAttachment(
                name = fileName,
                url = pdfUrl,
                extension = "pdf",
            )
        }

        return attachments
    }

    internal fun extractArticleId(url: String): String {
        WBNEWSID_REGEX.find(url)?.groupValues?.get(1)?.let { return "wb_$it" }
        INFO_ID_REGEX.find(url)?.let { return "info_${it.groupValues[1]}_${it.groupValues[2]}" }
        return "url_${url.hashCode().toUInt().toString(16)}"
    }

    private fun parseAttributes(raw: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (match in ATTR_REGEX.findAll(raw)) {
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            map[key] = decodeEntities(value)
        }
        return map
    }

    private fun resolveUrl(href: String?, baseUrl: String): String? {
        val clean = href?.trim().orEmpty()
        if (clean.isEmpty() || clean.startsWith("javascript:", ignoreCase = true) || clean.startsWith("#")) {
            return null
        }
        if (clean.startsWith("?")) {
            val baseWithoutQuery = baseUrl.substringBefore('?').substringBefore('#')
            return "$baseWithoutQuery$clean"
        }
        return runCatching {
            val resolved = URI(baseUrl).resolve(clean)
            val scheme = resolved.scheme?.lowercase()
            if (scheme == "http" || scheme == "https") resolved.toString() else null
        }.getOrNull()
    }

    private fun stripTags(html: String): String =
        decodeEntities(TAG_REGEX.replace(html, " "))

    private fun stripTagsWithBreaks(html: String): String {
        val withBreaks = html.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
        return decodeEntities(TAG_REGEX.replace(withBreaks, " "))
    }

    private fun normalizeInlineText(text: String): String =
        WHITESPACE_REGEX.replace(text.replace('\u00A0', ' '), " ").trim()

    private fun normalizeParagraphText(text: String): String =
        text.replace('\u00A0', ' ')
            .lines()
            .map { WHITESPACE_REGEX.replace(it, " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")

    internal fun decodeEntities(input: String): String {
        if (!input.contains('&')) return input
        var out = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
            .replace("&hellip;", "…")
        out = NUMERIC_ENTITY_REGEX.replace(out) { m ->
            val code = m.groupValues[1]
            val cp = if (code.startsWith("x", ignoreCase = true)) {
                code.substring(1).toIntOrNull(16)
            } else {
                code.toIntOrNull(10)
            }
            if (cp != null && Character.isValidCodePoint(cp)) {
                String(Character.toChars(cp))
            } else {
                m.value
            }
        }
        return out
    }
}
