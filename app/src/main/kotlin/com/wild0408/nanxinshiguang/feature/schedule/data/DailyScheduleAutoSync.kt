package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRepository
import com.wild0408.nanxinshiguang.feature.portal.data.CourseScheduleResult
import com.wild0408.nanxinshiguang.feature.portal.data.GradeQueryResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.service.notification.AcademicChangeNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.Single
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Clock

private const val TAG = "DailyScheduleAutoSync"

/**
 * 每日打开应用时在后台静默同步课表、考试安排与成绩，有新增或变动时弹出系统通知。
 *
 * 规则：
 * - 仅在用户开启 `dailyAutoSyncSchedule` 且当天尚未同步成功时执行；
 * - 失败（未绑定、网络异常、登录失效、空课表或异常）时静默跳过，不覆盖现有数据也不提示用户，
 *   不写入当日成功日期，从而在当天下一次打开应用时自动再次尝试；
 * - 成功后写入当前本地日期（YYYY-MM-DD），当天后续打开不再重复请求；
 * - 检测到课表变动、考试安排新增/变更、新出成绩或成绩变化时发送系统变动提醒通知。
 */
@Single
class DailyScheduleAutoSync(
    private val appSettingsRepository: AppSettingsRepository,
    private val portalCredentialRepository: PortalCredentialRepository,
    private val portalSession: PortalSession,
    private val courseConversionRepository: CourseConversionRepository,
    private val examScheduleRepository: ExamScheduleRepository,
    private val gradeRepository: GradeRepository,
    private val academicChangeNotifier: AcademicChangeNotifier,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)

    fun triggerIfDue() {
        if (!running.compareAndSet(false, true)) return
        scope.launch {
            try {
                // 避开应用冷启动首屏渲染与课表/壁纸加载高峰
                delay(1500L)
                val settings = appSettingsRepository.getAppSettingsOnce()
                if (!settings.dailyAutoSyncSchedule) return@launch

                val todayStr = todayDateString()
                if (settings.lastScheduleAutoSyncDate == todayStr) return@launch

                val tableId = settings.currentCourseTableId
                if (tableId.isBlank()) return@launch

                portalCredentialRepository.load()
                if (portalCredentialRepository.state.value !is PortalBindingState.Bound) return@launch

                val changes = mutableListOf<AcademicChangeItem>()
                var anySucceeded = false

                // 1. 静默同步课表并检测增删改
                when (val result = portalSession.fetchCurrentCourseSchedule()) {
                    is CourseScheduleResult.Success -> {
                        if (result.schedule.courses.isNotEmpty()) {
                            val diff = courseConversionRepository.importCourseTableFromJson(tableId, result.schedule)
                            anySucceeded = true
                            AcademicDataChangeDetector.fromScheduleDiffNames(
                                previousCount = diff.previousCount,
                                addedNames = diff.addedNames,
                                removedNames = diff.removedNames,
                                updatedNames = diff.updatedNames,
                            )?.let { changes += it }
                            AppLog.d(TAG, "Silent daily schedule sync succeeded for $todayStr (${result.schedule.courses.size} courses)")
                        } else {
                            AppLog.d(TAG, "Silent daily schedule sync returned empty courses; skipped")
                        }
                    }
                    is CourseScheduleResult.NotLoggedIn,
                    is CourseScheduleResult.NetworkError,
                    is CourseScheduleResult.Error -> {
                        AppLog.d(TAG, "Silent daily schedule sync failed; will retry on next app open")
                    }
                }

                // 2. 静默同步考试安排并检测新增/变更
                runCatching {
                    examScheduleRepository.restoreScheduleCache()
                    val prevSnapshot = examScheduleRepository.state.value.snapshot
                    examScheduleRepository.refresh()
                    val nextState = examScheduleRepository.state.value
                    val nextSnapshot = nextState.snapshot
                    if (nextSnapshot != null && nextState.error == null) {
                        anySucceeded = true
                        AcademicDataChangeDetector.diffExams(
                            previous = prevSnapshot?.exams.orEmpty(),
                            incoming = nextSnapshot.exams,
                            hadPreviousSnapshot = prevSnapshot != null,
                        )?.let { changes += it }
                    }
                }.onFailure { err ->
                    AppLog.d(TAG, "Silent daily exam sync failed: ${err.message}")
                }

                // 3. 静默同步成绩并检测新出成绩/分数变更
                runCatching {
                    val prevGrades = gradeRepository.observeAll().first()
                    when (val gradeResult = portalSession.fetchGrades()) {
                        is GradeQueryResult.Success -> {
                            if (gradeResult.records.isNotEmpty()) {
                                gradeRepository.replaceAll(gradeResult.records)
                                anySucceeded = true
                                AcademicDataChangeDetector.diffGrades(
                                    previous = prevGrades,
                                    incoming = gradeResult.records,
                                )?.let { changes += it }
                            }
                        }
                        else -> Unit
                    }
                }.onFailure { err ->
                    AppLog.d(TAG, "Silent daily grade sync failed: ${err.message}")
                }

                if (anySucceeded) {
                    appSettingsRepository.updateLastScheduleAutoSyncDate(todayStr)
                }

                AcademicDataChangeDetector.buildNotification(changes)?.let { notice ->
                    academicChangeNotifier.notify(notice)
                }
            } catch (e: Exception) {
                AppLog.d(TAG, "Silent daily schedule sync exception: ${e.message}")
            } finally {
                running.set(false)
            }
        }
    }

    companion object {
        fun todayDateString(): String {
            return Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
        }
    }
}
