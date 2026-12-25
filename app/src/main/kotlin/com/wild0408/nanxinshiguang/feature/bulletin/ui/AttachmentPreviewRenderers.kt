package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle

/** 附件内容主体渲染：按解析结果类型分派。 */
@Composable
fun AttachmentContentView(
    content: AttachmentContent,
    onOpenExternal: () -> Unit,
) {
    when (content) {
        is AttachmentContent.PlainText -> PlainTextContent(content)
        is AttachmentContent.ImageFile -> ImageFileContent(content)
        is AttachmentContent.Pdf -> PdfContent(content)
        is AttachmentContent.Doc -> DocContent(content)
        is AttachmentContent.Sheet -> SheetContent(content)
        is AttachmentContent.Slides -> SlidesContent(content)
        is AttachmentContent.Archive -> ArchiveContent(content)
        is AttachmentContent.Unsupported -> HintCard(content.reason, onOpenExternal)
        is AttachmentContent.Failure -> HintCard(content.reason, onOpenExternal)
    }
}

@Composable
private fun TruncatedHint(text: String) {
    Spacer(Modifier.height(4.dp))
    NexioText(
        text = text,
        fontSize = 11.sp,
        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun PlainTextContent(content: AttachmentContent.PlainText) {
    SelectionContainer {
        NexioText(
            text = content.text,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (content.truncated) TruncatedHint("内容较长，仅显示前面部分，可在系统应用中查看完整文件")
}

@Composable
private fun ImageFileContent(content: AttachmentContent.ImageFile) {
    AsyncImage(
        model = content.file,
        contentDescription = "附件图片",
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 200.dp, max = 720.dp)
            .clip(ContinuousRoundedRectangle(10.dp)),
    )
}

@Composable
private fun PdfContent(content: AttachmentContent.Pdf) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        content.pages.forEachIndexed { index, page ->
            PdfPageImage(page = page, index = index)
        }
        if (content.truncated) {
            TruncatedHint("共 ${content.totalPages} 页，已渲染前 ${content.pages.size} 页，可在系统应用中查看完整文件")
        }
    }
}

@Composable
private fun PdfPageImage(page: ImageBitmap, index: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Image(
            bitmap = page,
            contentDescription = "第 ${index + 1} 页",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .clip(ContinuousRoundedRectangle(10.dp))
                .background(NexioTheme.colorScheme.secondaryContainer),
        )
        Spacer(Modifier.height(4.dp))
        NexioText(
            text = "第 ${index + 1} 页",
            fontSize = 11.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun DocContent(content: AttachmentContent.Doc) {
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            content.blocks.forEach { block ->
                when (block) {
                    is DocBlock.Heading -> NexioText(
                        text = block.text,
                        fontSize = if (block.level <= 2) 16.sp else 15.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )

                    is DocBlock.Paragraph -> NexioText(
                        text = block.text,
                        fontSize = 14.sp,
                        lineHeight = 23.sp,
                        color = NexioTheme.colorScheme.onSurface,
                    )

                    is DocBlock.Table -> TableGrid(rows = block.rows)
                }
            }
        }
    }
    if (content.truncated) TruncatedHint("文档较长，仅显示前面部分，可在系统应用中查看完整文件")
}

@Composable
private fun SheetContent(content: AttachmentContent.Sheet) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        content.sheets.forEach { sheet ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                NexioText(
                    text = sheet.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                TableGrid(rows = sheet.rows, firstRowAsHeader = true)
            }
        }
    }
    if (content.truncated) TruncatedHint("表格较大，仅显示前面部分，可在系统应用中查看完整文件")
}

@Composable
private fun TableGrid(
    rows: List<List<String>>,
    firstRowAsHeader: Boolean = false,
) {
    if (rows.isEmpty()) {
        NexioText(
            text = "（空表格）",
            fontSize = 12.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        return
    }
    val horizontal = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(horizontal)
            .clip(ContinuousRoundedRectangle(8.dp)),
    ) {
        rows.forEachIndexed { rowIndex, row ->
            val isHeader = firstRowAsHeader && rowIndex == 0
            Row {
                row.forEach { cell ->
                    Box(
                        modifier = Modifier
                            .width(124.dp)
                            .background(
                                if (isHeader) NexioTheme.colorScheme.secondaryContainer
                                else NexioTheme.colorScheme.surface,
                            )
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                    ) {
                        NexioText(
                            text = cell,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)),
            )
        }
    }
}

@Composable
private fun SlidesContent(content: AttachmentContent.Slides) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        content.pages.forEach { page ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NexioText(
                        text = "第 ${page.index} 页",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.primary,
                    )
                    page.lines.forEachIndexed { lineIndex, line ->
                        NexioText(
                            text = line,
                            fontSize = if (lineIndex == 0 && page.lines.size > 1) 14.sp else 13.sp,
                            lineHeight = 20.sp,
                            fontWeight = if (lineIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveContent(content: AttachmentContent.Archive) {
    val files = content.entries.filterNot { it.isDirectory }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = "压缩包内 ${files.size} 个文件",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurface,
            )
            files.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = entry.name,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    NexioText(
                        text = formatSize(entry.size),
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
    if (content.truncated) TruncatedHint("压缩包条目过多，仅列出前面部分")
}

@Composable
private fun HintCard(reason: String, onOpenExternal: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = reason,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = "用系统应用打开",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(ContinuousRoundedRectangle(10.dp))
                    .background(NexioTheme.colorScheme.secondaryContainer)
                    .clickable(onClick = onOpenExternal)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0L -> "-"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}
