package com.wild0408.nanxinshiguang.feature.bulletin.ui

import java.io.File
import java.nio.charset.Charset

/** 从旧版二进制 Word 文档抽取出的内容块。 */
internal sealed interface LegacyBlock {
    data class Paragraph(val text: String) : LegacyBlock

    data class Table(val rows: List<List<String>>) : LegacyBlock
}

/**
 * Word 97-2003 (.doc) 二进制文档解析。
 *
 * 流程：CFB 复合文档 -> WordDocument 流 -> FIB 头 -> CLX 片段表 -> 按片段解码字符 -> 结构化。
 *
 * 表格识别依据二进制格式约定：
 * - 单元格结束标记 = U+0007
 * - 行结束标记 = U+0007（紧跟在最后一个单元格结束标记之后，因此整段以两个 U+0007 收尾）
 * 因此逐段落统计结尾 U+0007 的数量即可还原出单元格与行，而不是把它们当垃圾字符丢掉。
 */
internal object LegacyDocParser {

    private const val MAX_CHARS = 400_000
    private const val MAX_ROWS = 200
    private const val MAX_COLS = 20

    fun extractBlocks(file: File): List<LegacyBlock>? = runCatching {
        val data = file.readBytes()
        if (data.size < 512) return@runCatching null
        if (readU32(data, 0) != 0xE011CFD0.toInt() || readU32(data, 4) != 0xE11AB1A1.toInt()) {
            return@runCatching null
        }
        val cfb = CfbReader(data)
        val word = cfb.readStream("WordDocument") ?: return@runCatching null
        if (word.size < 0x0200) return@runCatching null
        if (readU16(word, 0) != 0xA5EC) return@runCatching null

        val flags = readU16(word, 0x0A)
        val useOneTable = (flags and 0x0200) != 0
        val table = cfb.readStream(if (useOneTable) "1Table" else "0Table")
            ?: cfb.readStream(if (useOneTable) "0Table" else "1Table")
            ?: return@runCatching null

        val fcClx = readU32(word, 0x01A2)
        val lcbClx = readU32(word, 0x01A6)
        if (fcClx < 0 || lcbClx <= 0) return@runCatching null
        if (fcClx.toLong() + lcbClx.toLong() > table.size) return@runCatching null

        val raw = readPieceTable(table, word, fcClx, lcbClx) ?: return@runCatching null
        toBlocks(raw).takeIf { it.isNotEmpty() }
    }.getOrNull()

    // ------------------------------------------------------------ 结构化

    private const val CELL_MARK = 0x07
    private const val PARA_MARK = 0x0D
    private const val LINE_MARK = 0x0B
    private const val PAGE_MARK = 0x0C

    /**
     * 按字符流还原结构，不能先按换行切分：
     * 单元格内部同样会出现段落标记（如「□医疗机器人\r□恶性肿瘤」），
     * 提前切分会把一行切成多段，导致单元格数量与表格结构对不上。
     *
     * 依据 Word 二进制约定：
     * - 单个 0x07 结束一个单元格
     * - 连续两个 0x07 结束一行
     * - 行内的 0x0D / 0x0B 只是单元格内的软换行
     */
    private fun toBlocks(raw: String): List<LegacyBlock> {
        val text = stripFieldInstructions(raw)
        val blocks = ArrayList<LegacyBlock>()
        val row = ArrayList<String>()
        var cellBuf = StringBuilder()

        fun flushRow() {
            if (row.isNotEmpty() && row.any { it.isNotBlank() }) {
                blocks += LegacyBlock.Table(listOf(row.toList()))
            }
            row.clear()
        }

        fun flushParagraph() {
            val body = cleanParagraph(cellBuf.toString())
            cellBuf = StringBuilder()
            if (body.isNotEmpty()) blocks += LegacyBlock.Paragraph(body)
        }

        var index = 0
        while (index < text.length) {
            val char = text[index]
            when (char.code) {
                CELL_MARK -> {
                    var run = 0
                    while (index < text.length && text[index].code == CELL_MARK) {
                        run++
                        index++
                    }
                    if (row.size < MAX_COLS) {
                        row += cleanCell(cellBuf.toString())
                    }
                    cellBuf = StringBuilder()
                    if (run >= 2) {
                        flushRow()
                        // 三个及以上连续标记表示行结束后又出现空单元格。
                        repeat((run - 2).coerceAtMost(MAX_COLS)) {
                            if (row.size < MAX_COLS) row += ""
                        }
                    }
                }

                PARA_MARK, LINE_MARK, PAGE_MARK -> {
                    if (row.isEmpty()) {
                        flushParagraph()
                    } else {
                        if (cellBuf.isNotEmpty()) cellBuf.append('\n')
                    }
                    index++
                }

                else -> {
                    if (char.code < 0x20) {
                        index++
                        continue
                    }
                    cellBuf.append(char)
                    index++
                }
            }
        }

        if (row.isEmpty()) flushParagraph() else flushRow()
        return mergeAdjacentRows(blocks.filterNot { it.isPageNumber() })
    }

    /** 正文流里的页码标记，如「— 2 —」，不作为内容展示。 */
    private fun LegacyBlock.isPageNumber(): Boolean {
        if (this !is LegacyBlock.Paragraph) return false
        return Regex("""^[—–\-]{1,2}\s*\d{1,3}\s*[—–\-]{1,2}$""").matches(text.trim())
    }

    /** 单元格文本：保留内部换行，折叠多余空格。 */
    private fun cleanCell(raw: String): String = raw
        .replace('\t', ' ')
        .replace('\u00A0', ' ')
        .replace('\u3000', ' ')
        .lineSequence()
        .map { it.replace(Regex(""" {2,}"""), " ").trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
        .trim()

    private fun cleanParagraph(raw: String): String = cleanCell(raw)

    /**
     * 每行在双 0x07 处独立成块，这里把紧邻的表格块合并成一张表。
     */
    private fun mergeAdjacentRows(blocks: List<LegacyBlock>): List<LegacyBlock> {
        val merged = ArrayList<LegacyBlock>()
        var pendingRows: MutableList<List<String>>? = null

        fun flushTable() {
            val rows = pendingRows ?: return
            pendingRows = null
            merged += LegacyBlock.Table(rows.toList())
        }

        for (block in blocks) {
            when (block) {
                is LegacyBlock.Table -> {
                    val rows = pendingRows ?: ArrayList<List<String>>().also { pendingRows = it }
                    if (rows.size < MAX_ROWS) rows += block.rows
                }

                is LegacyBlock.Paragraph -> {
                    flushTable()
                    merged += block
                }
            }
        }
        flushTable()
        return merged
    }

    /** 丢弃域代码指令部分（0x13..0x14），保留域结果（0x14..0x15）。 */
    private fun stripFieldInstructions(raw: String): String {
        val builder = StringBuilder(raw.length)
        var inInstruction = false
        for (char in raw) {
            when (char) {
                '\u0013' -> inInstruction = true
                '\u0014' -> inInstruction = false
                '\u0015' -> inInstruction = false
                else -> if (!inInstruction) builder.append(char)
            }
        }
        return builder.toString()
    }

    // ------------------------------------------------------------ 片段表

    private fun readPieceTable(
        table: ByteArray,
        word: ByteArray,
        fcClx: Int,
        lcbClx: Int,
    ): String? {
        var position = fcClx
        val end = fcClx + lcbClx
        var guard = 0

        while (position < end && guard++ < 4096) {
            when (table[position].toInt() and 0xFF) {
                0x01 -> {
                    if (position + 3 > end) return null
                    val size = readU16(table, position + 1)
                    position += 3 + size
                }

                0x02 -> {
                    if (position + 5 > end) return null
                    val plcLength = readU32(table, position + 1)
                    if (plcLength < 4) return null
                    val pieceCount = (plcLength - 4) / 12
                    if (pieceCount <= 0) return null
                    val plcStart = position + 5

                    val bounds = IntArray(pieceCount + 1)
                    for (index in 0..pieceCount) {
                        val offset = plcStart + index * 4
                        if (offset + 4 > table.size) return null
                        bounds[index] = readU32(table, offset)
                    }
                    val pcdStart = plcStart + (pieceCount + 1) * 4
                    val builder = StringBuilder()
                    val western = Charset.forName("windows-1252")

                    for (index in 0 until pieceCount) {
                        val pcd = pcdStart + index * 8
                        if (pcd + 8 > table.size) break
                        val count = bounds[index + 1] - bounds[index]
                        if (count <= 0) continue
                        val fcRaw = readU32(table, pcd + 2)
                        val compressed = (fcRaw and 0x40000000) != 0
                        if (compressed) {
                            val fc = (fcRaw and 0x3FFFFFFF) / 2
                            if (fc < 0 || fc >= word.size) continue
                            val available = minOf(count, word.size - fc)
                            builder.append(String(word, fc, available, western))
                        } else {
                            val fc = fcRaw and 0x3FFFFFFF
                            if (fc < 0 || fc >= word.size) continue
                            val available = minOf(count, (word.size - fc) / 2)
                            if (available <= 0) continue
                            builder.append(String(word, fc, available * 2, Charsets.UTF_16LE))
                        }
                        if (builder.length > MAX_CHARS) break
                    }
                    return if (builder.length > MAX_CHARS) builder.substring(0, MAX_CHARS) else builder.toString()
                }

                else -> return null
            }
        }
        return null
    }

    private fun readU16(data: ByteArray, offset: Int): Int {
        if (offset + 2 > data.size) return 0
        return (data[offset].toInt() and 0xFF) or ((data[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun readU32(data: ByteArray, offset: Int): Int {
        if (offset + 4 > data.size) return 0
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)
    }

    /** 最小可用的 CFB（复合文档）读取器，只支持读取命名流。 */
    private class CfbReader(private val data: ByteArray) {

        private class Entry(val name: String, val type: Int, val startSector: Int, val size: Long)

        private val sectorSize: Int
        private val miniSectorSize: Int
        private val miniStreamCutoff: Int
        private val fat: IntArray
        private val miniFat: IntArray
        private val miniStream: ByteArray
        private val entries: List<Entry>

        init {
            sectorSize = 1 shl readU16(data, 30)
            miniSectorSize = 1 shl readU16(data, 32)
            miniStreamCutoff = readU32(data, 56)
            val fatSectorCount = readU32(data, 44)
            val firstDirSector = readU32(data, 48)
            val firstMiniFatSector = readU32(data, 60)
            val miniFatSectorCount = readU32(data, 64)
            val firstDifatSector = readU32(data, 68)
            val difatSectorCount = readU32(data, 72)

            val fatSectors = ArrayList<Int>()
            for (index in 0 until 109) {
                val sector = readU32(data, 76 + index * 4)
                if (sector >= 0 && sector < fatSectorCount + sectorCount()) fatSectors += sector
            }
            var difatSector = firstDifatSector
            var difatGuard = 0
            val perSector = sectorSize / 4
            while (difatSector >= 0 && difatGuard++ <= difatSectorCount && perSector > 1) {
                val base = (difatSector + 1) * sectorSize
                if (base + sectorSize > data.size) break
                for (index in 0 until perSector - 1) {
                    val sector = readU32(data, base + index * 4)
                    if (sector >= 0 && sector < sectorCount()) fatSectors += sector
                }
                difatSector = readU32(data, base + (perSector - 1) * 4)
            }

            if (fatSectors.isEmpty()) error("missing FAT")
            val fatValues = IntArray(fatSectors.size * perSector)
            var fatCursor = 0
            for (sector in fatSectors) {
                val base = (sector + 1) * sectorSize
                if (base + sectorSize > data.size) break
                for (index in 0 until perSector) {
                    fatValues[fatCursor++] = readU32(data, base + index * 4)
                }
            }
            fat = fatValues.copyOf(fatCursor)

            miniFat = if (firstMiniFatSector >= 0 && miniFatSectorCount > 0) {
                val chain = readChain(firstMiniFatSector, miniFatSectorCount * sectorSize, false)
                val values = IntArray(chain.size / 4)
                for (index in values.indices) values[index] = readU32(chain, index * 4)
                values
            } else {
                IntArray(0)
            }

            val dirBytes = readChain(firstDirSector, Int.MAX_VALUE, false)
            val parsed = ArrayList<Entry>()
            var cursor = 0
            while (cursor + 128 <= dirBytes.size) {
                val nameLength = readU16(dirBytes, cursor + 64)
                val type = dirBytes[cursor + 66].toInt() and 0xFF
                val start = readU32(dirBytes, cursor + 116)
                val sizeLow = readU32(dirBytes, cursor + 120)
                val sizeHigh = readU32(dirBytes, cursor + 124)
                val size = (sizeHigh.toLong() shl 32) or (sizeLow.toLong() and 0xFFFFFFFFL)
                val name = if (nameLength in 2..64) {
                    String(dirBytes, cursor, nameLength - 2, Charsets.UTF_16LE)
                } else {
                    ""
                }
                parsed += Entry(name, type, start, size)
                cursor += 128
            }
            entries = parsed

            val root = entries.firstOrNull { it.type == 5 }
            miniStream = if (root != null && root.size > 0) {
                readChain(root.startSector, root.size.coerceAtMost(32L * 1024 * 1024).toInt(), false)
            } else {
                ByteArray(0)
            }
        }

        fun readStream(name: String): ByteArray? {
            val entry = entries.firstOrNull { it.type == 2 && it.name == name } ?: return null
            val size = entry.size
            if (size <= 0L || size > 64L * 1024 * 1024) return null
            val target = size.toInt()
            return if (target < miniStreamCutoff && miniStream.isNotEmpty()) {
                readChain(entry.startSector, target, true)
            } else {
                readChain(entry.startSector, target, false)
            }
        }

        private fun readChain(startSector: Int, size: Int, mini: Boolean): ByteArray {
            if (startSector < 0) return ByteArray(0)
            val unit = if (mini) miniSectorSize else sectorSize
            val table = if (mini) miniFat else fat
            val source = if (mini) miniStream else data
            val capacity = if (size == Int.MAX_VALUE) source.size else size
            val out = ByteArray(capacity)
            var written = 0
            var sector = startSector
            var guard = 0
            while (sector >= 0 && written < capacity && guard++ < 1_000_000) {
                val offset = if (mini) sector * miniSectorSize else (sector + 1) * sectorSize
                if (offset < 0 || offset >= source.size) break
                val available = minOf(unit, capacity - written, source.size - offset)
                if (available <= 0) break
                System.arraycopy(source, offset, out, written, available)
                written += available
                sector = if (sector < table.size) table[sector] else -1
            }
            return if (written == capacity) out else out.copyOf(written)
        }

        private fun sectorCount(): Int = data.size / sectorSize
    }
}
