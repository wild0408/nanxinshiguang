package com.wild0408.nanxinshiguang.feature.bulletin.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BulletinDetailParserTest {

    @Test
    fun parsesDetailBlocksAttachmentsAndComplexTable() {
        val html = """
            <html><body>
            <form name="_newscontent_fromname">
              <div id="vsb_content" class="v_news_content">
                <h2>一、考试时间安排</h2>
                <p>请各位同学提前 15 分钟到达考场。</p>
                <p><img src="/__local/A/B/schedule.png" alt="考场示意图" /></p>
                <table><tr><td>科目</td><td>时间</td></tr></table>
              </div>
              <div class="attachments">
                <a href="/system/_content/download.jsp?urltype=news.DownloadAttachUrl&amp;owner=1">2026期末考场安排表.xlsx</a>
                <a href="/files/notice.pdf">考场纪律要求.pdf</a>
              </div>
            </form>
            </body></html>
        """.trimIndent()

        val detail = BulletinDetailParser.parseDetailPage(
            html = html,
            pageUrl = "https://bulletin.nuist.edu.cn/info/1021/45678.htm",
            fallbackTitle = "期末考试通知",
            fallbackPublisher = "教务处",
            fallbackDate = "2026-11-29",
            fallbackCategory = "教学考试",
        )

        assertFalse(detail.isCampusRestricted)
        assertTrue(detail.hasComplexTable)
        assertEquals("期末考试通知", detail.title)
        assertEquals("教务处", detail.publisher)
        assertEquals("2026-11-29", detail.publishDate)
        assertEquals("教学考试", detail.categoryLabel)
        assertTrue(detail.blocks.any { it is BulletinBlock.Heading && it.text.contains("考试时间安排") })
        assertTrue(detail.blocks.any { it is BulletinBlock.Paragraph && it.text.contains("提前 15 分钟") })
        assertTrue(detail.blocks.any {
            it is BulletinBlock.Image && it.url == "https://bulletin.nuist.edu.cn/__local/A/B/schedule.png"
        })
        assertTrue(detail.blocks.any { it is BulletinBlock.Paragraph && it.text.contains("科目") && it.text.contains("时间") })
        assertEquals(2, detail.attachments.size)
        assertEquals("xlsx", detail.attachments[0].extension)
        assertEquals("pdf", detail.attachments[1].extension)
        assertEquals(
            "https://bulletin.nuist.edu.cn/system/_content/download.jsp?urltype=news.DownloadAttachUrl&owner=1",
            detail.attachments[0].url,
        )
    }

    @Test
    fun parsesMetadataAndAttachmentsFromRealDetailMarkup() {
        val html = """
            <html><head><title>关于征集候选成果的通知-信息公告</title></head>
            <body>
            <form name="_newscontent_fromname">
              <div class="article">
                <h1 class="arti_title">关于征集2026年度候选成果的通知</h1>
                <h3 class="arti_title"></h3>
                <p class="arti_metas"><span class="arti_publisher">发布单位：科学技术处
                    </span><span class="arti_publisher">编辑：汪颖</span><span class="arti_update">发布时间：2026-12-23</span></p>
                <div id='vsb_content_1023' class="wp_articlecontent"><div class="v_news_content">
                  <p class="vsbcontent_start">各有关单位：</p>
                  <p>联系人：许丽娜&nbsp; 汪颖</p>
                  <p><img src="../images/a.png" alt="示意图" /></p>
                </div></div>
                <p><UL style="list-style-type:none;">
                  <li>附件【<a href="/system/_content/download.jsp?urltype=news.DownloadAttachUrl&amp;owner=2010177343&amp;wbfileid=18206346">附件：2026年度提名表.docx</a>】</li>
                </UL></p>
              </div>
            </form>
            </body></html>
        """.trimIndent()

        val detail = BulletinDetailParser.parseDetailPage(
            html = html,
            pageUrl = "https://bulletin.nuist.edu.cn/content.jsp?urltype=news.NewsContentUrl&wbtreeid=1008&wbnewsid=58782",
        )

        assertFalse(detail.isCampusRestricted)
        assertEquals("关于征集2026年度候选成果的通知", detail.title)
        assertEquals("科学技术处", detail.publisher)
        assertEquals("2026-12-23", detail.publishDate)
        assertEquals("", detail.categoryLabel)
        assertTrue(detail.blocks.any { it is BulletinBlock.Paragraph && it.text.contains("各有关单位") })
        assertTrue(detail.blocks.any { it is BulletinBlock.Paragraph && it.text.contains("许丽娜 汪颖") })
        assertTrue(detail.blocks.any {
            it is BulletinBlock.Image && it.url == "https://bulletin.nuist.edu.cn/images/a.png"
        })
        assertEquals(1, detail.attachments.size)
        val attachment = detail.attachments.single()
        assertEquals("附件：2026年度提名表.docx", attachment.name)
        assertEquals("docx", attachment.extension)
        assertTrue(attachment.url.endsWith("wbfileid=18206346"))
        assertTrue(attachment.url.contains("owner=2010177343"))
    }

    @Test
    fun extractsEmbeddedIframeWithoutChangingNormalText() {
        val detail = BulletinDetailParser.parseDetailPage(
            html = """
                <div id="vsb_content">
                  <p>会议安排如下</p>
                  <iframe src="https://i.nuist.edu.cn/meeting/index.html?wid=1"></iframe>
                </div>
            """.trimIndent(),
            pageUrl = "https://bulletin.nuist.edu.cn/content.jsp?wbnewsid=52599",
        )

        assertTrue(detail.blocks.any { it is BulletinBlock.Paragraph && it.text == "会议安排如下" })
        assertTrue(detail.blocks.any {
            it is BulletinBlock.EmbeddedPage && it.url == "https://i.nuist.edu.cn/meeting/index.html?wid=1"
        })
    }

    @Test
    fun detectsCampusRestrictedNotice() {
        val html = "<html><body><div>该信息仅允许校内地址访问，请通过 VPN 登录后查看。</div></body></html>"
        val detail = BulletinDetailParser.parseDetailPage(
            html = html,
            pageUrl = "https://bulletin.nuist.edu.cn/info/1021/10001.htm",
            fallbackTitle = "校内文件",
        )
        assertTrue(detail.isCampusRestricted)
        assertTrue(detail.blocks.isEmpty())
        assertTrue(detail.attachments.isEmpty())
    }

    @Test
    fun pdfJsIframeIsRestoredAsPdfAttachment() {
        val pageUrl =
            "https://bulletin.nuist.edu.cn/content.jsp?urltype=news.NewsContentUrl&wbtreeid=1006&wbnewsid=58485"
        val html = """
            <html><head><title>关于开展保密自查自评工作的通知-信息公告</title></head>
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

        val detail = BulletinDetailParser.parseDetailPage(
            html = html,
            pageUrl = pageUrl,
            fallbackTitle = "关于开展保密自查自评工作的通知",
        )

        assertEquals(1, detail.attachments.size)
        val attachment = detail.attachments.first()
        assertEquals("pdf", attachment.extension)
        assertTrue(
            attachment.url.endsWith("/__local/6/25/6D/33CB90CC7E9CE9D312829669279_6FCC5A9D_38328.pdf"),
            "应还原为真实 PDF 地址，实际为 ${attachment.url}",
        )
        assertTrue(attachment.url.startsWith("https://bulletin.nuist.edu.cn/"))
        assertEquals("33CB90CC7E9CE9D312829669279_6FCC5A9D_38328.pdf", attachment.name)
        assertFalse(detail.blocks.any { it is BulletinBlock.EmbeddedPage }, "pdf.js 预览器不应作为内嵌网页")
        val paragraphs = detail.blocks.filterIsInstance<BulletinBlock.Paragraph>()
        assertTrue(paragraphs.isNotEmpty())
        assertTrue(paragraphs.joinToString { it.text }.contains("PDF"))
    }

    @Test
    fun decodesEntitiesAndPercentEncodedPdfFileParam() {
        val html = """
            <div id="vsb_content">
              <p>A&amp;B&nbsp;&lt;x&gt; &#39;y&#39; &#x4E2D;&#25991; &mdash; &hellip;</p>
              <iframe src="/system/resource/pdfjs/viewer.html?file=%2F__local%2F%E4%B8%AD%E6%96%87.pdf"></iframe>
            </div>
        """.trimIndent()

        val detail = BulletinDetailParser.parseDetailPage(
            html = html,
            pageUrl = "https://bulletin.nuist.edu.cn/info/1/2.htm",
        )

        val text = detail.blocks.filterIsInstance<BulletinBlock.Paragraph>().joinToString("") { it.text }
        assertEquals("A&B <x> 'y' 中文 — …", text)
        assertEquals(1, detail.attachments.size)
        assertEquals("中文.pdf", detail.attachments.single().name)
        assertTrue(detail.attachments.single().url.endsWith("/__local/中文.pdf"))
    }

    @Test
    fun prefersTitleTagFallbackAndStripsSiteSuffix() {
        val detail = BulletinDetailParser.parseDetailPage(
            html = "<html><head><title>关于开展安全检查的通知-信息公告</title></head><body><p>正文</p></body></html>",
            pageUrl = "https://bulletin.nuist.edu.cn/info/1/2.htm",
        )
        assertEquals("关于开展安全检查的通知", detail.title)
    }

    @Test
    fun resolvesRelativeAndAbsoluteUrls() {
        val base = "https://bulletin.nuist.edu.cn/jxks/3.htm"
        assertEquals("https://bulletin.nuist.edu.cn/jxks/2.htm", BulletinDetailParser.resolveUrl("2.htm", base))
        assertEquals("https://bulletin.nuist.edu.cn/info/1/3.htm", BulletinDetailParser.resolveUrl("../info/1/3.htm", base))
        assertEquals("https://bulletin.nuist.edu.cn/jxks/b.pdf", BulletinDetailParser.resolveUrl("./a/../b.pdf", base))
        assertEquals(
            "https://bulletin.nuist.edu.cn/jxks/3.htm?page=2",
            BulletinDetailParser.resolveUrl("?page=2", "https://bulletin.nuist.edu.cn/jxks/3.htm?a=1"),
        )
        assertEquals("https://i.nuist.edu.cn/x.html", BulletinDetailParser.resolveUrl("//i.nuist.edu.cn/x.html", base))
        assertEquals("http://example.com/a.pdf", BulletinDetailParser.resolveUrl("http://example.com/a.pdf", base))
        assertNull(BulletinDetailParser.resolveUrl("javascript:void(0)", base))
        assertNull(BulletinDetailParser.resolveUrl("#top", base))
        assertNull(BulletinDetailParser.resolveUrl("mailto:a@b.c", base))
        assertNull(BulletinDetailParser.resolveUrl("", base))
    }
}
