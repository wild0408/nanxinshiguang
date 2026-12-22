package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.GradeSemesterSummary

@Immutable
data class GradeCenterUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val semesters: List<String> = emptyList(),
    val selectedSemester: String? = null,
    val summary: GradeSemesterSummary? = null,
    val records: List<GradeRecord> = emptyList(),
    val semesterSummaries: Map<String, GradeSemesterSummary> = emptyMap(),
)

@Immutable
data class AcademicSummaryUiState(
    val summary: AcademicSummary? = null,
    val loading: Boolean = true,
    val errorMessage: String? = null,
    val portalBound: Boolean = false,
)

@Immutable
data class GradeSyncUiState(
    val loading: Boolean = false,
    val errorMessage: String? = null,
)
