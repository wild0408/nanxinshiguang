package com.wild0408.nanxinshiguang.feature.grade.ui

import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.latestGradeSemester
import com.wild0408.nanxinshiguang.feature.grade.data.orderedGradeSemesters
import com.wild0408.nanxinshiguang.feature.grade.data.summarizeGradeRecords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradeCenterStateTest {

    @Test
    fun defaultUiStateIsEmptyAndIdle() {
        val centerState = GradeCenterUiState()
        assertFalse(centerState.isLoading)
        assertNull(centerState.errorMessage)
        assertTrue(centerState.semesters.isEmpty())
        assertNull(centerState.selectedSemester)
        assertNull(centerState.summary)
        assertTrue(centerState.records.isEmpty())
        assertTrue(centerState.semesterSummaries.isEmpty())

        val syncState = GradeSyncUiState()
        assertFalse(syncState.loading)
        assertNull(syncState.errorMessage)
    }

    @Test
    fun emptyRecordsProduceEmptySemesterListAndPlaceholderSummary() {
        assertTrue(orderedGradeSemesters(emptyList()).isEmpty())
        assertTrue(orderedGradeSemesters(listOf("", "   ")).isEmpty())
        assertNull(latestGradeSemester(emptyList()))
        assertNull(latestGradeSemester(listOf(" ")))

        val summary = summarizeGradeRecords(emptyList(), "2025-2026-1")
        assertEquals("2025-2026-1", summary.semester)
        assertEquals("--", summary.gpa)
        assertEquals("--", summary.averageScore)
        assertEquals("0", summary.totalCredits)
        assertEquals(0, summary.courseCount)
        assertEquals(0, summary.passedCount)
    }

    @Test
    fun singleSemesterBuildsExpectedSummaryAndCenterState() {
        val records = listOf(
            sampleRecord(id = "c1", semester = "2025-2026-1", credits = "4", score = "90", gradePoint = "4.0"),
            sampleRecord(id = "c2", semester = "2025-2026-1", credits = "2", score = "75", gradePoint = "2.5"),
            sampleRecord(
                id = "c3",
                semester = "2025-2026-1",
                credits = "1",
                score = "55",
                gradePoint = "0",
                status = "不及格",
            ),
        )

        val ordered = orderedGradeSemesters(records.map { it.semester })
        assertEquals(listOf("2025-2026-1"), ordered)
        assertEquals("2025-2026-1", latestGradeSemester(ordered))

        val summary = summarizeGradeRecords(records, "2025-2026-1")
        assertEquals(3, summary.courseCount)
        assertEquals(2, summary.passedCount)
        assertEquals("7", summary.totalCredits)
        assertEquals("3", summary.gpa) // (4*4.0 + 2*2.5 + 1*0) / 7 = 21 / 7 = 3
        assertEquals("73.33", summary.averageScore) // (90 + 75 + 55) / 3

        val state = GradeCenterUiState(
            semesters = ordered,
            selectedSemester = latestGradeSemester(ordered),
            summary = summary,
            records = records,
            semesterSummaries = mapOf("2025-2026-1" to summary),
        )
        assertEquals("2025-2026-1", state.selectedSemester)
        assertEquals(summary, state.summary)
        assertEquals(3, state.records.size)
        assertEquals(1, state.semesterSummaries.size)
    }

    @Test
    fun multiSemesterOrdersDescendingAndIsolatesSummaries() {
        val records = listOf(
            sampleRecord(id = "old1", semester = "2023-2024-2", credits = "3", score = "80", gradePoint = "3.0"),
            sampleRecord(id = "mid1", semester = "2024-2025-1", credits = "2", score = "优秀", gradePoint = "4.5"),
            sampleRecord(id = "mid2", semester = "2024-2025-1", credits = "2", score = "84", gradePoint = "3.4"),
            sampleRecord(id = "new1", semester = "2025-2026-2", credits = "4", score = "92分", gradePoint = "4.2"),
            sampleRecord(id = "new2", semester = "2025-2026-1", credits = "2", score = "88", gradePoint = "3.8"),
        )

        val ordered = orderedGradeSemesters(records.map { it.semester })
        assertEquals(
            listOf("2025-2026-2", "2025-2026-1", "2024-2025-1", "2023-2024-2"),
            ordered,
        )
        assertEquals("2025-2026-2", latestGradeSemester(ordered))

        val summaries = ordered.associateWith { sem -> summarizeGradeRecords(records, sem) }
        val state = GradeCenterUiState(
            semesters = ordered,
            selectedSemester = latestGradeSemester(ordered),
            summary = ordered.firstOrNull()?.let { summaries[it] },
            records = records,
            semesterSummaries = summaries,
        )

        assertEquals("2025-2026-2", state.selectedSemester)
        assertEquals(1, state.summary?.courseCount)
        assertEquals("92", state.summary?.averageScore)
        assertEquals("4.20", state.summary?.gpa)

        val midSummary = summaries.getValue("2024-2025-1")
        assertEquals(2, midSummary.courseCount)
        assertEquals(2, midSummary.passedCount)
        assertEquals("4", midSummary.totalCredits)
        assertEquals("84", midSummary.averageScore) // 非数字成绩不参与均分
        assertEquals("3.95", midSummary.gpa)
    }

    private fun sampleRecord(
        id: String,
        semester: String,
        credits: String,
        score: String,
        gradePoint: String,
        status: String? = null,
    ) = GradeRecord(
        id = id,
        courseName = "Course-$id",
        courseType = "必修",
        credits = credits,
        score = score,
        gradePoint = gradePoint,
        semester = semester,
        status = status,
    )
}
