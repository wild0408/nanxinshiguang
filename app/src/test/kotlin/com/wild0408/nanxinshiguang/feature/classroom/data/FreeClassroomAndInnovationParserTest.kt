package com.wild0408.nanxinshiguang.feature.classroom.data

import com.wild0408.nanxinshiguang.feature.grade.data.InnovationStatusKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditParser

class FreeClassroomAndInnovationParserTest {

    @Test
    fun parsesFreeClassroomOccupancyCellsCorrectly() {
        assertFalse(FreeClassroomParser.isOccupiedCell(""))
        assertFalse(FreeClassroomParser.isOccupiedCell("0_01,0_04"))
        assertTrue(FreeClassroomParser.isOccupiedCell("1_01"))
        assertTrue(FreeClassroomParser.isOccupiedCell("0_04,1_02"))

        val rowsJson = """
            [
              {"JASMC":"文德楼N204","LC":"2","SKZWS":"80","JASLXMC":"多媒体教室","JC1":"1_01","JC2":"1_01","JC3":"","JC4":"0_04"},
              {"JASMC":"教研室101","LC":"1","SKZWS":"10","JASLXMC":"教师办公室","JC1":"","JC2":""}
            ]
        """.trimIndent()
        val rooms = FreeClassroomParser.parseClassrooms(Json.parseToJsonElement(rowsJson).jsonArray, maxPeriod = 4)
        assertEquals(1, rooms.size)
        val room = rooms.first()
        assertEquals("文德楼N204", room.name)
        assertEquals(2, room.floor)
        assertEquals(setOf(1, 2), room.occupiedPeriods)
        assertTrue(room.isFreeFor(listOf(3, 4)))
        assertFalse(room.isFreeFor(listOf(1, 2)))
    }

    @Test
    fun parsesInnovationCreditSummaryAndDetailHtmlTables() {
        val summaryHtml = """
            <table id="c_app_page_index_SummaryQuery_table">
              <tr><th>学号</th><th>总学分</th><th>成绩</th></tr>
              <tr><td>20240001</td><td>4.5</td><td>及格</td></tr>
            </table>
        """.trimIndent()
        val detailHtml = """
            <table id="c_app_page_index_Summary_table">
              <tr><th>项目名称</th><th>取得成果日期</th><th>认定大类</th><th>认定小类</th><th>获奖等级或排名</th><th>参照分值</th><th>实际分值</th><th>所属批次</th><th>状态</th></tr>
              <tr><td><span data-selector="td > span.c-link--line.c--view-item">蓝桥杯省赛一等奖</span></td><td>2026-04-12</td><td>学科竞赛</td><td>省级竞赛</td><td>一等奖</td><td>2.0</td><td>2.0</td><td>2026春</td><td>学校审核学分通过</td></tr>
              <tr><td>大创项目中期</td><td>2026-05-01</td><td>科研训练</td><td>大创</td><td>国家级</td><td>2.5</td><td>2.5</td><td>2026春</td><td>学院审核中</td></tr>
            </table>
        """.trimIndent()

        val snapshot = InnovationCreditParser.parse(summaryHtml, detailHtml, fetchedAtMillis = 123456L)
        assertNotNull(snapshot)
        assertEquals("4.5", snapshot.totalScore)
        assertEquals("及格", snapshot.gradeText)
        assertEquals(InnovationStatusKind.APPROVED, snapshot.gradeKind)
        assertEquals(2, snapshot.items.size)
        assertEquals(InnovationStatusKind.APPROVED, snapshot.items[0].statusKind)
        assertEquals(InnovationStatusKind.PENDING, snapshot.items[1].statusKind)
    }
}
