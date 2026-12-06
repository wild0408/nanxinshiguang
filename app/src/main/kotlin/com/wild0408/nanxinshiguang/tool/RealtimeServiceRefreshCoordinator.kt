package com.wild0408.nanxinshiguang.tool

import com.wild0408.nanxinshiguang.data.portal.GradeQueryResult
import com.wild0408.nanxinshiguang.data.portal.PortalSession
import com.wild0408.nanxinshiguang.data.repository.CampusCardRepository
import com.wild0408.nanxinshiguang.data.repository.ElectricityRepository
import com.wild0408.nanxinshiguang.data.repository.ExamScheduleRepository
import com.wild0408.nanxinshiguang.data.repository.GradeImportStore
import com.wild0408.nanxinshiguang.data.repository.GradeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.annotation.Single

/**
 * 在应用回到前台时刷新服务页中的实时数据。
 *
 * 每个数据源独立执行。仓库只在网络结果完整成功后写入缓存，失败时保留已有缓存。
 */
@Single
class RealtimeServiceRefreshCoordinator(
    private val campusCardRepository: CampusCardRepository,
    private val electricityRepository: ElectricityRepository,
    private val examScheduleRepository: ExamScheduleRepository,
    private val gradeRepository: GradeRepository,
    private val portalSession: PortalSession,
) {
    private val refreshMutex = Mutex()

    suspend fun refreshOnAppStart() {
        if (!refreshMutex.tryLock()) return
        try {
            refreshCampusCard()
            refreshElectricity()
            refreshGrades()
            refreshExamSchedule()
        } finally {
            refreshMutex.unlock()
        }
    }

    private suspend fun refreshCampusCard() {
        runRefresh("campus card") {
            campusCardRepository.loadCardOverview()
        }
    }

    private suspend fun refreshElectricity() {
        runRefresh("electricity") {
            val config = electricityRepository.configFlow.first() ?: return@runRefresh
            val auth = electricityRepository.authenticateWithPortal()
            electricityRepository.query(config, auth.token)
        }
    }

    private suspend fun refreshExamSchedule() {
        runRefresh("exam schedule") {
            examScheduleRepository.refresh()
        }
    }

    private suspend fun refreshGrades() {
        runRefresh("grades") {
            when (val result = portalSession.fetchGrades()) {
                is GradeQueryResult.Success -> {
                    gradeRepository.replaceAll(result.records)
                    GradeImportStore.replace(result.records)
                }
                is GradeQueryResult.NotLoggedIn,
                is GradeQueryResult.NetworkError,
                is GradeQueryResult.Error -> {
                    error("grade query did not return fresh data")
                }
            }
        }
    }

    private suspend fun runRefresh(name: String, block: suspend () -> Unit) {
        try {
            block()
            AppLog.d(TAG, "$name background refresh completed")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            AppLog.w(TAG, "$name background refresh skipped; cached data was kept", error)
        }
    }

    private companion object {
        const val TAG = "RealtimeRefresh"
    }
}
