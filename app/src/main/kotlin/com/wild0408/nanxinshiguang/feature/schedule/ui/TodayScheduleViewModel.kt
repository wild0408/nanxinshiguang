package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.common.StartupTodaySnapshot
import com.wild0408.nanxinshiguang.core.common.StartupTodayStatus
import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableConfig
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamMapper
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridStyle
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuoteRepository
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
import com.wild0408.nanxinshiguang.feature.settings.data.StyleSettingsRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.TimeScheduleRepository
import com.wild0408.nanxinshiguang.core.sync.AppStartupPreloader
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Clock

@KoinViewModel
class TodayScheduleViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val courseTableRepository: CourseTableRepository,
    private val styleSettingsRepository: StyleSettingsRepository,
    private val timeScheduleRepository: TimeScheduleRepository,
    private val dailyQuoteRepository: DailyQuoteRepository,
    private val examScheduleRepository: ExamScheduleRepository,
    private val startupPreloader: AppStartupPreloader,
) : ViewModel() {

    companion object {
        private const val DEFAULT_SEMESTER_TOTAL_WEEKS = 20
        private const val MAX_TIME_SORT_KEY = "99:99"
    }

    val gridStyle: StateFlow<ScheduleGridStyle> = styleSettingsRepository.styleFlow
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            startupPreloader.initialStyle ?: ScheduleGridStyle(),
        )

    private val _dailyQuote = MutableStateFlow<DailyQuote?>(null)

    /** 每日一言：首次进入取值（当天复用缓存），为空时不渲染卡片。 */
    val dailyQuote: StateFlow<DailyQuote?> = _dailyQuote.asStateFlow()

    /** 未来 7 天内最近一场考试摘要（用于今日课表顶部轻量倒计时提示条）。 */
    val nextSoonExam: StateFlow<UpcomingExamBanner?> = combine(
        examScheduleRepository.state,
        appSettingsRepository.getAppSettings()
            .map { it.showExamsInSchedule }
            .distinctUntilChanged(),
    ) { examState, showExamsInSchedule ->
        val todayDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        val dayRange = if (showExamsInSchedule) 1..7 else 0..7
        examState.snapshot?.exams
            ?.mapNotNull { exam ->
                val d = runCatching { LocalDate.parse(exam.date) }.getOrNull() ?: return@mapNotNull null
                val days = todayDate.daysUntil(d)
                if (days in dayRange) {
                    UpcomingExamBanner(
                        courseName = exam.courseName,
                        date = exam.date,
                        startTime = exam.startTime,
                        endTime = exam.endTime,
                        location = exam.location,
                        daysLeft = days,
                    )
                } else {
                    null
                }
            }
            ?.minByOrNull { it.daysLeft }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )

    private var dailyQuoteLoaded = false

    fun loadDailyQuoteIfNeeded() {
        if (dailyQuoteLoaded) return
        dailyQuoteLoaded = true
        viewModelScope.launch { _dailyQuote.value = dailyQuoteRepository.current() ?: _dailyQuote.value }
    }

    /** 点击卡片刷新一句；失败时保留当前内容。 */
    fun refreshDailyQuote() {
        viewModelScope.launch { _dailyQuote.value = dailyQuoteRepository.refresh() ?: _dailyQuote.value }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TodayUiState> = appSettingsRepository.getAppSettings()
        .flatMapLatest { settings ->
            val tableId = settings.currentCourseTableId
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            val todayStr = today.toString()
            val dayOfWeek = today.dayOfWeek.isoDayNumber

            combine(
                appSettingsRepository.calculateCurrentWeekFromDb(),
                appSettingsRepository.getCourseTableConfigFlow(tableId),
                timeScheduleRepository.observeEffectiveTimeSlots(tableId, today),
                examScheduleRepository.state,
            ) { weekIndex: Int?, config: CourseTableConfig?, timeSlots: List<TimeSlot>, examState ->

                val startDate = config?.semesterStartDate?.let {
                    try { LocalDate.parse(it) } catch (e: Exception) { null }
                }

                val totalWeeks = config?.semesterTotalWeeks ?: DEFAULT_SEMESTER_TOTAL_WEEKS
                val firstDayOfWeek = config?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber

                // 判定今天是否在跳过日期集合中
                val isSkippedDay = settings.skippedDates.contains(todayStr)

                val baseStatus = when {
                    config?.semesterStartDate == null -> TodayStatus.NoSemesterConfig
                    startDate != null && today < startDate -> TodayStatus.Vacation
                    weekIndex == null -> TodayStatus.SemesterEnded
                    else -> TodayStatus.Normal
                }

                val todayExams = if (settings.showExamsInSchedule) {
                    ScheduleExamMapper.examsOnDate(examState.snapshot?.exams.orEmpty(), today)
                } else {
                    emptyList()
                }

                // 记录状态与精准计算所需的物理配置
                DataSnapshot(
                    status = baseStatus,
                    weekIndex = weekIndex,
                    timeSlots = timeSlots,
                    startDate = startDate,
                    totalWeeks = totalWeeks,
                    firstDayOfWeek = firstDayOfWeek,
                    isSkippedDay = isSkippedDay,
                    tableId = tableId,
                    todayExams = todayExams,
                )
            }.flatMapLatest { snapshot ->
                // 只有 Normal 状态且不是跳过日期时才查询常规课程；今日有考试时仍会叠加显示考试
                if (snapshot.status == TodayStatus.Normal && snapshot.weekIndex != null && !snapshot.isSkippedDay) {
                    courseTableRepository.getCoursesForDay(tableId, snapshot.weekIndex, dayOfWeek).map { courses ->
                        createSuccessState(courses, snapshot, today)
                    }
                } else {
                    // 如果是跳过日期或非正常学期状态，常规课程为空（但若今日有考试仍会展示考试）
                    flowOf(createSuccessState(emptyList(), snapshot, today))
                }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            startupPreloader.initialTodaySnapshot?.toUiState() ?: TodayUiState.Loading,
        )

    private fun StartupTodaySnapshot.toUiState(): TodayUiState.Success = TodayUiState.Success(
        courses = courses.map {
            CourseDisplayModel(
                course = it.course,
                startTime = it.startTime,
                endTime = it.endTime,
            )
        },
        weekIndex = weekIndex,
        today = today,
        status = when (status) {
            StartupTodayStatus.Normal -> TodayStatus.Normal
            StartupTodayStatus.NoSemesterConfig -> TodayStatus.NoSemesterConfig
            StartupTodayStatus.SemesterEnded -> TodayStatus.SemesterEnded
            StartupTodayStatus.Vacation -> TodayStatus.Vacation
        },
        startDate = startDate,
        totalWeeks = totalWeeks,
        firstDayOfWeek = firstDayOfWeek,
    )

    /**
     * 内部辅助快照类
     */
    private data class DataSnapshot(
        val status: TodayStatus,
        val weekIndex: Int?,
        val timeSlots: List<TimeSlot>,
        val startDate: LocalDate?,
        val totalWeeks: Int,
        val firstDayOfWeek: Int,
        val isSkippedDay: Boolean,
        val tableId: String,
        val todayExams: List<ExamRecord>,
    )

    private fun createSuccessState(
        courses: List<CourseWithWeeks>,
        snapshot: DataSnapshot,
        today: LocalDate
    ): TodayUiState.Success {
        val slotMap = snapshot.timeSlots.associateBy { it.number }

        val courseModels = courses.map { item ->
            val startSlot = slotMap[item.course.startSection]
            val endSlot = slotMap[item.course.endSection]
            CourseDisplayModel(
                course = item.course,
                startTime = item.course.customStartTime ?: startSlot?.startTime,
                endTime = item.course.customEndTime ?: endSlot?.endTime
            )
        }

        val examModels = snapshot.todayExams.mapNotNull { exam ->
            val virtual = ScheduleExamMapper.toVirtualCourseWithWeeks(exam, snapshot.tableId)
                ?: return@mapNotNull null
            CourseDisplayModel(
                course = virtual.course,
                startTime = exam.startTime.trim(),
                endTime = exam.endTime.trim(),
                examRecord = exam,
            )
        }

        val displayModels = (courseModels + examModels).sortedWith(
            compareBy<CourseDisplayModel> { it.startTime ?: MAX_TIME_SORT_KEY }
                .thenBy { it.endTime ?: MAX_TIME_SORT_KEY }
                .thenByDescending { it.isExam }
        )

        val effectiveStatus = if (examModels.isNotEmpty()) TodayStatus.Normal else snapshot.status

        return TodayUiState.Success(
            courses = displayModels,
            weekIndex = snapshot.weekIndex ?: 0,
            today = today,
            status = effectiveStatus,
            startDate = snapshot.startDate,
            totalWeeks = snapshot.totalWeeks,
            firstDayOfWeek = snapshot.firstDayOfWeek
        )
    }
}

@Immutable
data class UpcomingExamBanner(
    val courseName: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val location: String,
    val daysLeft: Int,
)

@Immutable
data class CourseDisplayModel(
    val course: Course,
    val startTime: String?,
    val endTime: String?,
    val examRecord: ExamRecord? = null,
) {
    val isExam: Boolean get() = examRecord != null
}

enum class TodayStatus { Normal, NoSemesterConfig, SemesterEnded, Vacation }

@Immutable
sealed class TodayUiState {
    data object Loading : TodayUiState()
    @Immutable
    data class Success(
        val courses: List<CourseDisplayModel>,
        val weekIndex: Int,
        val today: LocalDate,
        val status: TodayStatus,
        val startDate: LocalDate?,
        val totalWeeks: Int,
        val firstDayOfWeek: Int
    ) : TodayUiState()
}