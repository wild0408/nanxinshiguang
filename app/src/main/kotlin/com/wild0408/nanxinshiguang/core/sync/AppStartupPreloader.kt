package com.wild0408.nanxinshiguang.core.sync

import com.wild0408.nanxinshiguang.core.common.AppCoroutineScope
import com.wild0408.nanxinshiguang.core.common.StartupSettingsSnapshot
import com.wild0408.nanxinshiguang.core.common.StartupTodayCourse
import com.wild0408.nanxinshiguang.core.common.StartupTodaySnapshot
import com.wild0408.nanxinshiguang.core.common.StartupTodayStatus
import com.wild0408.nanxinshiguang.core.common.WeeklyStartupSnapshot
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableConfig
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsModel
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridStyle
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import com.wild0408.nanxinshiguang.feature.settings.data.StyleSettingsRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.TimeScheduleRepository
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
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
    private val exams: ExamScheduleRepository,
    private val wallpaperPreloader: WallpaperPreloader,
    private val appCoroutineScope: AppCoroutineScope,
) {
    private val started = AtomicBoolean(false)

    @Volatile
    var isReady: Boolean = false
        private set

    @Volatile
    var initialSettingsSnapshot: StartupSettingsSnapshot? = null
        private set

    @Volatile
    var initialStyle: ScheduleGridStyle? = null
        private set

    @Volatile
    var initialTodaySnapshot: StartupTodaySnapshot? = null
        private set

    @Volatile
    var initialWeeklySnapshot: WeeklyStartupSnapshot? = null
        private set

    fun startPreload() {
        if (!started.compareAndSet(false, true)) return
        wallpaperPreloader.startObserving()
        appCoroutineScope.launch {
            try {
                val settingsDeferred = async { appSettingsRepository.getAppSettings().first() }
                val styleDeferred = async { styleSettingsRepository.styleFlow.first() }

                val settings = settingsDeferred.await()
                if (settings.showExamsInSchedule) {
                    launch { exams.restoreScheduleCache() }
                }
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
                initialSettingsSnapshot = StartupSettingsSnapshot(
                    appSettings = settings,
                    courseConfig = config,
                    currentWeek = validWeek,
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
                initialTodaySnapshot = buildTodaySnapshot(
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

    private fun buildTodaySnapshot(
        settings: AppSettingsModel,
        config: CourseTableConfig?,
        startDate: LocalDate?,
        totalWeeks: Int,
        firstDayOfWeek: Int,
        validWeek: Int?,
        today: LocalDate,
        timeSlots: List<TimeSlot>,
        allCourses: List<CourseWithWeeks>,
    ): StartupTodaySnapshot {
        val isSkippedDay = settings.skippedDates.contains(today.toString())
        val status = when {
            config?.semesterStartDate == null -> StartupTodayStatus.NoSemesterConfig
            startDate != null && today < startDate -> StartupTodayStatus.Vacation
            validWeek == null -> StartupTodayStatus.SemesterEnded
            else -> StartupTodayStatus.Normal
        }
        val todayCourses = if (status == StartupTodayStatus.Normal && validWeek != null && !isSkippedDay) {
            val todayIso = today.dayOfWeek.isoDayNumber
            val slotMap = timeSlots.associateBy { it.number }
            allCourses
                .filter { cw -> cw.course.day == todayIso && cw.weeks.any { it.weekNumber == validWeek } }
                .map { item ->
                    val startSlot = slotMap[item.course.startSection]
                    val endSlot = slotMap[item.course.endSection]
                    StartupTodayCourse(
                        course = item.course,
                        startTime = item.course.customStartTime ?: startSlot?.startTime,
                        endTime = item.course.customEndTime ?: endSlot?.endTime,
                    )
                }
                .sortedWith(
                    compareBy<StartupTodayCourse> { it.startTime ?: "99:99" }
                        .thenBy { it.endTime ?: "99:99" },
                )
        } else {
            emptyList()
        }
        return StartupTodaySnapshot(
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
