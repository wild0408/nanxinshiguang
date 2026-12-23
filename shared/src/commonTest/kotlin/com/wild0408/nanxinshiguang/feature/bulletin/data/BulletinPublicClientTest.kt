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
                <a href="/info/1047/12345.htm" title="备用标题">关于考试安排&nbsp;的通知</a>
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
        assertEquals("12345", item.id)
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
}
