package com.wild0408.nanxinshiguang.tool

import com.wild0408.nanxinshiguang.data.db.main.CourseTableConfig
import com.wild0408.nanxinshiguang.data.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.data.db.main.TimeSlot
import com.wild0408.nanxinshiguang.data.model.AppSettingsModel
import com.wild0408.nanxinshiguang.data.model.ScheduleGridStyle
import com.wild0408.nanxinshiguang.data.repository.AppSettingsRepository
import com.wild0408.nanxinshiguang.data.repository.CourseTableRepository
import com.wild0408.nanxinshiguang.data.repository.StyleSettingsRepository
import com.wild0408.nanxinshiguang.data.repository.TimeScheduleRepository
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.main.SettingsUiState
import com.wild0408.nanxinshiguang.ui.viewmodel.today.CourseDisplayModel
import com.wild0408.nanxinshiguang.ui.viewmodel.today.TodayStatus
import com.wild0408.nanxinshiguang.ui.viewmodel.today.TodayUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.Single
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Clock

data class WeeklyStartupSnapshot(
    val settings: AppSettingsModel,
    val config: CourseTableConfig?,
    val style: ScheduleGridStyle,
    val timeSlots: List<TimeSlot>,
    val allCourses: List<CourseWithWeeks>,
    val currentWeek: Int?,
    val today: LocalDate,
)

/**
 * 冷启动数据并发预热器：
 * 在 Application.onCreate() 阶段即并行加载 DataStore、Room 课表数据与壁纸，
 * 使 MainActivity 首帧绘制时首页 ViewModel 直接命中内存热快照，消除白屏/空课表闪烁。
 */
@Single
class AppStartupPreloader(
    private val appSettingsRepository: AppSettingsRepository,
    private val styleSettingsRepository: StyleSettingsRepository,
    private val courseTableRepository: CourseTableRepository,
    private val timeScheduleRepository: TimeScheduleRepository,
    private val wallpaperPreloader: WallpaperPreloader,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)

    @Volatile
    var isReady: Boolean = false
        private set

    @Volatile
    var initialSettingsState: SettingsUiState? = null
        private set

    @Volatile
    var initialStyle: ScheduleGridStyle? = null
        private set

    @Volatile
    var initialTodayState: TodayUiState? = null
        private set

    @Volatile
    var initialWeeklySnapshot: WeeklyStartupSnapshot? = null
        private set

    fun startPreload() {
        if (!started.compareAndSet(false, true)) return
        wallpaperPreloader.startObserving()
        scope.launch {
            try {
                val settingsDeferred = async { appSettingsRepository.getAppSettings().first() }
                val styleDeferred = async { styleSettingsRepository.styleFlow.first() }

                val settings = settingsDeferred.await()
                val tableId = settings.currentCourseTableId
                val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

                val configDeferred = async {
                    if (tableId.isNotEmpty()) {
                        appSettingsRepository.getCourseTableConfigFlow(tableId).firstOrNull()
                    } else null
                }
                val timeSlotsDeferred = async {
                    if (tableId.isNotEmpty()) {
                        timeScheduleRepository.observeEffectiveTimeSlots(tableId, today).firstOrNull().orEmpty()
                    } else emptyList()
                }
                val coursesDeferred = async {
                    if (tableId.isNotEmpty()) {
                        courseTableRepository.getCoursesWithWeeksByTableId(tableId).firstOrNull().orEmpty()
                    } else emptyList()
                }

                val style = styleDeferred.await()
                val config = configDeferred.await()
                val timeSlots = timeSlotsDeferred.await()
                val allCourses = coursesDeferred.await()

                val firstDayOfWeek = config?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber
                val totalWeeks = config?.semesterTotalWeeks ?: 20
                val startDate = config?.semesterStartDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val rawWeek = if (config != null) {
                    appSettingsRepository.getWeekIndexAtDate(
                        targetDate = today,
                        startDateStr = config.semesterStartDate,
                        firstDayOfWeekInt = firstDayOfWeek,
                    )
                } else null
                val validWeek = rawWeek?.takeIf { it in 1..totalWeeks }

                initialStyle = style
                initialSettingsState = SettingsUiState(
                    appSettings = settings,
                    courseConfig = config,
                    currentWeek = validWeek,
                    isReady = true,
                )
                initialWeeklySnapshot = WeeklyStartupSnapshot(
                    settings = settings,
                    config = config,
                    style = style,
                    timeSlots = timeSlots,
                    allCourses = allCourses,
                    currentWeek = validWeek,
                    today = today,
                )
                initialTodayState = buildTodayState(
                    settings = settings,
                    config = config,
                    startDate = startDate,
                    totalWeeks = totalWeeks,
                    firstDayOfWeek = firstDayOfWeek,
                    validWeek = validWeek,
                    today = today,
                    timeSlots = timeSlots,
                    allCourses = allCourses,
                )
            } catch (_: Throwable) {
                // 预热异常不影响正常流订阅兜底
            } finally {
                isReady = true
            }
        }
    }

    private fun buildTodayState(
        settings: AppSettingsModel,
        config: CourseTableConfig?,
        startDate: LocalDate?,
        totalWeeks: Int,
        firstDayOfWeek: Int,
        validWeek: Int?,
        today: LocalDate,
        timeSlots: List<TimeSlot>,
        allCourses: List<CourseWithWeeks>,
    ): TodayUiState.Success {
        val isSkippedDay = settings.skippedDates.contains(today.toString())
        val status = when {
            config?.semesterStartDate == null -> TodayStatus.NoSemesterConfig
            startDate != null && today < startDate -> TodayStatus.Vacation
            validWeek == null -> TodayStatus.SemesterEnded
            else -> TodayStatus.Normal
        }
        val todayCourses = if (status == TodayStatus.Normal && validWeek != null && !isSkippedDay) {
            val todayIso = today.dayOfWeek.isoDayNumber
            val slotMap = timeSlots.associateBy { it.number }
            allCourses
                .filter { cw -> cw.course.day == todayIso && cw.weeks.any { it.weekNumber == validWeek } }
                .map { item ->
                    val startSlot = slotMap[item.course.startSection]
                    val endSlot = slotMap[item.course.endSection]
                    CourseDisplayModel(
                        course = item.course,
                        startTime = item.course.customStartTime ?: startSlot?.startTime,
                        endTime = item.course.customEndTime ?: endSlot?.endTime,
                    )
                }
                .sortedWith(
                    compareBy<CourseDisplayModel> { it.startTime ?: "99:99" }
                        .thenBy { it.endTime ?: "99:99" },
                )
        } else {
            emptyList()
        }
        return TodayUiState.Success(
            courses = todayCourses,
            weekIndex = validWeek ?: 0,
            today = today,
            status = status,
            startDate = startDate,
            totalWeeks = totalWeeks,
            firstDayOfWeek = firstDayOfWeek,
        )
    }
}
