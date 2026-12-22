package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

@Immutable
data class UpcomingExamBanner(
    val courseName: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val location: String,
    val daysLeft: Int,
)

enum class TodayStatus {
    Normal,
    NoSemesterConfig,
    SemesterEnded,
    Vacation,
}

@Immutable
data class TodayCourseItem(
    val course: ScheduleCourseItem,
    val startTime: String?,
    val endTime: String?,
    val examRecord: ExamRecord? = null,
) {
    val isExam: Boolean get() = examRecord != null
}

@Immutable
sealed interface TodayScheduleUiState {
    data object Loading : TodayScheduleUiState

    @Immutable
    data class Success(
        val courses: List<TodayCourseItem>,
        val weekIndex: Int,
        val today: LocalDate,
        val status: TodayStatus,
        val startDate: LocalDate?,
        val totalWeeks: Int,
        val firstDayOfWeek: Int,
    ) : TodayScheduleUiState
}

@Immutable
data class TodayScheduleActions(
    val onOpenAddCourse: () -> Unit = {},
    val onOpenConversion: () -> Unit = {},
    val onOpenStyleSettings: () -> Unit = {},
    val onOpenManageTables: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenExamSchedule: () -> Unit = {},
    val onOpenCampusMap: (query: String) -> Unit = {},
    val onRefreshDailyQuote: () -> Unit = {},
)

internal enum class TodayCoursePhase {
    ONGOING,
    UPCOMING,
    FINISHED,
}

internal fun TodayCourseItem.isFinishedAt(now: LocalTime): Boolean {
    val raw = endTime?.trim().orEmpty()
    if (raw.isEmpty()) return false
    val end = runCatching { LocalTime.parse(raw) }.getOrNull() ?: return false
    return end < now
}

internal fun TodayCourseItem.phaseAt(now: LocalTime): TodayCoursePhase {
    if (isFinishedAt(now)) return TodayCoursePhase.FINISHED
    val startMin = startTime.toMinutesOfDayOrNull() ?: return TodayCoursePhase.UPCOMING
    val endMin = endTime.toMinutesOfDayOrNull()
    val nowMin = now.hour * 60 + now.minute
    return if (nowMin >= startMin && (endMin == null || nowMin < endMin)) {
        TodayCoursePhase.ONGOING
    } else {
        TodayCoursePhase.UPCOMING
    }
}

internal fun String?.toMinutesOfDayOrNull(): Int? {
    if (this.isNullOrBlank()) return null
    val parts = split(":")
    if (parts.size < 2) return null
    val h = parts[0].trim().toIntOrNull() ?: return null
    val m = parts[1].trim().toIntOrNull() ?: return null
    return if (h in 0..23 && m in 0..59) h * 60 + m else null
}
