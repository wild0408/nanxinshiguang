package com.wild0408.nanxinshiguang.feature.bulletin.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Xml
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipFile

/**
 * 公告附件在弹窗内的本地解析结果。
 *
 * 全部使用系统能力实现，不引入第三方解析库：
 * - PDF   -> PdfRenderer 逐页渲染成位图
 * - DOCX  -> 解压 word/document.xml，按段落与表格还原
 * - DOC   -> 读取 CFB 复合文档的 WordDocument 流与片段表，抽取纯文本
 * - XLSX  -> 解压 sharedStrings 与 worksheets，还原为单元格网格
 * - PPTX  -> 解压 slides，按页提取文字大纲
 * - ZIP   -> 直接列条目清单
 */
sealed interface AttachmentContent {
    data class PlainText(val text: String, val truncated: Boolean) : AttachmentContent

    data class ImageFile(val file: File) : AttachmentContent

    data class Pdf(
        val pages: List<ImageBitmap>,
        val totalPages: Int,
        val truncated: Boolean,
    ) : AttachmentContent

    data class Doc(
        val blocks: List<DocBlock>,
        val truncated: Boolean,
    ) : AttachmentContent

    data class Sheet(
        val sheets: List<SheetTable>,
        val truncated: Boolean,
    ) : AttachmentContent

    data class Slides(val pages: List<SlidePage>) : AttachmentContent

    data class Archive(
        val entries: List<ArchiveEntry>,
        val truncated: Boolean,
    ) : AttachmentContent

    data class Unsupported(val reason: String) : AttachmentContent

    data class Failure(val reason: String) : AttachmentContent
}

sealed interface DocBlock {
    data class Heading(val text: String, val level: Int) : DocBlock

    data class Paragraph(val text: String) : DocBlock

    data class Table(val rows: List<List<String>>) : DocBlock
}

data class SheetTable(
    val name: String,
    val rows: List<List<String>>,
)

data class SlidePage(
    val index: Int,
    val lines: List<String>,
)

data class ArchiveEntry(
    val name: String,
    val size: Long,
    val isDirectory: Boolean,
)

val ATTACHMENT_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif")

object AttachmentContentLoader {

    private const val MAX_TEXT_CHARS = 200_000
    private const val MAX_PDF_PAGES = 8
    private const val MAX_PDF_WIDTH = 900
    private const val MAX_DOC_BLOCKS = 400
    private const val MAX_DOC_TABLE_ROWS = 40
    private const val MAX_DOC_TABLE_COLS = 12
    private const val MAX_SHEET_ROWS = 80
    private const val MAX_SHEET_COLS = 10
    private const val MAX_ARCHIVE_ENTRIES = 300

    private val TEXT_EXTENSIONS = setOf(
        "txt", "csv", "json", "md", "markdown", "log", "xml", "html", "htm",
        "yaml", "yml", "ini", "conf", "cfg", "properties", "sql", "kt", "java",
        "js", "ts", "py", "c", "h", "cpp", "sh", "bat", "gradle",
    )

    /** 其余旧版二进制 Office 格式与压缩格式，只能交给系统应用。 */
    private val OTHER_LEGACY_EXTENSIONS = setOf(
        "xls", "ppt", "wps", "et", "dps", "rar", "7z",
    )

    fun load(file: File, extension: String): AttachmentContent {
        val ext = extension.lowercase(Locale.ROOT).trim().trimStart('.')
        return runCatching { loadInternal(file, ext) }
            .getOrElse { AttachmentContent.Failure(it.message ?: "无法解析该附件") }
    }

    private fun loadInternal(file: File, ext: String): AttachmentContent {
        if (!file.exists()) return AttachmentContent.Failure("附件文件不存在")
        if (file.length() <= 0L) return AttachmentContent.Failure("附件内容为空")

        return when {
            ext in ATTACHMENT_IMAGE_EXTENSIONS -> AttachmentContent.ImageFile(file)
            ext in TEXT_EXTENSIONS || (ext == "file" && looksLikeText(file)) -> readPlainText(file)
            ext == "pdf" -> readPdf(file)
            ext == "docx" -> readDocx(file)
            ext == "doc" -> readLegacyDoc(file)
            ext == "xlsx" -> readXlsx(file)
            ext == "pptx" -> readPptx(file)
            ext == "zip" -> readArchive(file)
            ext in OTHER_LEGACY_EXTENSIONS ->
                AttachmentContent.Unsupported("该格式需要系统应用打开，点下方按钮即可")

            else -> if (looksLikeText(file)) readPlainText(file)
            else AttachmentContent.Unsupported("暂不支持在应用内预览该格式，点下方按钮用系统应用打开")
        }
    }

    // ---------------------------------------------------------------- 纯文本

    private fun readPlainText(file: File): AttachmentContent {
        val raw = runCatching { file.readText() }
            .getOrElse { return AttachmentContent.Failure("文件编码无法识别") }
        if (raw.isBlank() && file.length() > 0) {
            return AttachmentContent.Failure("文件内容无法识别为文本，请用系统应用打开")
        }
        val truncated = raw.length > MAX_TEXT_CHARS
        return AttachmentContent.PlainText(
            text = if (truncated) raw.take(MAX_TEXT_CHARS) else raw,
            truncated = truncated,
        )
    }

    private fun looksLikeText(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val probe = ByteArray(1024)
            val read = input.read(probe)
            if (read <= 0) return@use false
            var control = 0
            for (i in 0 until read) {
                val b = probe[i].toInt() and 0xFF
                if (b == 0) return@use false
                if (b < 0x09 || (b in 0x0E..0x1F)) control++
            }
            control * 100 / read < 5
        }
    }.getOrDefault(false)

    // ------------------------------------------------------------------ PDF

    private fun readPdf(file: File): AttachmentContent {
        if (!hasMagic(file, "%PDF")) {
            return AttachmentContent.Failure("文件不是有效的 PDF，可能下载到了错误页面")
        }
        var descriptor: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(descriptor)
            val count = renderer.pageCount
            if (count <= 0) return AttachmentContent.Failure("该 PDF 没有可显示的页面")
            val limit = minOf(count, MAX_PDF_PAGES)
            val pages = ArrayList<ImageBitmap>(limit)
            for (index in 0 until limit) {
                val page = renderer.openPage(index)
                try {
                    val scale = if (page.width > MAX_PDF_WIDTH) {
                        MAX_PDF_WIDTH.toFloat() / page.width
                    } else {
                        1f
                    }
                    val width = (page.width * scale).toInt().coerceAtLeast(1)
                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pages += bitmap.asImageBitmap()
                } finally {
                    page.close()
                }
            }
            return AttachmentContent.Pdf(pages = pages, totalPages = count, truncated = count > limit)
        } catch (error: Throwable) {
            return AttachmentContent.Failure(
                if (error is OutOfMemoryError) "PDF 页面过大，请用系统应用打开" else "PDF 解析失败，可能已加密或已损坏",
            )
        } finally {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
        }
    }

    // ----------------------------------------------------------------- DOCX

    private fun readDocx(file: File): AttachmentContent {
        if (!hasMagic(file, "PK")) {
            return AttachmentContent.Failure("文件不是有效的 Word 文档，可能下载到了错误页面")
        }
        return openZip(file) { zip ->
            val entry = zip.getEntry("word/document.xml")
                ?: return@openZip AttachmentContent.Failure("文档结构异常，缺少正文内容")
            val blocks = zip.getInputStream(entry).use { parseDocxBody(it) }
            if (blocks.isEmpty()) {
                AttachmentContent.Failure("未能从文档中提取到文字，请用系统应用打开")
            } else {
                AttachmentContent.Doc(blocks = blocks, truncated = blocks.size >= MAX_DOC_BLOCKS)
            }
        }
    }

    private fun newParser(input: InputStream): XmlPullParser {
        val parser = Xml.newPullParser()
        runCatching { parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false) }
        parser.setInput(input, null)
        return parser
    }

    /**
     * 取标签本地名。不依赖命名空间设置：无论解析器返回 "w:t" 还是 "t"，都归一为 "t"。
     * 之前 docx 解析为空的根因就是解析器开启了命名空间处理，返回本地名而比较串带了前缀。
     */
    private fun XmlPullParser.tag(): String = name.substringAfter(':')

    /** 按本地名取属性，兼容 "w:val" 与 "val" 两种写法。 */
    private fun XmlPullParser.attr(local: String): String? {
        for (index in 0 until attributeCount) {
            if (getAttributeName(index).substringAfter(':') == local) return getAttributeValue(index)
        }
        return null
    }

    private fun parseDocxBody(input: InputStream): List<DocBlock> {
        val blocks = ArrayList<DocBlock>()
        val parser = newParser(input)

        var paragraph: StringBuilder? = null
        var paragraphStyle: String? = null
        var inDeletedRun = false
        var event = parser.eventType

        while (event != XmlPullParser.END_DOCUMENT && blocks.size < MAX_DOC_BLOCKS) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.tag()) {
                    "tbl" -> {
                        val rows = parseDocxTable(parser)
                        if (rows.isNotEmpty()) blocks += DocBlock.Table(rows)
                        // parseDocxTable 返回时已停在 tbl 的结束标签上。
                    }

                    "p" -> {
                        paragraph = StringBuilder()
                        paragraphStyle = null
                    }

                    "pStyle" -> paragraphStyle = parser.attr("val")

                    "del" -> inDeletedRun = true

                    "t" -> if (!inDeletedRun) paragraph?.append(parser.nextText())

                    "tab" -> paragraph?.append('\t')

                    "br" -> paragraph?.append('\n')

                    "cr" -> paragraph?.append('\n')
                }

                XmlPullParser.END_TAG -> when (parser.tag()) {
                    "del" -> inDeletedRun = false

                    "p" -> {
                        val text = paragraph?.toString()?.trim().orEmpty()
                        paragraph = null
                        if (text.isNotEmpty()) {
                            val level = headingLevel(paragraphStyle)
                            blocks += if (level > 0) {
                                DocBlock.Heading(normalizeSpaces(text), level)
                            } else {
                                DocBlock.Paragraph(normalizeSpaces(text))
                            }
                        }
                        paragraphStyle = null
                    }
                }
            }
            event = parser.next()
        }
        return blocks
    }

    private fun normalizeSpaces(text: String): String =
        text.replace('\u00A0', ' ').replace(Regex("""[ \t]{2,}"""), " ")

    private fun headingLevel(style: String?): Int {
        val value = style?.lowercase(Locale.ROOT) ?: return 0
        Regex("""heading\s*([1-6])""").find(value)?.let { match ->
            return match.groupValues[1].toIntOrNull() ?: 0
        }
        Regex("""^(?:标题|標題)\s*([1-6])$""").find(value)?.let { match ->
            return match.groupValues[1].toIntOrNull() ?: 0
        }
        return 0
    }

    /** 解析表格，返回时解析器停在表格的结束标签上。 */
    private fun parseDocxTable(parser: XmlPullParser): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row: MutableList<String>? = null
        var cell: StringBuilder? = null

        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.tag()) {
                    "tr" -> if (rows.size < MAX_DOC_TABLE_ROWS) row = ArrayList()
                    "tc" -> cell = StringBuilder()
                    "t" -> cell?.append(parser.nextText())
                    "tab" -> cell?.append(' ')
                    "br", "cr" -> cell?.append('\n')
                }

                XmlPullParser.END_TAG -> when (parser.tag()) {
                    "tc" -> {
                        val target = row
                        if (target != null && target.size < MAX_DOC_TABLE_COLS) {
                            target += normalizeSpaces(cell?.toString()?.trim().orEmpty())
                        }
                        cell = null
                    }

                    "tr" -> {
                        row?.let { if (it.isNotEmpty()) rows += it }
                        row = null
                    }

                    "tbl" -> return rows
                }
            }
            event = parser.next()
        }
        return rows
    }

    // ------------------------------------------------------------- DOC 旧格式

    private fun readLegacyDoc(file: File): AttachmentContent {
        val blocks = LegacyDocParser.extractBlocks(file)
            ?: return AttachmentContent.Failure("无法读取该 .doc 文档，请用系统应用打开")
        if (blocks.isEmpty()) {
            return AttachmentContent.Failure("文档中没有可提取的文字，请用系统应用打开")
        }
        var truncated = blocks.size > MAX_DOC_BLOCKS
        val limited = blocks.take(MAX_DOC_BLOCKS).map { block ->
            when (block) {
                is LegacyBlock.Paragraph -> {
                    if (block.text.length > MAX_TEXT_CHARS) truncated = true
                    DocBlock.Paragraph(block.text.take(MAX_TEXT_CHARS))
                }

                is LegacyBlock.Table -> {
                    val rows = block.rows.take(MAX_DOC_TABLE_ROWS).map { row ->
                        row.take(MAX_DOC_TABLE_COLS)
                    }
                    if (rows.size < block.rows.size) truncated = true
                    DocBlock.Table(rows)
                }
            }
        }
        return AttachmentContent.Doc(blocks = limited, truncated = truncated)
    }

    // ----------------------------------------------------------------- XLSX

    private fun readXlsx(file: File): AttachmentContent {
        if (!hasMagic(file, "PK")) {
            return AttachmentContent.Failure("文件不是有效的 Excel 文档，可能下载到了错误页面")
        }
        return openZip(file) { zip ->
            val shared = parseSharedStrings(zip)
            val names = parseSheetNames(zip)
            val sheets = ArrayList<SheetTable>()
            var truncated = false

            for ((index, name) in names.withIndex()) {
                val entry = zip.getEntry("xl/worksheets/sheet${index + 1}.xml") ?: continue
                val parsed = zip.getInputStream(entry).use { parseSheet(it, shared) }
                if (parsed.truncated) truncated = true
                if (parsed.rows.isNotEmpty()) {
                    sheets += SheetTable(name = name.ifBlank { "工作表 ${index + 1}" }, rows = parsed.rows)
                }
                if (sheets.size >= 4) {
                    truncated = true
                    break
                }
            }

            if (sheets.isEmpty()) AttachmentContent.Failure("表格中没有可显示的内容")
            else AttachmentContent.Sheet(sheets = sheets, truncated = truncated)
        }
    }

    private fun parseSharedStrings(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()
        val result = ArrayList<String>()
        runCatching {
            zip.getInputStream(entry).use { input ->
                val parser = newParser(input)
                var builder: StringBuilder? = null
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> when (parser.tag()) {
                            "si" -> builder = StringBuilder()
                            "t" -> builder?.append(parser.nextText())
                        }

                        XmlPullParser.END_TAG -> if (parser.tag() == "si") {
                            result += builder?.toString().orEmpty()
                            builder = null
                        }
                    }
                    event = parser.next()
                }
            }
        }
        return result
    }

    private fun parseSheetNames(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/workbook.xml") ?: return emptyList()
        val names = ArrayList<String>()
        runCatching {
            zip.getInputStream(entry).use { input ->
                val parser = newParser(input)
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.tag() == "sheet") {
                        names += parser.attr("name").orEmpty()
                    }
                    event = parser.next()
                }
            }
        }
        return names
    }

    private class ParsedSheet(val rows: List<List<String>>, val truncated: Boolean)

    private fun parseSheet(input: InputStream, shared: List<String>): ParsedSheet {
        val rows = ArrayList<List<String>>()
        var truncated = false
        var currentRow: MutableList<String>? = null
        var currentCellColumn = 0
        var currentCellIsShared = false
        var cellBuilder: StringBuilder? = null
        var inlineString = false

        val parser = newParser(input)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.tag()) {
                    "row" -> {
                        if (rows.size >= MAX_SHEET_ROWS) {
                            truncated = true
                            return ParsedSheet(rows, truncated)
                        }
                        currentRow = ArrayList()
                    }

                    "c" -> {
                        currentCellColumn = columnIndex(parser.attr("r"))
                        currentCellIsShared = parser.attr("t") == "s"
                        inlineString = parser.attr("t") == "inlineStr"
                        cellBuilder = StringBuilder()
                    }

                    "v" -> cellBuilder?.append(parser.nextText())

                    "t" -> if (inlineString) cellBuilder?.append(parser.nextText())
                }

                XmlPullParser.END_TAG -> when (parser.tag()) {
                    "c" -> {
                        val row = currentRow
                        val raw = cellBuilder?.toString().orEmpty().trim()
                        if (row != null && raw.isNotEmpty() && row.size < MAX_SHEET_COLS) {
                            val text = if (currentCellIsShared) {
                                raw.toIntOrNull()?.let { shared.getOrNull(it) }.orEmpty()
                            } else {
                                raw
                            }
                            while (row.size < currentCellColumn && row.size < MAX_SHEET_COLS) {
                                row += ""
                            }
                            if (row.size < MAX_SHEET_COLS) row += text
                        }
                        cellBuilder = null
                        inlineString = false
                    }

                    "row" -> {
                        currentRow?.let { if (it.isNotEmpty()) rows += it }
                        currentRow = null
                    }
                }
            }
            event = parser.next()
        }
        return ParsedSheet(rows, truncated)
    }

    /** A1 或 BC12 转 0 基列号。 */
    private fun columnIndex(reference: String?): Int {
        if (reference.isNullOrEmpty()) return 0
        var value = 0
        for (char in reference) {
            if (char.isLetter()) {
                value = value * 26 + (char.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return (value - 1).coerceAtLeast(0)
    }

    // ----------------------------------------------------------------- PPTX

    private fun readPptx(file: File): AttachmentContent {
        if (!hasMagic(file, "PK")) {
            return AttachmentContent.Failure("文件不是有效的演示文稿，可能下载到了错误页面")
        }
        return openZip(file) { zip ->
            val slideEntries = zip.entries().toList()
                .filter { Regex("""ppt/slides/slide\d+\.xml""").matches(it.name) }
                .sortedBy { it.name.filter(Char::isDigit).toIntOrNull() ?: 0 }
                .take(40)

            if (slideEntries.isEmpty()) {
                AttachmentContent.Failure("演示文稿中没有可显示的内容")
            } else {
                val pages = slideEntries.mapIndexed { index, entry ->
                    val lines = zip.getInputStream(entry).use { parseSlideText(it) }
                    SlidePage(index = index + 1, lines = lines)
                }.filter { it.lines.isNotEmpty() }

                if (pages.isEmpty()) {
                    AttachmentContent.Failure("演示文稿中没有文字内容，请用系统应用打开")
                } else {
                    AttachmentContent.Slides(pages = pages)
                }
            }
        }
    }

    private fun parseSlideText(input: InputStream): List<String> {
        val lines = ArrayList<String>()
        var builder: StringBuilder? = null
        val parser = newParser(input)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.tag()) {
                    "p" -> builder = StringBuilder()
                    "t" -> builder?.append(parser.nextText())
                }

                XmlPullParser.END_TAG -> if (parser.tag() == "p") {
                    val text = builder?.toString()?.trim().orEmpty()
                    if (text.isNotEmpty()) lines += text
                    builder = null
                }
            }
            event = parser.next()
        }
        return lines
    }

    // ------------------------------------------------------------------ ZIP

    private fun readArchive(file: File): AttachmentContent {
        if (!hasMagic(file, "PK")) {
            return AttachmentContent.Failure("文件不是有效的压缩包，可能下载到了错误页面")
        }
        return openZip(file) { zip ->
            val all = zip.entries().toList()
            val entries = all.take(MAX_ARCHIVE_ENTRIES).map { entry ->
                ArchiveEntry(
                    name = entry.name,
                    size = entry.size.coerceAtLeast(0L),
                    isDirectory = entry.isDirectory,
                )
            }
            AttachmentContent.Archive(entries = entries, truncated = all.size > MAX_ARCHIVE_ENTRIES)
        }
    }

    // ---------------------------------------------------------------- 工具

    private inline fun openZip(file: File, block: (ZipFile) -> AttachmentContent): AttachmentContent {
        var zip: ZipFile? = null
        return try {
            zip = ZipFile(file)
            block(zip)
        } catch (error: Throwable) {
            AttachmentContent.Failure(
                if (error is OutOfMemoryError) "文件过大，请用系统应用打开" else "文件已损坏或不是标准 Office 文档",
            )
        } finally {
            runCatching { zip?.close() }
        }
    }

    private fun hasMagic(file: File, magic: String): Boolean = runCatching {
        val bytes = ByteArray(magic.length)
        file.inputStream().use { input ->
            if (input.read(bytes) < magic.length) return@use false
        }
        String(bytes, Charsets.US_ASCII) == magic
    }.getOrDefault(false)
}
