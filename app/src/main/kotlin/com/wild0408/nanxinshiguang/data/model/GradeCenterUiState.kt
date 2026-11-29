package com.wild0408.nanxinshiguang.data.model

data class GradeCenterUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val semesters: List<String> = emptyList(),
    val selectedSemester: String? = null,
    val summary: GradeSemesterSummary? = null,
    val records: List<GradeRecord> = emptyList(),
    val semesterSummaries: Map<String, GradeSemesterSummary> = emptyMap(),
)
