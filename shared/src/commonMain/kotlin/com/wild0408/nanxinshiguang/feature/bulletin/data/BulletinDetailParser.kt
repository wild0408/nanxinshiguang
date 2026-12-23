package com.wild0408.nanxinshiguang.feature.bulletin.data

/**
 * 南京信息工程大学信息公告（https://bulletin.nuist.edu.cn/）详情页纯 Kotlin HTML 解析器。
 *
 * 由 Android `BulletinParser` 的详情解析逻辑迁移到 shared commonMain，零平台 API / 三方解析库依赖：
 * - 正文结构化提取：标题 / 段落 / 列表项 / 图片 / 内嵌 iframe（pdf.js 预览器自动还原为 PDF 附件）；
 * - 附件识别（扩展名 + download.jsp 等下载链接提示）、校园网受限检测、复杂表格标记；
 * - HTML 实体解码、相对 URL 解析（`../`、`./`、`?query`、`//host` 等）与 Android 逻辑保持对齐。
 */
object BulletinDetailParser {

    private val SCRIPT_STYLE_REGEX = Regex(
        """<(script|style|noscript)\b[^>]*>[\s\S]*?</\1>""",
        RegexOption.IGNORE_CASE,
    )
    private val HTML_COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
    private val TAG_REGEX = Regex("""<[^>]+>""")
    private val BR_REGEX = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
    private val ATTR_REGEX = Regex("""([\w:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""")
    private val IMG_REGEX = Regex("""<img\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val IFRAME_REGEX = Regex("""<iframe\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val ANCHOR_REGEX = Regex("""<a\b([^>]*)>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
    private val TABLE_REGEX = Regex("""<table\b""", RegexOption.IGNORE_CASE)
    private val TITLE_TAG_REGEX = Regex("""<title\b[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
    private val H_TAG_REGEX = Regex("""<(h[1-4])\b[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
    private val FORM_NAME_REGEX = Regex(
        """<form\b[^>]*\bname\s*=\s*["']_newscontent_fromname["'][^>]*>""",
        RegexOption.IGNORE_CASE,
    )
    private val SEGMENT_REGEX = Regex(
        """<(h[1-4])\b[^>]*>([\s\S]*?)</\1>|<img\b([^>]*)>|<(p|li|tr)\b[^>]*>([\s\S]*?)</\4>""",
        RegexOption.IGNORE_CASE,
    )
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
    private val NUMERIC_ENTITY_REGEX = Regex("""&#([xX][0-9a-fA-F]+|\d+);""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val SCHEME_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9+.\-]*:""")
    private val DATE_REGEX = Regex("""\d{4}[-./年]\d{1,2}[-./月]\d{1,2}日?""")

    private val PUBLISHER_SPAN_REGEX = Regex(
        """<span\b[^>]*\bclass\s*=\s*["'][^"']*\barti_publisher\b[^"']*["'][^>]*>([\s\S]*?)</span>""",
        RegexOption.IGNORE_CASE,
    )
    private val UPDATE_SPAN_REGEX = Regex(
        """<span\b[^>]*\bclass\s*=\s*["'][^"']*\barti_update\b[^"']*["'][^>]*>([\s\S]*?)</span>""",
        RegexOption.IGNORE_CASE,
    )
    private val WJJ_SPAN_REGEX = Regex(
        """<span\b[^>]*\bclass\s*=\s*["'][^"']*\bwjj\b[^"']*["'][^>]*>([\s\S]*?)</span>""",
        RegexOption.IGNORE_CASE,
    )
    private val ORG_SPAN_REGEX = Regex(
        """<span\b[^>]*\bclass\s*=\s*["'][^"']*\bnews_org\b[^"']*["'][^>]*>([\s\S]*?)</span>""",
        RegexOption.IGNORE_CASE,
    )

    private val NAMED_ENTITIES = listOf(
        "nbsp" to " ",
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "mdash" to "—",
        "ndash" to "–",
        "ldquo" to "“",
        "rdquo" to "”",
        "lsquo" to "‘",
        "rsquo" to "’",
        "hellip" to "…",
        "middot" to "·",
        "bull" to "•",
        "ensp" to " ",
        "emsp" to " ",
        "copy" to "©",
        "reg" to "®",
        "trade" to "™",
        "times" to "×",
        "divide" to "÷",
        "plusmn" to "±",
        "deg" to "°",
    )

    /**
     * 解析公告详情页 HTML。
     *
     * @param html 原始 HTML
     * @param pageUrl 详情页最终 URL（用于解析相对链接，同时写入 [BulletinDetail.url]）
     * @param fallbackTitle 列表页已知标题（优先于正文标题）
     * @param fallbackPublisher 列表页已知发布单位
     * @param fallbackDate 列表页已知发布日期
     * @param fallbackCategory 列表页已知分类
     */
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

        val title = fallbackTitle.ifBlank { extractTitle(noScripts) }
        val publisher = fallbackPublisher.ifBlank { extractPublisher(noScripts) }
        val publishDate = fallbackDate.ifBlank { extractPublishDate(noScripts) }
        val categoryLabel = fallbackCategory.ifBlank { extractCategoryLabel(noScripts) }

        if (isCampusRestrictedText(plainAll)) {
            return BulletinDetail(
                url = pageUrl,
                title = title,
                publisher = publisher,
                publishDate = publishDate,
                categoryLabel = categoryLabel,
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
            publisher = publisher,
            publishDate = publishDate,
            categoryLabel = categoryLabel,
            blocks = blocks,
            attachments = attachments,
            isCampusRestricted = false,
            hasComplexTable = hasComplexTable,
        )
    }

    private fun extractTitle(html: String): String {
        H_TAG_REGEX.findAll(html)
            .map { normalizeInlineText(stripTags(it.groupValues[2])) }
            .firstOrNull { it.isNotBlank() }
            ?.let { return it }
        return TITLE_TAG_REGEX.find(html)?.groupValues?.get(1)
            ?.let { normalizeInlineText(stripTags(it)).substringBefore("-").trim() }
            ?.takeIf { it.isNotBlank() }
            ?: "信息公告"
    }

    private fun extractPublisher(html: String): String {
        val candidates = PUBLISHER_SPAN_REGEX.findAll(html)
            .map { normalizeInlineText(stripTags(it.groupValues[1])) }
            .toList()
        val raw = candidates.firstOrNull { it.startsWith("发布单位") }
            ?: candidates.firstOrNull { it.isNotBlank() && !it.startsWith("编辑") && !it.startsWith("浏览量") }
        if (!raw.isNullOrBlank()) {
            return raw.substringAfter("发布单位", raw)
                .trimStart('：', ':', ' ', '\u00A0')
                .trim()
        }
        return ORG_SPAN_REGEX.find(html)?.groupValues?.get(1)
            ?.let { normalizeInlineText(stripTags(it)) }
            .orEmpty()
    }

    private fun extractPublishDate(html: String): String {
        val candidates = UPDATE_SPAN_REGEX.findAll(html)
            .map { normalizeInlineText(stripTags(it.groupValues[1])) }
            .toList()
        val raw = candidates.firstOrNull { it.contains("发布时间") } ?: candidates.firstOrNull()
        if (raw.isNullOrBlank()) return ""
        val after = raw.substringAfter("发布时间", raw)
            .trimStart('：', ':', ' ', '\u00A0')
            .trim()
        return DATE_REGEX.find(after)?.value ?: after
    }

    private fun extractCategoryLabel(html: String): String =
        WJJ_SPAN_REGEX.find(html)?.groupValues?.get(1)
            ?.let { normalizeInlineText(stripTags(it)).removePrefix("[").removeSuffix("]").trim() }
            .orEmpty()

    private fun isCampusRestrictedText(text: String): Boolean {
        if (text.contains("该信息仅允许校内地址访问") || text.contains("仅允许校内地址访问")) return true
        if (text.contains("请通过 VPN", ignoreCase = true) || text.contains("请通过vpn", ignoreCase = true)) return true
        return text.length < 300 && (text.contains("统一身份认证") || text.contains("登录后访问"))
    }

    private fun extractFormOrArticleScope(html: String): String? {
        val formStart = FORM_NAME_REGEX.find(html)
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
            // 站内 pdf.js 预览器无法在共享 WebView 中正常阅读（脚本 + 画布跨域），
            // 这里还原出真实 PDF 地址，交给附件预览打开。
            if (PDFJS_VIEWER_REGEX.containsMatchIn(src)) continue
            blocks += BulletinBlock.EmbeddedPage(src)
        }

        // 按顺序扫描段落、标题、列表项、表格行及图片
        val matchedSegments = SEGMENT_REGEX.findAll(contentHtml).toList()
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
            val decodedParam = percentDecode(fileParam)
            val pdfUrl = resolveUrl(decodedParam, pageUrl) ?: continue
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

    /**
     * 解析相对/绝对链接（对齐 Android `URI(base).resolve(href)` 行为，不依赖 `java.net.URI`）。
     * 仅允许 http / https，过滤 javascript:、# 锚点与空链接。
     */
    internal fun resolveUrl(href: String?, baseUrl: String): String? {
        val clean = href?.trim().orEmpty()
        if (clean.isEmpty() || clean.startsWith("javascript:", ignoreCase = true) || clean.startsWith("#")) {
            return null
        }
        if (clean.startsWith("?")) {
            val baseWithoutQuery = baseUrl.substringBefore('?').substringBefore('#')
            return "$baseWithoutQuery$clean"
        }
        if (clean.startsWith("//")) {
            val baseScheme = baseUrl.substringBefore("://", "")
            return if (baseScheme.equals("http", ignoreCase = true) || baseScheme.equals("https", ignoreCase = true)) {
                "$baseScheme:$clean"
            } else {
                null
            }
        }
        if (SCHEME_REGEX.containsMatchIn(clean)) {
            val scheme = clean.substringBefore(':').lowercase()
            return clean.takeIf { scheme == "http" || scheme == "https" }
        }

        val base = baseUrl.substringBefore('#')
        val schemeSeparator = base.indexOf("://")
        if (schemeSeparator <= 0) return null
        val scheme = base.substring(0, schemeSeparator)
        val afterScheme = base.substring(schemeSeparator + 3)
        val slashIndex = afterScheme.indexOf('/')
        val authority = if (slashIndex >= 0) {
            afterScheme.substring(0, slashIndex)
        } else {
            afterScheme.substringBefore('?').substringBefore('#')
        }
        val basePath = if (slashIndex >= 0) afterScheme.substring(slashIndex).substringBefore('?') else ""
        if (authority.isEmpty()) return null

        val cleanPathPart = clean.substringBefore('?').substringBefore('#')
        val cleanSuffix = clean.substring(cleanPathPart.length)
        val mergedPath = if (cleanPathPart.startsWith('/')) {
            cleanPathPart
        } else {
            val dir = basePath.substringBeforeLast('/', "")
            "$dir/$cleanPathPart"
        }

        val segments = mutableListOf<String>()
        for (part in mergedPath.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> segments.removeLastOrNull()
                else -> segments.add(part)
            }
        }
        val normalizedPath = "/" + segments.joinToString("/")
        return "$scheme://$authority$normalizedPath$cleanSuffix"
    }

    private fun stripTags(html: String): String =
        decodeEntities(TAG_REGEX.replace(html, " "))

    private fun stripTagsWithBreaks(html: String): String {
        val withBreaks = BR_REGEX.replace(html, "\n")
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

    private fun percentDecode(input: String): String {
        if ('%' !in input) return input
        val out = mutableListOf<Byte>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c == '%' && i + 2 < input.length) {
                val high = input[i + 1].digitToIntOrNull(16)
                val low = input[i + 2].digitToIntOrNull(16)
                if (high != null && low != null) {
                    out.add(((high shl 4) or low).toByte())
                    i += 3
                    continue
                }
            }
            if (c.code < 0x80) {
                out.add(c.code.toByte())
            } else {
                out.addAll(c.toString().encodeToByteArray().toList())
            }
            i++
        }
        return out.toByteArray().decodeToString()
    }

    internal fun decodeEntities(input: String): String {
        if ('&' !in input) return input
        var out = input
        for ((name, value) in NAMED_ENTITIES) {
            out = out.replace("&$name;", value)
        }
        out = out.replace("&#39;", "'")
        out = NUMERIC_ENTITY_REGEX.replace(out) { match ->
            val code = match.groupValues[1]
            val codePoint = if (code.startsWith("x", ignoreCase = true)) {
                code.substring(1).toIntOrNull(16)
            } else {
                code.toIntOrNull(10)
            }
            codePoint?.let { codePointToString(it) } ?: match.value
        }
        return out
    }

    private fun codePointToString(codePoint: Int): String? {
        if (codePoint < 0 || codePoint > 0x10FFFF) return null
        if (codePoint in 0xD800..0xDFFF) return null
        if (codePoint <= 0xFFFF) return codePoint.toChar().toString()
        val value = codePoint - 0x10000
        val high = (0xD800 + (value shr 10)).toChar()
        val low = (0xDC00 + (value and 0x3FF)).toChar()
        return "$high$low"
    }
}
