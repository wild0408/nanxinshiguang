package com.wild0408.nanxinshiguang.feature.exam.data

import kotlinx.serialization.Serializable

/**
 * 单场考试安排记录（来自教务 `studentWdksapApp / cxxsksap`）。
 */
@Serializable
data class ExamRecord(
    val id: String,
    val courseCode: String,
    val courseName: String,
    /** yyyy-MM-dd */
    val date: String,
    /** HH:mm */
    val startTime: String,
    /** HH:mm */
    val endTime: String,
    val location: String,
    val remark: String = "",
)

@Serializable
data class ExamScheduleSnapshot(
    val semesterCode: String = "",
    val semesterName: String = "",
    val exams: List<ExamRecord> = emptyList(),
    val fetchedAtMillis: Long = 0L,
)

enum class ExamScheduleStatus { Idle, Loading, Success, Empty, NotLoggedIn, Error }

data class ExamScheduleState(
    val snapshot: ExamScheduleSnapshot? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val status: ExamScheduleStatus = ExamScheduleStatus.Idle,
)
