package com.wild0408.nanxinshiguang.feature.bulletin.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BulletinParserTest {

    @Test
    fun parseListPage_extractsItemsAndPagination() {
        val html = """
            <html><body>
            <ul>
              <li class="list_item i1 news clearfix">
                <span class="wjj">[教学考试]</span>
                <a href="info/1021/45678.htm" title="关于2026年秋季学期期末考试安排的通知">关于2026年秋季学期期末考试安排的通知</a>
                <span class="news_org">教务处</span>
                <span class="news_date">2026-11-29</span>
              </li>
              <li class="list_item i2 news clearfix">
                <span class="wjj">[学术报告]</span>
                <a href="content.jsp?urltype=news.NewsContentUrl&amp;wbnewsid=99881">人工智能前沿学术报告</a>
                <span class="news_org">人工智能学院</span>
                <span class="news_date">2026-11-28</span>
              </li>
            </ul>
            <div class="wp_paging">
              <span>总共 128</span>
              <a href="jxks/12.htm">下页</a>
            </div>
            </body></html>
        """.trimIndent()

        val page = BulletinParser.parseListPage(
            html = html,
            baseUrl = "https://bulletin.nuist.edu.cn/jxks.htm",
            categoryId = BulletinCategory.ALL.id,
        )

        assertEquals(2, page.items.size)
        assertEquals("info_1021_45678", page.items[0].id)
        assertEquals("关于2026年秋季学期期末考试安排的通知", page.items[0].title)
        assertEquals("https://bulletin.nuist.edu.cn/info/1021/45678.htm", page.items[0].url)
        assertEquals("教学考试", page.items[0].categoryLabel)
        assertEquals("教务处", page.items[0].publisher)
        assertEquals("2026-11-29", page.items[0].publishDate)
        assertEquals(BulletinCategory.TEACHING_EXAM.id, page.items[0].categoryId)

        assertEquals("wb_99881", page.items[1].id)
        assertEquals(BulletinCategory.ACADEMIC_REPORT.id, page.items[1].categoryId)

        assertEquals(128, page.totalCount)
        assertEquals("https://bulletin.nuist.edu.cn/jxks/12.htm", page.nextPageUrl)
    }

    @Test
    fun parseDetailPage_extractsBlocksAndSiblingAttachments() {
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

        val detail = BulletinParser.parseDetailPage(
            html = html,
            pageUrl = "https://bulletin.nuist.edu.cn/info/1021/45678.htm",
            fallbackTitle = "期末考试通知",
            fallbackPublisher = "教务处",
            fallbackDate = "2026-11-29",
            fallbackCategory = "教学考试",
        )

        assertFalse(detail.isCampusRestricted)
        assertTrue(detail.hasComplexTable)
        assertTrue(detail.blocks.any { it is BulletinBlock.Heading && it.text.contains("考试时间安排") })
        assertTrue(detail.blocks.any { it is BulletinBlock.Paragraph && it.text.contains("提前 15 分钟") })
        assertTrue(detail.blocks.any {
            it is BulletinBlock.Image && it.url == "https://bulletin.nuist.edu.cn/__local/A/B/schedule.png"
        })
        assertEquals(2, detail.attachments.size)
        assertEquals("xlsx", detail.attachments[0].extension)
        assertEquals("pdf", detail.attachments[1].extension)
    }

    @Test
    fun parseDetailPage_extractsEmbeddedIframeWithoutChangingNormalText() {
        val detail = BulletinParser.parseDetailPage(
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
    fun parseDetailPage_detectsCampusRestrictedNotice() {
        val html = "<html><body><div>该信息仅允许校内地址访问，请通过 VPN 登录后查看。</div></body></html>"
        val detail = BulletinParser.parseDetailPage(
            html = html,
            pageUrl = "https://bulletin.nuist.edu.cn/info/1021/10001.htm",
            fallbackTitle = "校内文件",
        )
        assertTrue(detail.isCampusRestricted)
        assertTrue(detail.blocks.isEmpty())
    }

    @Test
    fun subscriptionConfig_matchesCategoryAndKeywords() {
        val config = BulletinSubscriptionConfig(
            categoryIds = setOf(BulletinCategory.TEACHING_EXAM.id),
            keywords = listOf("奖学金", "放假"),
        )
        val examItem = BulletinItem(
            id = "1",
            title = "补考通知",
            url = "https://bulletin.nuist.edu.cn/info/1/1.htm",
            categoryLabel = "教学考试",
            publisher = "教务处",
            publishDate = "2026-11-29",
            categoryId = BulletinCategory.TEACHING_EXAM.id,
        )
        val scholarshipItem = BulletinItem(
            id = "2",
            title = "关于2026年国家奖学金评审结果的公示",
            url = "https://bulletin.nuist.edu.cn/info/1/2.htm",
            categoryLabel = "文件公告",
            publisher = "学工处",
            publishDate = "2026-11-29",
            categoryId = BulletinCategory.OFFICIAL_DOCUMENT.id,
        )
        val unrelatedItem = BulletinItem(
            id = "3",
            title = "食堂食材采购招标公告",
            url = "https://bulletin.nuist.edu.cn/info/1/3.htm",
            categoryLabel = "招标信息",
            publisher = "后勤保障处",
            publishDate = "2026-11-29",
            categoryId = BulletinCategory.BIDDING.id,
        )

        assertTrue(config.matches(examItem))
        assertTrue(config.matches(scholarshipItem))
        assertFalse(config.matches(unrelatedItem))
    }

    @Test
    fun parseListPage_resolvesQueryOnlySearchPagination() {
        val html = """
            <ul>
              <li class="news n2 clearfix">
                <span class="btt"><a href="content.jsp?urltype=news.NewsContentUrl&amp;wbtreeid=1015&amp;wbnewsid=58373">奖学金评选通知</a></span>
                <span class="news_org"><span class="arti_bm">学生工作处</span></span>
                <span class="news_date"><span class="arti_bs">2026-11-19</span></span>
              </li>
            </ul>
            <div class="wp_paging">
              <span class="p_t">总共198</span>
              <span class="p_next"><a href="?totalpage=7&amp;PAGENUM=2&amp;urltype=tree.TreeTempUrl&amp;wbtreeid=1047&amp;showkeycode=5aWW5a2m6YeR&amp;searchCondition=0">下页</a></span>
            </div>
        """.trimIndent()

        val page = BulletinParser.parseListPage(
            html = html,
            baseUrl = "https://bulletin.nuist.edu.cn/ssjgy.jsp?urltype=tree.TreeTempUrl&wbtreeid=1047&showkeycode=5aWW5a2m6YeR&searchCondition=0",
            categoryId = "search",
        )

        assertEquals(1, page.items.size)
        assertEquals("学生工作处", page.items[0].publisher)
        assertEquals("2026-11-19", page.items[0].publishDate)
        assertEquals(198, page.totalCount)
        assertEquals(
            "https://bulletin.nuist.edu.cn/ssjgy.jsp?totalpage=7&PAGENUM=2&urltype=tree.TreeTempUrl&wbtreeid=1047&showkeycode=5aWW5a2m6YeR&searchCondition=0",
            page.nextPageUrl,
        )
    }

    @Test
    fun parseListPage_handlesMissingPagingGracefully() {
        val page = BulletinParser.parseListPage(
            html = "<html><body><ul></ul></body></html>",
            baseUrl = BulletinCategory.BASE_URL,
            categoryId = BulletinCategory.ALL.id,
        )
        assertTrue(page.items.isEmpty())
        assertNull(page.totalCount)
        assertNull(page.nextPageUrl)
    }
}
