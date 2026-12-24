package com.wild0408.nanxinshiguang.app

import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.ui.upcoming
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class CampusServicesTest {
    @Test
    fun examPreviewOrdersRealRecordsAndSkipsInvalidDates() {
        fun exam(day: String, start: String) = ExamRecord(day + start, "", "", day, start, "", "")
        val today = LocalDate(2026, 12, 31)
        val records = listOf(exam("2027-01-01", "12:00"), exam("2026-12-30", "12:00"),
            exam("待定", ""), exam("2026-12-31", "09:00"), exam(" 2026-12-31 ", "08:00"))
        val result = upcoming(ExamScheduleSnapshot(exams = records), today)
        assertEquals(listOf(records[4], records[3], records[0]), result.map { it.record })
        assertEquals(listOf(0, 0, 1), result.map { it.daysUntil })
        assertEquals(emptyList(), upcoming(null, today))
    }
}
