package com.wild0408.nanxinshiguang.feature.bulletin.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 公告正文只内嵌一个站内 pdf.js 预览器的情况。
 * 页面结构取自 https://bulletin.nuist.edu.cn/content.jsp?...&wbnewsid=58485
 */
class PdfJsEmbeddedBulletinTest {

    private val pageUrl =
        "https://bulletin.nuist.edu.cn/content.jsp?urltype=news.NewsContentUrl&wbtreeid=1006&wbnewsid=58485"

    private val html = """
        <html><head><title>关于开展2026年保密自查自评工作的通知-信息公告</title></head>
        <body>
        <form name="_newscontent_fromname">
          <div class="contents_view_wrap">
            <div class="ViewInner" id='vsb_content_100'>
              <div class="v_news_content">
                <p class="vsbcontent_start"><iframe width="800" height="900" src="/system/resource/pdfjs/viewer.html?file=/__local/6/25/6D/33CB90CC7E9CE9D312829669279_6FCC5A9D_38328.pdf"></iframe></p>
              </div>
            </div>
          </div>
        </form>
        </body></html>
    """.trimIndent()

    @Test
    fun pdfJsIframeIsRestoredAsPdfAttachment() {
        val detail = BulletinParser.parseDetailPage(
            html = html,
            pageUrl = pageUrl,
            fallbackTitle = "关于开展2026年保密自查自评工作的通知",
        )

        assertEquals(1, detail.attachments.size)
        val attachment = detail.attachments.first()
        assertEquals("pdf", attachment.extension)
        assertTrue(
            "应还原为真实 PDF 地址，实际为 ${attachment.url}",
            attachment.url.endsWith("/__local/6/25/6D/33CB90CC7E9CE9D312829669279_6FCC5A9D_38328.pdf"),
        )
        assertTrue(attachment.url.startsWith("https://bulletin.nuist.edu.cn/"))
        assertEquals("33CB90CC7E9CE9D312829669279_6FCC5A9D_38328.pdf", attachment.name)
    }

    @Test
    fun pdfJsViewerIsNotEmittedAsEmbeddedPage() {
        val detail = BulletinParser.parseDetailPage(
            html = html,
            pageUrl = pageUrl,
            fallbackTitle = "关于开展2026年保密自查自评工作的通知",
        )

        val hasEmbedded = detail.blocks.any { it is BulletinBlock.EmbeddedPage }
        assertFalse("pdf.js 预览器不应再作为内嵌网页交给 WebView", hasEmbedded)
    }

    @Test
    fun emptyBodyStillGivesReadableHint() {
        val detail = BulletinParser.parseDetailPage(
            html = html,
            pageUrl = pageUrl,
            fallbackTitle = "关于开展2026年保密自查自评工作的通知",
        )

        val paragraphs = detail.blocks.filterIsInstance<BulletinBlock.Paragraph>()
        assertTrue("正文仅内嵌 PDF 时应给出提示文案", paragraphs.isNotEmpty())
        assertTrue(paragraphs.joinToString { it.text }.contains("PDF"))
    }
}
