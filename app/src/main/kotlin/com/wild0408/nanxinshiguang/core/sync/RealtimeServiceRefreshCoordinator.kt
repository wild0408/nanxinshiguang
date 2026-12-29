package com.wild0408.nanxinshiguang.core.sync

import android.content.Context
import com.wild0408.nanxinshiguang.core.account.AccountSessionCoordinator
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import okio.Path.Companion.toOkioPath
import com.wild0408.nanxinshiguang.feature.portal.data.GradeQueryResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardRepository
import com.wild0408.nanxinshiguang.feature.electricity.data.BalanceForecastEngine
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityRepository
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRepository
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.service.notification.BalanceAlertNotifier
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Single

private const val TAG = "RealtimeRefresh"
private const val REFRESH_META_FILE_NAME = "realtime_refresh_meta.json"

@Serializable
internal data class RealtimeRefreshMeta(
    val lastRefreshCompletedMs: Long = Long.MIN_VALUE,
    val lastRefreshAccountEpoch: Long = Long.MIN_VALUE,
)

internal data class RealtimeRefreshSource(
    val name: String,
    val refresh: suspend () -> Unit,
)

/**
 * 在应用回到前台时刷新服务页中的实时数据，并提供 TTL 冷却与账号会话代际治理。
 *
 * - 每个数据源独立执行，单源失败仅记日志并保留已有缓存，不影响其余数据源；
 * - 通过 [refreshMutex] 去重并发前台触发；
 * - 在 [minRefreshIntervalMs] 冷却窗口内跳过重复前台刷新，账号切换/解绑（epoch 变化）、
 *   显式调用 [resetCooldown] 或传 `force = true` 时立即执行。
 */
open class RealtimeServiceRefreshCoordinator internal constructor(
    private val sources: List<RealtimeRefreshSource>,
    private val minRefreshIntervalMs: Long = DEFAULT_MIN_REFRESH_INTERVAL_MS,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val accountEpochProvider: () -> Long = { 0L },
    context: Context? = null,
    metaFile: File? = null,
) {
    private val refreshMutex = Mutex()

    private val metaFileProvider: (() -> File)? = when {
        metaFile != null -> ({ metaFile })
        context != null -> ({ File(context.filesDir, REFRESH_META_FILE_NAME) })
        else -> null
    }

    private val metaStore: JsonFileStore<RealtimeRefreshMeta>? = metaFileProvider?.let { provider ->
        JsonFileStore.createForPath<RealtimeRefreshMeta>(
            pathProvider = { provider().toOkioPath() },
            logTag = TAG,
        )
    }

    @Volatile
    private var metaLoaded: Boolean = false

    @Volatile
    private var lastRefreshCompletedMs: Long = NEVER_REFRESHED

    @Volatile
    private var lastRefreshAccountEpoch: Long = Long.MIN_VALUE

    suspend fun refreshOnAppStart(force: Boolean = false) {
        if (!refreshMutex.tryLock()) return
        try {
            ensureMetaLoaded()
            val startEpoch = accountEpochProvider()
            val now = clockMs()
            val lastCompleted = lastRefreshCompletedMs
            val elapsedMs = now - lastCompleted
            val withinCooldown = lastCompleted != NEVER_REFRESHED &&
                lastRefreshAccountEpoch == startEpoch &&
                elapsedMs in 0 until minRefreshIntervalMs

            if (!force && withinCooldown) {
                val remainingMs = minRefreshIntervalMs - elapsedMs
                AppLog.d(
                    TAG,
                    "foreground refresh skipped due to TTL cooldown (${remainingMs}ms remaining)",
                )
                return
            }

            for (source in sources) {
                runRefresh(source.name, source.refresh)
            }

            val endEpoch = accountEpochProvider()
            if (endEpoch == startEpoch) {
                val completedAt = clockMs()
                lastRefreshCompletedMs = completedAt
                lastRefreshAccountEpoch = endEpoch
                persistMeta(completedAt, endEpoch)
            } else {
                resetCooldown()
                AppLog.d(TAG, "account epoch changed during refresh; cooldown reset for new session")
            }
        } finally {
            refreshMutex.unlock()
        }
    }

    fun resetCooldown() {
        lastRefreshCompletedMs = NEVER_REFRESHED
        lastRefreshAccountEpoch = Long.MIN_VALUE
        metaLoaded = true
        metaFileProvider?.let { provider ->
            runCatching {
                val target = provider()
                if (target.exists()) target.delete()
            }
        }
    }

    private suspend fun ensureMetaLoaded() {
        if (metaLoaded) return
        metaLoaded = true
        val persisted = metaStore?.readOrNull() ?: return
        if (lastRefreshCompletedMs == NEVER_REFRESHED && persisted.lastRefreshCompletedMs != NEVER_REFRESHED) {
            lastRefreshCompletedMs = persisted.lastRefreshCompletedMs
            lastRefreshAccountEpoch = persisted.lastRefreshAccountEpoch
        }
    }

    private suspend fun persistMeta(completedAtMs: Long, accountEpoch: Long) {
        val store = metaStore ?: return
        runCatching {
            store.write(
                RealtimeRefreshMeta(
                    lastRefreshCompletedMs = completedAtMs,
                    lastRefreshAccountEpoch = accountEpoch,
                ),
            )
        }.onFailure { err ->
            AppLog.w(TAG, "Failed to persist refresh cooldown meta: ${err.message}")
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

    companion object {
        const val DEFAULT_MIN_REFRESH_INTERVAL_MS: Long = 5 * 60 * 1000L
        private const val NEVER_REFRESHED: Long = Long.MIN_VALUE
    }
}

@Single(binds = [RealtimeServiceRefreshCoordinator::class])
class DefaultRealtimeServiceRefreshCoordinator(
    campusCardRepository: CampusCardRepository,
    electricityRepository: ElectricityRepository,
    examScheduleRepository: ExamScheduleRepository,
    gradeRepository: GradeRepository,
    portalSession: PortalSession,
    accountSessionCoordinator: AccountSessionCoordinator,
    appSettingsRepository: AppSettingsRepository,
    context: Context,
) : RealtimeServiceRefreshCoordinator(
    sources = listOf(
        RealtimeRefreshSource("campus card") {
            val overview = campusCardRepository.loadCardOverview()
            val settings = appSettingsRepository.getAppSettingsOnce()
            val alert = BalanceForecastEngine.evaluateCampusCardAlert(
                currentBalanceYuan = overview.primaryDisplayBalanceYuan,
                thresholdYuan = settings.campusCardLowThresholdYuan.toDouble(),
            )
            val nowMs = System.currentTimeMillis()
            if (BalanceForecastEngine.shouldNotify(alert.isLowBalance, settings.lastCampusCardAlertAtMs, nowMs)) {
                BalanceAlertNotifier.notifyLowCampusCard(context, alert.currentBalanceYuan, alert.thresholdYuan)
                appSettingsRepository.setLastCampusCardAlertAtMs(nowMs)
            }
        },
        RealtimeRefreshSource("electricity") {
            val config = electricityRepository.configFlow.first() ?: return@RealtimeRefreshSource
            val auth = electricityRepository.authenticateWithPortal()
            val snapshot = electricityRepository.query(config, auth.token)
            val historyPoints = electricityRepository.history(config).first()
                .map { it.recordedAt to it.balance }
            val settings = appSettingsRepository.getAppSettingsOnce()
            val forecast = BalanceForecastEngine.forecastElectricity(
                currentBalanceKwh = snapshot.balance,
                history = historyPoints,
                thresholdKwh = settings.electricityLowThresholdKwh.toDouble(),
            )
            val nowMs = System.currentTimeMillis()
            val isLowOrUrgent = forecast.isLowBalance || forecast.isUrgentDaysLeft
            if (BalanceForecastEngine.shouldNotify(isLowOrUrgent, settings.lastElectricityAlertAtMs, nowMs)) {
                val roomLabel = listOf(config.building.name, config.room.name)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                BalanceAlertNotifier.notifyLowElectricity(context, roomLabel, forecast)
                appSettingsRepository.setLastElectricityAlertAtMs(nowMs)
            }
        },
        RealtimeRefreshSource("grades") {
            val epochBefore = accountSessionCoordinator.accountEpoch.value
            when (val result = portalSession.fetchGrades()) {
                is GradeQueryResult.Success -> {
                    if (accountSessionCoordinator.accountEpoch.value != epochBefore) {
                        AppLog.w(TAG, "grades background refresh discarded; account changed during fetch")
                        return@RealtimeRefreshSource
                    }
                    gradeRepository.replaceAll(result.records)
                }
                is GradeQueryResult.NotLoggedIn,
                is GradeQueryResult.NetworkError,
                is GradeQueryResult.Error -> {
                    error("grade query did not return fresh data")
                }
            }
        },
        RealtimeRefreshSource("exam schedule") {
            examScheduleRepository.refresh()
        },
    ),
    accountEpochProvider = { accountSessionCoordinator.accountEpoch.value },
    context = context,
)
