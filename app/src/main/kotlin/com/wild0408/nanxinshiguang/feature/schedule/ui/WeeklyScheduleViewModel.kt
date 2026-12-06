package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableConfig
import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsModel
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamMapper
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridStyle
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import com.wild0408.nanxinshiguang.feature.settings.data.StyleSettingsRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.TimeScheduleRepository
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed.Companion.toComposedStyle
import com.wild0408.nanxinshiguang.data.model.schedule_style.ScheduleModeProto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import com.wild0408.nanxinshiguang.core.common.WeeklyStartupSnapshot
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.sync.AppStartupPreloader
import kotlinx.coroutines.delay

private const val TAG = "WeeklyScheduleViewModel"

/**
 * 课表展示块：封装单次或冲突课程
 * startSection/endSection：逻辑节次偏移量（0.0 代表网格最顶端：第一节课顶部 / 或者是24小时模式下的 00:00）
 */
@Immutable
data class MergedCourseBlock(
    val day: Int,
    val startSection: Float,
    val endSection: Float,
    val courses: List<CourseWithWeeks>,
    val needsProportionalRendering: Boolean = false,
    val isVisualDemoted: Boolean = false,
    val nonActiveRanges: List<Pair<Float, Float>> = emptyList(),
    val clusterCourses: List<CourseWithWeeks> = emptyList()
)

@Immutable
data class WeeklyScheduleUiState(
    val style: ScheduleGridStyle = ScheduleGridStyle(),
    val showWeekends: Boolean = false,
    val totalWeeks: Int = 20,
    val timeSlots: List<TimeSlot> = emptyList(),
    val courseCache: Map<String, List<MergedCourseBlock>> = emptyMap(),
    val currentMergedCourses: List<MergedCourseBlock> = emptyList(),
    val isSemesterSet: Boolean = false,
    val semesterStartDate: LocalDate? = null,
    val firstDayOfWeek: Int = DayOfWeek.MONDAY.isoDayNumber,
    val weekIndexInPager: Int? = null,
    val currentWeekNumber: Int? = null,
    val pagerMondayDate: LocalDate = getTodayLocalDate().startOfWeek(DayOfWeek.MONDAY),
    val currentSectionIndex: Int = -1,
    val daysUntilStart: Long = 0,
    val floatingCourse: CourseWithWeeks? = null,
    val floatingSourceWeek: Int? = null,
    val wallpaperDimAlpha: Float = 0.22f,
    val wallpaperBlurDp: Float = 0f,
    val examRecordsByCourseId: Map<String, ExamRecord> = emptyMap(),
)

sealed interface PasteResult {
    data class Success(val hasOverlap: Boolean) : PasteResult
    data object OutsideSemester : PasteResult
    data object NoCourseTable : PasteResult
    data object InvalidTarget : PasteResult
    data class Failure(val message: String) : PasteResult
}

/**
 * 规范化课程坐标的中间对象
 */
private data class NormalizedCourse(
    val raw: CourseWithWeeks,
    val start: Float,
    val end: Float
)

/**
 * 辅助函数：获取当前系统时区的当前日期
 */
private fun getTodayLocalDate(): LocalDate {
    return Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
}

/**
 * 辅助函数：获取当前系统时区的当前时间
 */
private fun getCurrentLocalTime(): LocalTime {
    return Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time
}

/**
 * 辅助扩展：计算当前日期所在周的起始日期（周一/周日等）
 */
private fun LocalDate.startOfWeek(firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): LocalDate {
    val dayOfWeek = this.dayOfWeek.isoDayNumber
    val targetIso = firstDayOfWeek.isoDayNumber
    val diff = (dayOfWeek - targetIso + 7) % 7
    return this.minus(diff, DateTimeUnit.DAY)
}

/**
 * 辅助函数：格式化 LocalTime 为 HH:mm 格式
 */
private fun LocalTime.formatToHHmm(): String {
    val hourStr = hour.toString().padStart(2, '0')
    val minuteStr = minute.toString().padStart(2, '0')
    return "$hourStr:$minuteStr"
}

@OptIn(ExperimentalUuidApi::class, ExperimentalCoroutinesApi::class)
@KoinViewModel
class WeeklyScheduleViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val courseTableRepository: CourseTableRepository,
    private val timeScheduleRepository: TimeScheduleRepository,
    private val styleSettingsRepository: StyleSettingsRepository,
    private val examScheduleRepository: ExamScheduleRepository,
    private val startupPreloader: AppStartupPreloader,
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialWeeklyState(startupPreloader.initialWeeklySnapshot))
    val uiState: StateFlow<WeeklyScheduleUiState> = _uiState.asStateFlow()

    private val _pagerMondayDate = MutableStateFlow(
        startupPreloader.initialWeeklySnapshot?.let { snap ->
            val firstDow = DayOfWeek(snap.config?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber)
            snap.today.startOfWeek(firstDow)
        } ?: getTodayLocalDate().startOfWeek(DayOfWeek.MONDAY)
    )

    private val appSettingsFlow = appSettingsRepository.getAppSettings().distinctUntilChanged()
    private val styleFlow = styleSettingsRepository.styleFlow.distinctUntilChanged()

    private val courseTableConfigFlow = appSettingsFlow.flatMapLatest { settings ->
        val tableId = settings.currentCourseTableId
        if (tableId.isNotEmpty()) {
            appSettingsRepository.getCourseTableConfigFlow(tableId)
        } else {
            flowOf(null)
        }
    }.distinctUntilChanged()

    // 固定按当前日期订阅作息时间表，不随翻页重建 Room 流
    private val timeSlotsFlow = appSettingsFlow
        .map { it.currentCourseTableId }
        .distinctUntilChanged()
        .flatMapLatest { tableId ->
            if (tableId.isNotEmpty()) {
                timeScheduleRepository.observeEffectiveTimeSlots(tableId, getTodayLocalDate())
            } else {
                flowOf(emptyList())
            }
        }.distinctUntilChanged()

    // 一次性订阅当前课表全部课程，避免翻页时反复销毁/重建 Room 流
    private val allCoursesFlow = appSettingsFlow
        .map { it.currentCourseTableId }
        .distinctUntilChanged()
        .flatMapLatest { tableId ->
            if (tableId.isNotEmpty()) {
                courseTableRepository.getCoursesWithWeeksByTableId(tableId)
            } else {
                flowOf(emptyList())
            }
        }.distinctUntilChanged()

    private fun buildInitialWeeklyState(snap: WeeklyStartupSnapshot?): WeeklyScheduleUiState {
        if (snap == null) return WeeklyScheduleUiState()
        val config = snap.config
        val firstDayOfWeekInt = config?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber
        val firstDow = DayOfWeek(firstDayOfWeekInt)
        val totalWeeks = config?.semesterTotalWeeks ?: 20
        val startDate = config?.semesterStartDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val mondayDate = snap.today.startOfWeek(firstDow)
        val currentWeek = snap.currentWeek
        val cache = HashMap<String, List<MergedCourseBlock>>(1)
        if (startDate != null && currentWeek != null && currentWeek in 1..totalWeeks) {
            val weekCourses = if (snap.settings.showNonCurrentWeekCourses) {
                snap.allCourses.filter { cw -> cw.weeks.any { it.weekNumber >= currentWeek } }
            } else {
                snap.allCourses.filter { cw -> cw.weeks.any { it.weekNumber == currentWeek } }
            }
            if (weekCourses.isNotEmpty()) {
                val mode = snap.style.toComposedStyle().scheduleMode
                cache[mondayDate.toString()] = mergeCourses(weekCourses, snap.timeSlots, currentWeek, mode)
            }
        }
        val currentMerged = cache[mondayDate.toString()].orEmpty()
        val daysUntilStart = if (startDate != null && snap.today < startDate) {
            snap.today.daysUntil(startDate).toLong()
        } else 0L
        return WeeklyScheduleUiState(
            style = snap.style,
            showWeekends = config?.showWeekends ?: false,
            totalWeeks = totalWeeks,
            timeSlots = snap.timeSlots,
            courseCache = cache,
            currentMergedCourses = currentMerged,
            isSemesterSet = startDate != null,
            semesterStartDate = startDate,
            firstDayOfWeek = firstDayOfWeekInt,
            weekIndexInPager = currentWeek,
            currentWeekNumber = currentWeek,
            pagerMondayDate = mondayDate,
            currentSectionIndex = calculateCurrentSectionIndex(snap.timeSlots),
            daysUntilStart = daysUntilStart,
            wallpaperDimAlpha = snap.settings.wallpaperDimAlpha,
            wallpaperBlurDp = snap.settings.wallpaperBlurDp,
        )
    }

    private val examListFlow = examScheduleRepository.state
        .map { it.snapshot?.exams.orEmpty() }
        .distinctUntilChanged()

    // 整学期全周内存缓存：仅在课程/考试/配置/作息/样式变化时在后台线程一次性计算 1..totalWeeks 及额外考试周
    private val fullSemesterCourseCacheFlow = combine(
        combine(allCoursesFlow, examListFlow) { courses, exams -> courses to exams },
        appSettingsFlow,
        courseTableConfigFlow,
        styleFlow,
        timeSlotsFlow,
    ) { (allCourses, exams), settings, config, style, timeSlots ->
        val tableId = settings.currentCourseTableId
        val firstDayOfWeekInt = config?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber
        val firstDow = DayOfWeek(firstDayOfWeekInt)
        val mode = style.toComposedStyle().scheduleMode
        val showNonCurrent = settings.showNonCurrentWeekCourses
        val examsByMonday = if (settings.showExamsInSchedule) {
            ScheduleExamMapper.examsByWeekMonday(exams, firstDow)
        } else {
            emptyMap()
        }

        val cache = HashMap<String, List<MergedCourseBlock>>()
        val coveredMondays = HashSet<LocalDate>()

        if (config != null && tableId.isNotEmpty()) {
            val startDate = config.semesterStartDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (startDate != null) {
                val week1Start = startDate.startOfWeek(firstDow)
                val totalWeeks = config.semesterTotalWeeks.coerceAtLeast(1)

                for (weekNum in 1..totalWeeks) {
                    val weekStartDate = week1Start.plus(weekNum - 1, DateTimeUnit.WEEK)
                    coveredMondays.add(weekStartDate)
                    val weekCourses = if (showNonCurrent) {
                        allCourses.filter { cw -> cw.weeks.any { it.weekNumber >= weekNum } }
                    } else {
                        allCourses.filter { cw -> cw.weeks.any { it.weekNumber == weekNum } }
                    }
                    val weekExamCourses = examsByMonday[weekStartDate].orEmpty().mapNotNull { exam ->
                        ScheduleExamMapper.toVirtualCourseWithWeeks(exam, tableId, weekNumber = weekNum)
                    }
                    val combined = if (weekExamCourses.isEmpty()) weekCourses else weekCourses + weekExamCourses
                    if (combined.isNotEmpty()) {
                        cache[weekStartDate.toString()] = mergeCourses(combined, timeSlots, weekNum, mode)
                    }
                }
            }
        }

        if (examsByMonday.isNotEmpty()) {
            for ((examMonday, weekExams) in examsByMonday) {
                if (examMonday in coveredMondays) continue
                val weekExamCourses = weekExams.mapNotNull { exam ->
                    ScheduleExamMapper.toVirtualCourseWithWeeks(exam, tableId, weekNumber = 0)
                }
                if (weekExamCourses.isNotEmpty()) {
                    cache[examMonday.toString()] = mergeCourses(weekExamCourses, timeSlots, 0, mode)
                }
            }
        }

        cache
    }.flowOn(Dispatchers.Default)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            delay(800)
            combine(allCoursesFlow, styleFlow) { courses, style ->
                courses to style
            }.collect { (courses, style) ->
                fixInvalidCourseColors(courses, style)
            }
        }

        viewModelScope.launch {
            val configAndTimeFlow = combine(
                appSettingsFlow,
                courseTableConfigFlow,
                styleFlow,
                _pagerMondayDate
            ) { settings, config, style, mondayDate ->
                ScheduleConfigPackage(settings, config, style, mondayDate)
            }

            combine(
                configAndTimeFlow,
                fullSemesterCourseCacheFlow,
                timeSlotsFlow,
                examListFlow,
            ) { configPkg, cache, timeSlots, exams ->
                val config = configPkg.config
                val startDate = config?.semesterStartDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val firstDayOfWeekInt = config?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber
                val totalWeeks = config?.semesterTotalWeeks ?: 20
                val today = getTodayLocalDate()

                val currentWeekNum = appSettingsRepository.getWeekIndexAtDate(
                    targetDate = today,
                    startDateStr = config?.semesterStartDate,
                    firstDayOfWeekInt = firstDayOfWeekInt
                )

                val weekIndex = appSettingsRepository.getWeekIndexAtDate(
                    targetDate = configPkg.mondayDate,
                    startDateStr = config?.semesterStartDate,
                    firstDayOfWeekInt = firstDayOfWeekInt
                )

                val currentSectionIndex = calculateCurrentSectionIndex(timeSlots)

                val daysUntil = if (startDate != null && today < startDate) {
                    today.daysUntil(startDate).toLong()
                } else 0L

                val examRecordsByCourseId = if (configPkg.settings.showExamsInSchedule) {
                    exams.associateBy { "${ScheduleExamMapper.EXAM_COURSE_ID_PREFIX}${it.id}" }
                } else {
                    emptyMap()
                }

                val previousState = _uiState.value

                WeeklyScheduleUiState(
                    style = configPkg.style,
                    showWeekends = config?.showWeekends ?: false,
                    totalWeeks = totalWeeks,
                    courseCache = cache,
                    currentMergedCourses = cache[configPkg.mondayDate.toString()] ?: emptyList(),
                    timeSlots = timeSlots,
                    isSemesterSet = startDate != null,
                    semesterStartDate = startDate,
                    firstDayOfWeek = firstDayOfWeekInt,
                    weekIndexInPager = weekIndex,
                    currentWeekNumber = currentWeekNum,
                    pagerMondayDate = configPkg.mondayDate,
                    currentSectionIndex = currentSectionIndex,
                    daysUntilStart = daysUntil,
                    floatingCourse = previousState.floatingCourse,
                    floatingSourceWeek = previousState.floatingSourceWeek,
                    wallpaperDimAlpha = configPkg.settings.wallpaperDimAlpha,
                    wallpaperBlurDp = configPkg.settings.wallpaperBlurDp,
                    examRecordsByCourseId = examRecordsByCourseId,
                )
            }.collect { _uiState.value = it }
        }
    }

    private fun calculateCurrentSectionIndex(timeSlots: List<TimeSlot>): Int {
        if (timeSlots.isEmpty()) return -1
        val now = getCurrentLocalTime()
        val currentMinutes = now.hour * 60 + now.minute

        timeSlots.forEachIndexed { index, slot ->
            val startParts = slot.startTime.split(":")
            val endParts = slot.endTime.split(":")

            if (startParts.size == 2 && endParts.size == 2) {
                val startMinutes = startParts[0].toInt() * 60 + startParts[1].toInt()
                val endMinutes = endParts[0].toInt() * 60 + endParts[1].toInt()

                if (currentMinutes in startMinutes until endMinutes) {
                    return index + 1
                }
            }
        }
        return -1
    }

    fun updatePagerDate(newDate: LocalDate) = _pagerMondayDate.update { newDate }

    fun switchCourseTable(tableId: String) {
        viewModelScope.launch {
            val currentSettings = appSettingsRepository.getAppSettingsOnce()
            val newSettings = currentSettings.copy(currentCourseTableId = tableId)
            appSettingsRepository.insertOrUpdateAppSettings(newSettings)
        }
    }

    private fun fixInvalidCourseColors(courses: List<CourseWithWeeks>, style: ScheduleGridStyle) {
        viewModelScope.launch {
            val validRange = style.courseColorMaps.indices
            courses.forEach { cw ->
                if (cw.course.colorInt !in validRange) {
                    courseTableRepository.updateCourseColor(cw.course.id, style.generateRandomColorIndex())
                }
            }
        }
    }

    /** Copies a course's display data into one target week without touching the source course. */
    fun pasteCourseToSlot(
        source: CourseWithWeeks,
        targetWeek: Int,
        targetDay: Int,
        targetSection: Float,
        mode: ScheduleModeProto,
        onComplete: (PasteResult) -> Unit = {},
    ) {
        if (ScheduleExamMapper.isExamCourseId(source.course.id)) {
            onComplete(PasteResult.InvalidTarget)
            return
        }
        viewModelScope.launch {
            val result = try {
                val state = _uiState.value
                if (targetWeek !in 1..state.totalWeeks) {
                    PasteResult.OutsideSemester
                } else if (targetDay !in 1..7) {
                    PasteResult.InvalidTarget
                } else {
                    val tableId = appSettingsRepository.getAppSettingsOnce().currentCourseTableId
                    if (tableId.isBlank()) {
                        PasteResult.NoCourseTable
                    } else {
                        val original = source.course
                        val pasted = when (mode) {
                            ScheduleModeProto.SECTION_MODE -> {
                                val slotCount = state.timeSlots.size
                                if (slotCount <= 0) {
                                    PasteResult.InvalidTarget
                                } else {
                                    val originalStart = original.startSection ?: 1
                                    val originalEnd = original.endSection ?: originalStart
                                    val duration = (originalEnd - originalStart + 1).coerceAtLeast(1)
                                    val newStart = targetSection.toInt().coerceIn(1, slotCount)
                                    val newEnd = (newStart + duration - 1).coerceAtMost(slotCount)
                                    val newCourse = original.copy(
                                        id = Uuid.random().toString(),
                                        courseTableId = tableId,
                                        day = targetDay,
                                        startSection = newStart,
                                        endSection = newEnd,
                                        isCustomTime = false,
                                        customStartTime = null,
                                        customEndTime = null,
                                    )
                                    val interval = newCourse.toOverlapInterval(state.timeSlots, mode)
                                    val overlap = findOverlap(tableId, targetDay, targetWeek, interval, state.timeSlots, mode)
                                    courseTableRepository.upsertCourse(newCourse, listOf(targetWeek))
                                    PasteResult.Success(overlap)
                                }
                            }
                            ScheduleModeProto.TIME_24H_MODE -> {
                                val sourceStart = original.customStartTime?.let(LocalTime::parse)
                                    ?: original.startSection?.let { section -> state.timeSlots.find { it.number == section }?.startTime?.let(LocalTime::parse) }
                                    ?: LocalTime(8, 0)
                                val sourceEnd = original.customEndTime?.let(LocalTime::parse)
                                    ?: original.endSection?.let { section -> state.timeSlots.find { it.number == section }?.endTime?.let(LocalTime::parse) }
                                    ?: LocalTime(9, 0)
                                val rawDuration = sourceEnd.toSecondOfDay() - sourceStart.toSecondOfDay()
                                val durationMinutes = (if (rawDuration <= 0) rawDuration + 24 * 60 * 60 else rawDuration).div(60).coerceAtLeast(15)
                                val startMinutes = (targetSection * 60f).toInt().coerceIn(0, 1439)
                                val endMinutes = (startMinutes + durationMinutes).coerceAtMost(1439)
                                val newStart = LocalTime(startMinutes / 60, startMinutes % 60)
                                val newEnd = LocalTime(endMinutes / 60, endMinutes % 60)
                                val newCourse = original.copy(
                                    id = Uuid.random().toString(),
                                    courseTableId = tableId,
                                    day = targetDay,
                                    startSection = (newStart.hour + 1).coerceIn(1, 24),
                                    endSection = (if (newEnd.minute > 0) newEnd.hour + 1 else newEnd.hour).coerceIn(1, 24),
                                    isCustomTime = true,
                                    customStartTime = newStart.formatToHHmm(),
                                    customEndTime = newEnd.formatToHHmm(),
                                )
                                val interval = newCourse.toOverlapInterval(state.timeSlots, mode)
                                val overlap = findOverlap(tableId, targetDay, targetWeek, interval, state.timeSlots, mode)
                                courseTableRepository.upsertCourse(newCourse, listOf(targetWeek))
                                PasteResult.Success(overlap)
                            }
                        }
                        pasted
                    }
                }
            } catch (error: Exception) {
                PasteResult.Failure(error.message.orEmpty())
            }
            onComplete(result)
        }
    }

    private suspend fun findOverlap(
        tableId: String,
        targetDay: Int,
        targetWeek: Int,
        pastedInterval: Pair<Int, Int>?,
        timeSlots: List<TimeSlot>,
        mode: ScheduleModeProto,
    ): Boolean {
        if (pastedInterval == null) return false
        return courseTableRepository.getCoursesWithWeeksByTableId(tableId).firstOrNull().orEmpty()
            .asSequence()
            .filter { candidate -> candidate.course.day == targetDay && candidate.weeks.any { it.weekNumber == targetWeek } }
            .mapNotNull { it.course.toOverlapInterval(timeSlots, mode) }
            .any { existing -> existing.first < pastedInterval.second && existing.second > pastedInterval.first }
    }

    private fun Course.toOverlapInterval(timeSlots: List<TimeSlot>, mode: ScheduleModeProto): Pair<Int, Int>? {
        if (mode == ScheduleModeProto.SECTION_MODE && !isCustomTime) {
            val start = startSection ?: return null
            val end = endSection ?: return null
            return (start - 1) * 1000 to end * 1000
        }
        val startTime = customStartTime?.let(LocalTime::parse)
            ?: startSection?.let { section -> timeSlots.find { it.number == section }?.startTime?.let(LocalTime::parse) }
            ?: return null
        val endTime = customEndTime?.let(LocalTime::parse)
            ?: endSection?.let { section -> timeSlots.find { it.number == section }?.endTime?.let(LocalTime::parse) }
            ?: return null
        val start = if (mode == ScheduleModeProto.TIME_24H_MODE) startTime.toSecondOfDay() / 60 else ((timeToGridScale(startTime, timeSlots, mode) - 1f) * 1000).toInt()
        val end = if (mode == ScheduleModeProto.TIME_24H_MODE) {
            val endMinutes = endTime.toSecondOfDay() / 60
            maxOf(endMinutes, start + 1)
        } else ((timeToGridScale(endTime, timeSlots, mode) - 1f) * 1000).toInt()
        return start to maxOf(end, start + 1)
    }

    /**
     * 核心统一时间换算器：将任意 [LocalTime] 转化为网格上的 Float 纵坐标
     * @return 距离网格最顶部的浮点偏置量（1.0f 代表第 1 个格子的顶部起点）
     */
    private fun timeToGridScale(
        time: LocalTime,
        timeSlots: List<TimeSlot>,
        mode: ScheduleModeProto
    ): Float {
        return when (mode) {
            ScheduleModeProto.TIME_24H_MODE -> {
                val currentMinutes = time.hour * 60 + time.minute
                val hourOffset = currentMinutes.toFloat() / 60f
                1.0f + hourOffset
            }
            ScheduleModeProto.SECTION_MODE -> {
                if (timeSlots.isEmpty()) return 1.0f
                val sortedSlots = timeSlots.sortedBy { it.number }

                val firstSlotStart = LocalTime.parse(sortedSlots.first().startTime)
                val lastSlotEnd = LocalTime.parse(sortedSlots.last().endTime)

                if (time <= firstSlotStart) return 1.0f
                if (time >= lastSlotEnd) return (sortedSlots.size + 1).toFloat()

                val currentSlot = sortedSlots.find {
                    val s = LocalTime.parse(it.startTime)
                    val e = LocalTime.parse(it.endTime)
                    time in s..e
                }

                if (currentSlot != null) {
                    val sTime = LocalTime.parse(currentSlot.startTime)
                    val eTime = LocalTime.parse(currentSlot.endTime)
                    val duration = (eTime.toSecondOfDay() - sTime.toSecondOfDay()) / 60
                    val safeDuration = if (duration <= 0) 1 else duration
                    val elapsedMinutes = (time.toSecondOfDay() - sTime.toSecondOfDay()) / 60
                    return currentSlot.number.toFloat() + (elapsedMinutes.toFloat() / safeDuration)
                }

                val nextSlot = sortedSlots.find { LocalTime.parse(it.startTime) > time }
                nextSlot?.number?.toFloat() ?: (sortedSlots.size + 1).toFloat()
            }
        }
    }

    /**
     * 反向坐标时间换算器
     * 将 Layout 的浮点偏移量 (0f..maxSection) 完美逆向转换为真实的物理 LocalTime
     */
    private fun gridScaleToTime(
        gridSection: Float,
        timeSlots: List<TimeSlot>,
        mode: ScheduleModeProto
    ): LocalTime {
        return when (mode) {
            ScheduleModeProto.TIME_24H_MODE -> {
                val totalMinutes = (gridSection * 60f).toInt().coerceIn(0, 24 * 60 - 1)
                val hour = totalMinutes / 60
                val minute = totalMinutes % 60
                LocalTime(hour, minute)
            }
            ScheduleModeProto.SECTION_MODE -> {
                if (timeSlots.isEmpty()) return LocalTime(8, 0)
                val sortedSlots = timeSlots.sortedBy { it.number }

                val targetScale = gridSection + 1.0f
                val integerPart = targetScale.toInt()
                val fraction = targetScale - integerPart

                val matchedSlot = sortedSlots.find { it.number == integerPart }
                if (matchedSlot != null) {
                    val sTime = LocalTime.parse(matchedSlot.startTime)
                    val eTime = LocalTime.parse(matchedSlot.endTime)
                    val totalDuration = (eTime.toSecondOfDay() - sTime.toSecondOfDay()) / 60
                    val addedMinutes = (fraction * totalDuration).toInt()
                    val totalSeconds = sTime.toSecondOfDay() + addedMinutes * 60
                    val finalHour = (totalSeconds / 3600) % 24
                    val finalMinute = (totalSeconds % 3600) / 60
                    LocalTime(finalHour, finalMinute)
                } else {
                    if (integerPart < sortedSlots.first().number) {
                        LocalTime.parse(sortedSlots.first().startTime)
                    } else {
                        LocalTime.parse(sortedSlots.last().endTime)
                    }
                }
            }
        }
    }

    /**
     * 进入跨周移动暂存状态
     */
    fun enterFloatingMode(course: CourseWithWeeks, sourceWeek: Int) {
        if (ScheduleExamMapper.isExamCourseId(course.course.id)) return
        _uiState.update {
            it.copy(
                floatingCourse = course,
                floatingSourceWeek = sourceWeek
            )
        }
    }

    /**
     * 全清空或取消挂起队列
     */
    fun exitFloatingMode() {
        _uiState.update {
            it.copy(
                floatingCourse = null,
                floatingSourceWeek = null
            )
        }
    }

    /**
     * 配合跨周结算的最终持久化落地更新
     */
    fun updateCourseTimeByFloatingGesture(
        targetWeek: Int,
        targetDay: Int,
        startSection: Float,
        endSection: Float,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val state = _uiState.value
                val courseWrapper = state.floatingCourse ?: return@launch
                if (ScheduleExamMapper.isExamCourseId(courseWrapper.course.id)) return@launch
                val sourceWeek = state.floatingSourceWeek ?: return@launch
                val mode = state.style.toComposedStyle().scheduleMode
                val slots = state.timeSlots

                val currentSettings = appSettingsRepository.getAppSettingsOnce()
                val tableId = currentSettings.currentCourseTableId
                if (tableId.isBlank()) return@launch

                val originalCourse = courseWrapper.course

                val updatedCourseForTime = if (mode == ScheduleModeProto.TIME_24H_MODE) {
                    val baseStartTime = gridScaleToTime(startSection, slots, mode)
                    val origStart = LocalTime.parse(originalCourse.customStartTime ?: "08:00")
                    val origEnd = LocalTime.parse(originalCourse.customEndTime ?: "09:00")
                    val originalDurationMinutes = ((origEnd.toSecondOfDay() - origStart.toSecondOfDay()) / 60).coerceAtLeast(1)
                    val newStartTime = baseStartTime
                    val startMinutesFromMidnight = newStartTime.hour * 60 + newStartTime.minute
                    val rawEndMinutes = startMinutesFromMidnight + originalDurationMinutes

                    val (finalEndTime, isTruncatedToMidnight) = if (rawEndMinutes >= 1440) {
                        LocalTime(23, 59) to true
                    } else {
                        val endSec = (newStartTime.toSecondOfDay() + originalDurationMinutes * 60) % (24 * 3600)
                        LocalTime(endSec / 3600, (endSec % 3600) / 60) to false
                    }
                    val calcStartSection = newStartTime.hour + 1

                    val finalEndSection = if (isTruncatedToMidnight) {
                        24
                    } else {
                        val calcEndSection = if (finalEndTime.minute > 0) finalEndTime.hour + 1 else finalEndTime.hour
                        if (calcEndSection == 0) 24 else calcEndSection
                    }

                    originalCourse.copy(
                        day = targetDay,
                        isCustomTime = true,
                        customStartTime = newStartTime.formatToHHmm(),
                        customEndTime = finalEndTime.formatToHHmm(),
                        startSection = calcStartSection.coerceIn(1, 24),
                        endSection = finalEndSection.coerceIn(1, 24)
                    )
                } else {
                    val newStartSection = startSection.toInt().coerceIn(1, slots.size)
                    val newEndSection = endSection.toInt().coerceIn(1, slots.size)
                    if (newStartSection > newEndSection) return@launch

                    originalCourse.copy(
                        day = targetDay,
                        isCustomTime = false,
                        customStartTime = null,
                        customEndTime = null,
                        startSection = newStartSection,
                        endSection = newEndSection
                    )
                }

                val isNoPositionChange = originalCourse.day == updatedCourseForTime.day &&
                        originalCourse.startSection == updatedCourseForTime.startSection &&
                        originalCourse.endSection == updatedCourseForTime.endSection &&
                        originalCourse.customStartTime == updatedCourseForTime.customStartTime &&
                        originalCourse.customEndTime == updatedCourseForTime.customEndTime

                if (sourceWeek == targetWeek && isNoPositionChange) {
                    return@launch
                }

                val isSingleWeek = courseWrapper.weeks.size <= 1

                if (isSingleWeek) {
                    val weekNumbers = listOf(targetWeek)
                    courseTableRepository.upsertCourse(updatedCourseForTime, weekNumbers)
                } else {
                    val remainingWeeks = courseWrapper.weeks
                        .map { it.weekNumber }
                        .filter { it != sourceWeek }
                    courseTableRepository.upsertCourse(originalCourse, remainingWeeks)

                    val clonedNewId = Uuid.random().toString()
                    val finalClonedCourse = updatedCourseForTime.copy(id = clonedNewId)
                    courseTableRepository.upsertCourse(finalClonedCourse, listOf(targetWeek))
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "浮动手势调整课程时间失败", e)
            } finally {
                _uiState.update {
                    it.copy(
                        floatingCourse = null,
                        floatingSourceWeek = null
                    )
                }
                onComplete()
            }
        }
    }

    /**
     * 统一持久化调度手势调课方法（拆分并更新单周/多周周次逻辑）
     */
    fun updateCourseTimeByGesture(
        courseId: String,
        targetDay: Int,
        startSection: Float,
        endSection: Float,
        onComplete: () -> Unit = {}
    ) {
        if (ScheduleExamMapper.isExamCourseId(courseId)) return
        viewModelScope.launch {
            try {
                val state = _uiState.value
                val mode = state.style.toComposedStyle().scheduleMode
                val slots = state.timeSlots
                val currentWeek = state.weekIndexInPager ?: state.currentWeekNumber ?: return@launch

                val currentSettings = appSettingsRepository.getAppSettingsOnce()
                val tableId = currentSettings.currentCourseTableId
                if (tableId.isBlank()) return@launch

                val allCoursesWithWeeks = courseTableRepository.getCoursesWithWeeksByTableId(tableId).firstOrNull() ?: return@launch
                val targetWrapper = allCoursesWithWeeks.find { it.course.id == courseId } ?: return@launch
                val originalCourse = targetWrapper.course

                val updatedCourseForTime = if (mode == ScheduleModeProto.TIME_24H_MODE) {
                    val newStartTime = gridScaleToTime(startSection, slots, mode)
                    val newEndTime = gridScaleToTime(endSection, slots, mode)

                    originalCourse.copy(
                        day = targetDay,
                        isCustomTime = true,
                        customStartTime = newStartTime.formatToHHmm(),
                        customEndTime = newEndTime.formatToHHmm(),
                        startSection = (startSection.toInt() + 1).coerceIn(1, 24),
                        endSection = (endSection.toInt() + 1).coerceIn(1, 24)
                    )
                } else {
                    val newStartSection = (startSection.toInt() + 1).coerceIn(1, slots.size)
                    val newEndSection = endSection.toInt().coerceIn(1, slots.size)
                    if (newStartSection > newEndSection) return@launch

                    originalCourse.copy(
                        day = targetDay,
                        isCustomTime = false,
                        customStartTime = null,
                        customEndTime = null,
                        startSection = newStartSection,
                        endSection = newEndSection
                    )
                }
                val isNoPositionChange = originalCourse.day == updatedCourseForTime.day &&
                        originalCourse.startSection == updatedCourseForTime.startSection &&
                        originalCourse.endSection == updatedCourseForTime.endSection &&
                        originalCourse.customStartTime == updatedCourseForTime.customStartTime &&
                        originalCourse.customEndTime == updatedCourseForTime.customEndTime

                if (isNoPositionChange) {
                    return@launch
                }

                val isSingleWeek = targetWrapper.weeks.size <= 1

                if (isSingleWeek) {
                    val weekNumbers = targetWrapper.weeks.map { it.weekNumber }
                    courseTableRepository.upsertCourse(updatedCourseForTime, weekNumbers)
                } else {
                    val remainingWeeks = targetWrapper.weeks
                        .map { it.weekNumber }
                        .filter { it != currentWeek }
                    courseTableRepository.upsertCourse(originalCourse, remainingWeeks)

                    val clonedNewId = Uuid.random().toString()
                    val finalClonedCourse = updatedCourseForTime.copy(id = clonedNewId)
                    courseTableRepository.upsertCourse(finalClonedCourse, listOf(currentWeek))
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "手势调整课程时间失败", e)
            } finally {
                onComplete()
            }
        }
    }

    /**
     * 无损展平排版调度引擎保持原有完美逻辑
     */
    fun mergeCourses(
        courses: List<CourseWithWeeks>,
        timeSlots: List<TimeSlot>,
        currentWeek: Int,
        mode: ScheduleModeProto = ScheduleModeProto.SECTION_MODE
    ): List<MergedCourseBlock> {
        if (timeSlots.isEmpty() && mode == ScheduleModeProto.SECTION_MODE) return emptyList()

        val maxSection = if (mode == ScheduleModeProto.TIME_24H_MODE) 24f else timeSlots.size.toFloat()
        val limit = maxSection + 1.0f
        val minSafeHeight = if (mode == ScheduleModeProto.TIME_24H_MODE) 0.0f else 0.3f

        val normalizedList = courses.mapNotNull { cw ->
            try {
                val c = cw.course

                val (sTime, eTime) = if (c.isCustomTime) {
                    LocalTime.parse(c.customStartTime ?: return@mapNotNull null) to
                            LocalTime.parse(c.customEndTime ?: return@mapNotNull null)
                } else {
                    val startSlot = timeSlots.find { it.number == c.startSection } ?: return@mapNotNull null
                    val endSlot = timeSlots.find { it.number == c.endSection } ?: return@mapNotNull null
                    LocalTime.parse(startSlot.startTime) to LocalTime.parse(endSlot.endTime)
                }

                val s = timeToGridScale(sTime, timeSlots, mode)
                val e = timeToGridScale(eTime, timeSlots, mode)

                var finalStart = s
                var finalEnd = e
                if (finalStart >= limit) {
                    finalEnd = limit
                    finalStart = limit - minSafeHeight
                } else if (finalEnd <= 1.0f) {
                    finalStart = 1.0f
                    finalEnd = 1.0f + minSafeHeight
                }

                if (finalEnd - finalStart < minSafeHeight) {
                    if (finalEnd + minSafeHeight <= limit) {
                        finalEnd = finalStart + minSafeHeight
                    } else {
                        finalStart = finalEnd - minSafeHeight
                    }
                }

                NormalizedCourse(cw, finalStart.coerceIn(1.0f, limit - 0.1f), finalEnd.coerceIn(1.0f + 0.1f, limit))
            } catch (e: Exception) { null }
        }

        val result = mutableListOf<MergedCourseBlock>()

        normalizedList.groupBy { it.raw.course.day }.forEach { (day, dailyCourses) ->
            if (dailyCourses.isEmpty()) return@forEach

            val sorted = dailyCourses.sortedWith(
                compareBy<NormalizedCourse> { it.start }
                    .thenByDescending { ScheduleExamMapper.isExamCourseId(it.raw.course.id) }
                    .thenByDescending { it.end - it.start }
            )

            val currentClusters = mutableListOf<MutableList<NormalizedCourse>>()

            for (item in sorted) {
                val targetCluster = currentClusters.find { cluster ->
                    cluster.any { existing ->
                        item.start < existing.end - 0.01f && item.end > existing.start + 0.01f
                    }
                }
                if (targetCluster != null) {
                    targetCluster.add(item)
                } else {
                    currentClusters.add(mutableListOf(item))
                }
            }

            for (cluster in currentClusters) {
                val columnEnds = mutableListOf<Float>()
                val itemToColumnIndex = mutableMapOf<NormalizedCourse, Int>()

                for (item in cluster) {
                    var assignedIndex = -1
                    for (i in columnEnds.indices) {
                        if (columnEnds[i] <= item.start + 0.01f) {
                            assignedIndex = i
                            columnEnds[i] = item.end
                            break
                        }
                    }
                    if (assignedIndex == -1) {
                        columnEnds.add(item.end)
                        assignedIndex = columnEnds.size - 1
                    }
                    itemToColumnIndex[item] = assignedIndex
                }

                val sortedClusterCourses = cluster.sortedWith(
                    compareByDescending<NormalizedCourse> { ScheduleExamMapper.isExamCourseId(it.raw.course.id) }
                        .thenBy { it.start }
                        .thenBy { itemToColumnIndex[it] ?: 0 }
                ).map { it.raw }

                val totalSubColumns = columnEnds.size

                for (item in cluster) {
                    val cw = item.raw
                    val isExam = ScheduleExamMapper.isExamCourseId(cw.course.id)
                    val isCurrentWeekActive = isExam || cw.weeks.any { it.weekNumber == currentWeek }
                    val myColumnIndex = itemToColumnIndex[item] ?: 0

                    result.add(
                        MergedCourseBlock(
                            day = day,
                            startSection = (item.start - 1f).coerceIn(0f, maxSection),
                            endSection = (item.end - 1f).coerceIn(0f, maxSection),
                            courses = listOf(cw),
                            needsProportionalRendering = (mode == ScheduleModeProto.TIME_24H_MODE) || cw.course.isCustomTime,
                            isVisualDemoted = !isCurrentWeekActive,
                            nonActiveRanges = listOf(myColumnIndex.toFloat() to totalSubColumns.toFloat()),
                            clusterCourses = sortedClusterCourses
                        )
                    )
                }
            }
        }
        return result
    }
}

private data class ScheduleConfigPackage(
    val settings: AppSettingsModel,
    val config: CourseTableConfig?,
    val style: ScheduleGridStyle,
    val mondayDate: LocalDate
)
