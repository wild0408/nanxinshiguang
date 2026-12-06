package com.wild0408.nanxinshiguang.core.common

import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableConfig
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsModel
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridStyle
import kotlinx.datetime.LocalDate

/**
 * 冷启动设置快照（纯数据载体，避免 tool 层依赖 UI ViewModel 状态类）。
 */
data class StartupSettingsSnapshot(
    val appSettings: AppSettingsModel,
    val courseConfig: CourseTableConfig?,
    val currentWeek: Int?,
)

/**
 * 冷启动今日课表单条课程快照。
 */
data class StartupTodayCourse(
    val course: Course,
    val startTime: String?,
    val endTime: String?,
)

/**
 * 冷启动今日课表学期状态。
 */
enum class StartupTodayStatus {
    Normal,
    NoSemesterConfig,
    SemesterEnded,
    Vacation,
}

/**
 * 冷启动今日课表完整快照。
 */
data class StartupTodaySnapshot(
    val courses: List<StartupTodayCourse>,
    val weekIndex: Int,
    val today: LocalDate,
    val status: StartupTodayStatus,
    val startDate: LocalDate?,
    val totalWeeks: Int,
    val firstDayOfWeek: Int,
)

/**
 * 冷启动周课表完整快照。
 */
data class WeeklyStartupSnapshot(
    val settings: AppSettingsModel,
    val config: CourseTableConfig?,
    val style: ScheduleGridStyle,
    val timeSlots: List<TimeSlot>,
    val allCourses: List<CourseWithWeeks>,
    val currentWeek: Int?,
    val today: LocalDate,
)
