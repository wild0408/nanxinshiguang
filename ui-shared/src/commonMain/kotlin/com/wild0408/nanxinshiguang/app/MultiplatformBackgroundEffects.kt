package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.ScheduledCourseReminder
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicChangeItem
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicDataChangeDetector
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseReminderPlanner
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamDateUtils
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * 监听外部系统分享文本（例如鸿蒙 Share Kit 短信分享取件码），自动解析入库并跳转快递页。
 */
@Composable
internal fun MultiplatformInboundSharedTextEffect(
    platformHost: PlatformUiHost,
    runtime: MultiplatformRuntime,
    scope: CoroutineScope,
    currentTopRoute: () -> SharedRoute,
    onNavigateExpress: () -> Unit,
) {
    DisposableEffect(platformHost, runtime) {
        val unsubscribe = platformHost.registerInboundSharedTextListener { sharedText ->
            scope.launch {
                runtime.warmLoad()
                val result = runtime.expressRepository.importFromSmsText(sharedText)
                if (currentTopRoute() != SharedRoute.Express) {
                    onNavigateExpress()
                }
                when {
                    result.addedCount > 0 && result.duplicateCount > 0 ->
                        ToastManager.show("已从分享短信导入 ${result.addedCount} 条取件码（跳过 ${result.duplicateCount} 条重复）")
                    result.addedCount > 0 ->
                        ToastManager.show("已从分享短信导入 ${result.addedCount} 条取件码")
                    result.duplicateCount > 0 ->
                        ToastManager.show("分享短信中的取件码已在待取列表中")
                    else ->
                        ToastManager.show("未在分享文本中识别到取件码，可在快递页粘贴或手动添加")
                }
            }
        }
        onDispose { unsubscribe() }
    }
}

/**
 * 每日打开应用后在后台静默同步课表、考试安排与成绩，检测到新增或变动时发送系统本地通知。
 */
@Composable
internal fun MultiplatformDailyAutoSyncEffect(
    prefsLoaded: Boolean,
    prefs: MultiplatformAppPrefs,
    portalBound: Boolean,
    runtime: MultiplatformRuntime,
    services: CampusServices,
    platformHost: PlatformUiHost,
) {
    var dailyAutoSyncRunning by remember { mutableStateOf(false) }
    LaunchedEffect(prefsLoaded, prefs.dailyAutoSyncSchedule, portalBound) {
        if (!prefsLoaded || !prefs.dailyAutoSyncSchedule || !portalBound || dailyAutoSyncRunning) {
            return@LaunchedEffect
        }
        val todayIso = Instant.fromEpochMilliseconds(currentTimeMillis())
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
            .toString()
        val scheduleDue = prefs.lastScheduleAutoSyncDate != todayIso
        val examDue = prefs.lastExamAutoSyncDate != todayIso
        val gradeDue = prefs.lastGradeAutoSyncDate != todayIso
        if (!scheduleDue && !examDue && !gradeDue) return@LaunchedEffect

        dailyAutoSyncRunning = true
        try {
            delay(1500L)
            val changes = mutableListOf<AcademicChangeItem>()

            if (scheduleDue) runCatching {
                runtime.portalSession.fetchCurrentCourseSchedule()
                    .onSuccess { synced ->
                        if (synced.courses.isNotEmpty()) {
                            val previous = runtime.scheduleRepository.state.value
                            val target = runtime.scheduleRepository.importPortalSchedule(
                                semesterName = synced.semesterName,
                                semesterStartDateIso = synced.semesterStartDateIso,
                                totalWeeks = synced.totalWeeks,
                                timeSlots = synced.timeSlots,
                                courses = synced.courses,
                                activate = false,
                            )
                            runtime.prefsRepository.update { it.copy(lastScheduleAutoSyncDate = todayIso) }
                            AcademicDataChangeDetector.diffSchedule(
                                previous = previous.coursesByTable[target.id].orEmpty(),
                                incoming = synced.courses,
                            )?.let { changes += it }
                        }
                    }
            }

            if (examDue) runCatching {
                val (examOk, examChange) = services.syncExamsForDiff()
                if (examOk) runtime.prefsRepository.update { it.copy(lastExamAutoSyncDate = todayIso) }
                if (examChange != null) changes += examChange
            }

            if (gradeDue) runCatching {
                val (gradeOk, gradeChange) = services.syncGradesForDiff()
                if (gradeOk) runtime.prefsRepository.update { it.copy(lastGradeAutoSyncDate = todayIso) }
                if (gradeChange != null) changes += gradeChange
            }

            AcademicDataChangeDetector.buildNotification(changes)?.let { notice ->
                platformHost.sendLocalNotification(notice.title, notice.body)
                ToastManager.show("${notice.title}：${notice.body}")
            }
        } finally {
            dailyAutoSyncRunning = false
        }
    }
}

/**
 * 响应课表、考试与提醒偏好变化，重新规划并注册未来 7 天的原生课程/考试提醒。
 */
@Composable
internal fun MultiplatformCourseReminderEffect(
    prefs: MultiplatformAppPrefs,
    scheduleState: MultiplatformScheduleState,
    services: CampusServices,
    platformHost: PlatformUiHost,
    onScheduledCountChanged: (Int) -> Unit,
) {
    LaunchedEffect(
        prefs.reminderEnabled,
        prefs.remindBeforeMinutes,
        prefs.skippedDates,
        prefs.showExamsInSchedule,
        scheduleState.activeTable,
        scheduleState.activeCourses,
        scheduleState.timeSlots,
        services.exams.snapshot,
    ) {
        if (!prefs.reminderEnabled || !platformHost.capabilities.supportsLocalNotifications) {
            platformHost.cancelCourseReminders()
            onScheduledCountChanged(0)
        } else {
            val startDate = scheduleState.activeTable?.semesterStartDateIso
                ?.takeIf { it.isNotBlank() }
                ?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
            val timeSlots = scheduleState.timeSlots
            val baseCourses = scheduleState.activeCourses
            val examCourses = if (prefs.showExamsInSchedule && startDate != null) {
                services.exams.snapshot?.exams.orEmpty().mapNotNull { exam ->
                    val examDate = ScheduleExamDateUtils.parseExamDate(exam) ?: return@mapNotNull null
                    val diff = (examDate.toEpochDays() - startDate.toEpochDays()).toInt()
                    if (diff < 0) return@mapNotNull null
                    ScheduleExamDateUtils.toVirtualScheduleCourseItem(exam, weekNumber = diff / 7 + 1)
                }
            } else {
                emptyList()
            }
            val nowMs = currentTimeMillis()
            val todayDate = Instant.fromEpochMilliseconds(nowMs)
                .toLocalDateTime(TimeZone.currentSystemDefault()).date
            val planned = CourseReminderPlanner.planUpcoming(
                courses = baseCourses + examCourses,
                timeSlots = timeSlots,
                semesterStartDate = startDate,
                today = todayDate,
                nowEpochMillis = nowMs,
                remindBeforeMinutes = prefs.remindBeforeMinutes,
                skippedDates = prefs.skippedDates,
            )
            onScheduledCountChanged(planned.size)
            platformHost.scheduleCourseReminders(
                planned.map {
                    ScheduledCourseReminder(
                        id = it.id,
                        title = it.title,
                        body = it.body,
                        triggerEpochMillis = it.triggerEpochMillis,
                    )
                },
            )
        }
    }
}
