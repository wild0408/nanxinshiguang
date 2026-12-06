package com.wild0408.nanxinshiguang.feature.exam.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ExamParserTest {

    @Test
    fun parsesValidExamsSkipsUnscheduledAndCleansRemark() {
        val json = """
            {
              "code": "0",
              "datas": {
                "cxxsksap": {
                  "rows": [
                    {
                      "XNXQDM": "2026-2027-1",
                      "KCH": "MATH101",
                      "KCM": "高等数学A",
                      "SFAPSJ": "1",
                      "KSRQ": "2026-12-20",
                      "KSKSSJ": "09:00",
                      "KSJSSJ": "11:00",
                      "JASMC": "明德楼N204",
                      "JXLMC": "明德楼",
                      "BZ": "考试审核通过生成\n闭卷，请带学生证"
                    },
                    {
                      "XNXQDM": "2026-2027-1",
                      "KCH": "CS102",
                      "KCM": "数据结构",
                      "SFAPSJ": "0",
                      "KSRQ": "",
                      "KSKSSJ": "",
                      "KSJSSJ": ""
                    },
                    {
                      "XNXQDM": "2025-2026-2",
                      "KCH": "OLD001",
                      "KCM": "旧学期课程",
                      "SFAPSJ": "1",
                      "KSRQ": "2026-06-20",
                      "KSKSSJ": "14:00",
                      "KSJSSJ": "16:00",
                      "JASMC": "文德楼S101"
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val outcome = ExamParser.parse(json, expectedTermCode = "2026-2027-1")
        val success = assertIs<ExamParseOutcome.Success>(outcome)
        assertEquals(1, success.records.size)
        val exam = success.records.first()
        assertEquals("高等数学A", exam.courseName)
        assertEquals("2026-12-20", exam.date)
        assertEquals("09:00", exam.startTime)
        assertEquals("11:00", exam.endTime)
        assertEquals("明德楼N204", exam.location)
        assertEquals("闭卷，请带学生证", exam.remark)
    }
}
