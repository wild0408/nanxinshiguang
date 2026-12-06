package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.Single
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Clock
import com.wild0408.nanxinshiguang.feature.portal.data.CourseScheduleResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession

private const val TAG = "DailyScheduleAutoSync"

/**
 * 每日打开应用时在后台静默同步课表。
 *
 * 规则：
 * - 仅在用户开启 `dailyAutoSyncSchedule` 且当天尚未同步成功时执行；
 * - 失败（未绑定、网络异常、登录失效、空课表或异常）时静默跳过，不覆盖现有课表也不提示用户，
 *   不写入当日成功日期，从而在当天下一次打开应用时自动再次尝试；
 * - 成功后写入当前本地日期（YYYY-MM-DD），当天后续打开不再重复请求。
 */
@Single
class DailyScheduleAutoSync(
    private val appSettingsRepository: AppSettingsRepository,
    private val portalCredentialRepository: PortalCredentialRepository,
    private val portalSession: PortalSession,
    private val courseConversionRepository: CourseConversionRepository,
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

                when (val result = portalSession.fetchCurrentCourseSchedule()) {
                    is CourseScheduleResult.Success -> {
                        if (result.schedule.courses.isNotEmpty()) {
                            courseConversionRepository.importCourseTableFromJson(tableId, result.schedule)
                            appSettingsRepository.updateLastScheduleAutoSyncDate(todayStr)
                            AppLog.d(TAG, "Silent daily schedule sync succeeded for $todayStr (${result.schedule.courses.size} courses)")
                        } else {
                            AppLog.d(TAG, "Silent daily schedule sync returned empty courses; skipped without updating date")
                        }
                    }
                    is CourseScheduleResult.NotLoggedIn,
                    is CourseScheduleResult.NetworkError,
                    is CourseScheduleResult.Error -> {
                        AppLog.d(TAG, "Silent daily schedule sync failed; will retry on next app open")
                    }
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
