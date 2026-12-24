package com.wild0408.nanxinshiguang.feature.bulletin.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BulletinPublicClientTest {
    @Test
    fun parsesOfficialNewsRowsAndMetadata() {
        val html = """
            <ul>
              <li class="news">
                <a href="/info/1047/12345.htm" title="关于考试安排&nbsp;的通知">关于考试安排&nbsp;的通知</a>
                <span class="wjj">[教学考试]</span>
                <span class="news_org">教务处</span>
                <span class="news_date">2026-12-23</span>
              </li>
            </ul>
        """.trimIndent()

        val page = BulletinPublicClient().parseHtml(html, BulletinCategory.BASE_URL)
        assertEquals(1, page.items.size)
        val item = page.items.single()
        assertEquals("关于考试安排 的通知", item.title)
        assertEquals("教学考试", item.categoryLabel)
        assertEquals("教务处", item.publisher)
        assertEquals("2026-12-23", item.publishDate)
        assertTrue(item.url.endsWith("/info/1047/12345.htm"))
        assertEquals("info_1047_12345", item.id)
    }

    @Test
    fun deduplicatesRowsAndSupportsStandaloneAnchors() {
        val html = """
            <a href="https://bulletin.nuist.edu.cn/info/1/9.htm">公告 A</a>
            <a href="https://bulletin.nuist.edu.cn/info/1/9.htm">公告 A</a>
        """
        val page = BulletinPublicClient().parseHtml(html, BulletinCategory.BASE_URL)
        assertEquals(1, page.items.size)
    }

    @Test
    fun resolvesRelativeArticlesAndPaging() {
        val html = """
            <a href="info/1/2.htm">公告 A</a>
            <a href="../info/1/3.htm">公告 B</a>
            <a href="javascript:alert('wbnewsid=42')">忽略</a>
            <a href="2.htm">下一页</a>
        """
        val base = BulletinCategory.BASE_URL
        val page = BulletinPublicClient().parseHtml(html, base + "jxks/3.htm")
        assertEquals(listOf(base + "jxks/info/1/2.htm", base + "info/1/3.htm"), page.items.map { it.url })
        assertEquals(base + "jxks/2.htm", page.nextPageUrl)
    }

    @Test
    fun parsesOfficialPagingBarTotalCountAndArticleIds() {
        val html = """
            <ul>
              <li class="news">
                <a href="/info/1021/45678.htm" title="期末考试通知">期末考试通知</a>
                <span class="wjj">[教学考试]</span>
                <span class="news_org">教务处</span>
                <span class="news_date">2026-12-20</span>
              </li>
              <li class="news">
                <a href="showwbnews.htm?wbnewsid=9988" title="新闻公告">新闻公告</a>
                <span class="wjj">[校园活动]</span>
                <span class="news_org">宣传部</span>
                <span class="news_date">2026-12-19</span>
              </li>
            </ul>
            <div class="wp_paging"><span>总共 128 条</span><a href="jxks/2.htm">下页</a></div>
        """.trimIndent()
        val base = BulletinCategory.BASE_URL
        val page = BulletinPublicClient().parseHtml(html, base + "jxks.htm")
        assertEquals(2, page.items.size)
        assertEquals("info_1021_45678", page.items[0].id)
        assertEquals("wb_9988", page.items[1].id)
        assertEquals(128, page.totalCount)
        assertEquals(base + "jxks/2.htm", page.nextPageUrl)
    }

    @Test
    fun buildsAndroidCompatibleSearchUrl() {
        val client = BulletinPublicClient()
        val url = client.buildSearchUrl(" 数学 ", BulletinSearchScope.PUBLISHER)
        // "数学" UTF-8 标准 Base64 为 5pWw5a2m=，查询串按表单规则编码为 5pWw5a2m%3D。
        assertEquals(
            "https://bulletin.nuist.edu.cn/ssjgy.jsp?urltype=tree.TreeTempUrl&wbtreeid=1047" +
                "&showkeycode=5pWw5a2m&searchCondition=1",
            url,
        )
    }
}
