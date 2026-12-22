package com.wild0408.nanxinshiguang.feature.library.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LibraryParserTest {

    @Test
    fun parsesSearchResultsPage() {
        val raw = """
            {
              "code": 0,
              "data": {
                "total": 42,
                "dataList": [
                  {
                    "bibId": "10086",
                    "title": "深入理解计算机系统",
                    "author": "Randal E. Bryant",
                    "publisher": "机械工业出版社",
                    "pub_year": "2016",
                    "callno": "TP316/123",
                    "itemCount": 5,
                    "circCount": 2
                  }
                ]
              }
            }
        """.trimIndent()

        val page = LibraryParser.parseSearchPage(raw)
        assertNotNull(page)
        assertEquals(42, page.total)
        assertEquals(1, page.items.size)
        val book = page.items.first()
        assertEquals("10086", book.bibId)
        assertEquals("深入理解计算机系统", book.title)
        assertEquals(5, book.totalCopies)
        assertEquals(2, book.availableCopies)
    }

    @Test
    fun parsesBookDetailAndHoldingsString() {
        val detailRaw = """
            {
              "code": 0,
              "data": {
                "map": {
                  "baseInfo": {
                    "map": {
                      "title": "<a href=\"#\">大气物理学</a>",
                      "author": "盛裴轩",
                      "isbn": "978-7-301-21912-6"
                    }
                  },
                  "detailInfo": {
                    "map": {
                      "ISBN及定价": "978-7-301-21912-6 CNY 58.00",
                      "载体形态项": "12, 520页 : 图 ; 26cm",
                      "出版发行项": "北京 : 北京大学出版社, 2013"
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val detail = LibraryParser.parseBookDetail("2024", detailRaw)
        assertNotNull(detail)
        assertEquals("大气物理学", detail.title)
        assertEquals("¥58.00", detail.price)
        assertEquals("520页", detail.pageCount)
        assertEquals(listOf("978-7-301-21912-6"), detail.isbns)

        val holdingsRaw = """
            {
              "code": 0,
              "data": {
                "holdings": "[{\"library\":\"主馆\",\"locationName\":\"自然科学阅览室\",\"callNo\":\"P42/18\",\"shelfMark\":\"A3-02\",\"status\":\"可借\"}]"
              }
            }
        """.trimIndent()
        val holdings = LibraryParser.parseHoldings(holdingsRaw)
        assertNotNull(holdings)
        assertEquals(1, holdings.size)
        assertEquals("自然科学阅览室", holdings.first().location)
        assertTrue(holdings.first().isAvailable)
    }

    @Test
    fun parsesLoansPageWithStatuses() {
        val raw = """
            {
              "code": 0,
              "data": {
                "total": 1,
                "items": [
                  {
                    "bibId": "999",
                    "bibAttrs": { "title": "算法导论", "author": "Cormen" },
                    "location": "计算机阅览室",
                    "loanDate": "2026-10-01 12:00:00",
                    "dueDate": "2026-11-30 23:59:59",
                    "loanStatus": "soon"
                  }
                ]
              }
            }
        """.trimIndent()
        val page = LibraryParser.parseLoansPage(raw)
        assertNotNull(page)
        assertEquals(1, page.total)
        val item = page.items.first()
        assertEquals("算法导论", item.title)
        assertEquals("2026-10-01", item.loanDate)
        assertEquals("2026-11-30", item.dueDate)
        assertEquals("即将到期", item.statusLabel)
    }

    @Test
    fun parsesZeroResultSearchWithNullDataList() {
        val raw = """{"code":0,"msg":null,"data":{"total":0,"dataList":null}}"""
        val page = LibraryParser.parseSearchPage(raw)
        assertNotNull(page)
        assertEquals(0, page.total)
        assertTrue(page.items.isEmpty())
    }
}
