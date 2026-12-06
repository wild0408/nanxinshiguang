package com.wild0408.nanxinshiguang.widget.electricity

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.Toast
import com.wild0408.nanxinshiguang.core.storage.db.main.ElectricityHistory
import com.wild0408.nanxinshiguang.core.storage.db.main.ElectricityHistoryDao
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityConfig
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityRepository
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.widget.WidgetSizingHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.math.ceil
import kotlin.time.Duration.Companion.seconds

private object ElectricityDependencyContainer : KoinComponent {
    val electricityRepository: ElectricityRepository by inject()
    val electricityHistoryDao: ElectricityHistoryDao by inject()
}

object ElectricityWidgetUpdateHelper {

    private const val TAG = "ElectricityWidgetUpdate"
    private const val ONE_DAY_MS = 24L * 3600L * 1000L

    suspend fun updateWidgets(context: Context) {
        try {
            val repository = ElectricityDependencyContainer.electricityRepository
            val historyDao = ElectricityDependencyContainer.electricityHistoryDao

            val config = withTimeoutOrNull(2.seconds) {
                repository.configFlow.first()
            }

            val snapshot = if (config == null) {
                ElectricityWidgetSnapshot(isConfigured = false)
            } else {
                buildSnapshotFromLocal(config, historyDao)
            }

            renderAllWidgets(context, snapshot)
        } catch (e: Exception) {
            AppLog.e(TAG, "更新电费小组件异常", e)
        }
    }

    suspend fun forceRefreshElectricity(context: Context) {
        val repository = ElectricityDependencyContainer.electricityRepository
        val historyDao = ElectricityDependencyContainer.electricityHistoryDao
        try {
            val config = repository.configFlow.first()
            if (config == null) {
                showToast(context, "未配置宿舍，请先在应用内设置")
                updateWidgets(context)
                return
            }

            var activeConfig: ElectricityConfig = config
            val result = runCatching {
                val cachedToken = activeConfig.token
                if (cachedToken.isNotBlank()) {
                    repository.query(activeConfig, cachedToken)
                } else {
                    val auth = repository.authenticateWithPortal(force = false)
                    activeConfig = activeConfig.copy(studentId = auth.studentId, token = auth.token)
                    repository.query(activeConfig, auth.token)
                }
            }.getOrElse {
                val auth = repository.authenticateWithPortal(force = true)
                activeConfig = activeConfig.copy(studentId = auth.studentId, token = auth.token)
                repository.query(activeConfig, auth.token)
            }

            // 回写最新 token 与余额快照，确保下次刷新可直接复用有效 token
            repository.save(
                activeConfig.copy(
                    cachedBalance = result.balance,
                    lastUpdated = result.queriedAt,
                ),
            )

            showToast(
                context,
                "刷新成功：最新电量 ${String.format("%.2f", result.balance)} 度",
            )
            updateWidgets(context)
        } catch (e: Exception) {
            AppLog.e(TAG, "手动刷新电费异常", e)
            val msg = e.message ?: "刷新失败"
            showToast(context, "刷新失败: $msg")

            try {
                val config = repository.configFlow.first()
                if (config != null) {
                    val base = buildSnapshotFromLocal(config, historyDao)
                    val isExpired = msg.contains("凭据") || msg.contains("登录") || msg.contains("认证")
                    renderAllWidgets(
                        context,
                        base.copy(
                            isTokenExpired = isExpired,
                            errorMessage = msg,
                        ),
                    )
                }
            } catch (inner: Exception) {
                AppLog.e(TAG, "刷新电费小组件错误态渲染失败", inner)
            }
        }
    }

    private suspend fun buildSnapshotFromLocal(
        config: ElectricityConfig,
        historyDao: ElectricityHistoryDao,
    ): ElectricityWidgetSnapshot {
        val historyList = try {
            withTimeoutOrNull(2.seconds) {
                historyDao.observe(config.studentId, config.room.value).first()
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }

        val now = System.currentTimeMillis()
        val yesterdayBalance = historyList.firstOrNull { it.recordedAt <= now - ONE_DAY_MS }?.balance
            ?: historyList.getOrNull(1)?.balance

        val estimatedDaysLeft = estimateDaysLeft(config.cachedBalance, historyList)
        val roomDisplay = config.room.name.ifBlank { "${config.building.name} ${config.room.value}".trim() }

        return ElectricityWidgetSnapshot(
            isConfigured = true,
            roomName = roomDisplay,
            balance = config.cachedBalance,
            lastUpdated = config.lastUpdated,
            yesterdayBalance = yesterdayBalance,
            estimatedDaysLeft = estimatedDaysLeft,
            isTokenExpired = false,
            errorMessage = null,
        )
    }

    /**
     * 基于近 7 天历史记录估算可用天数（仅统计净消耗区间，忽略充值跳涨）。
     */
    private fun estimateDaysLeft(
        currentBalance: Double?,
        historyDesc: List<ElectricityHistory>,
    ): Int? {
        if (currentBalance == null || currentBalance <= 0.0 || historyDesc.size < 2) return null
        val sortedAsc = historyDesc.sortedBy { it.recordedAt }
        val cutoff = System.currentTimeMillis() - 7L * ONE_DAY_MS
        val recent = sortedAsc.filter { it.recordedAt >= cutoff }.takeIf { it.size >= 2 } ?: sortedAsc

        var totalConsumed = 0.0
        var totalDurationMs = 0L
        for (i in 1 until recent.size) {
            val prev = recent[i - 1]
            val curr = recent[i]
            val dt = curr.recordedAt - prev.recordedAt
            val drop = prev.balance - curr.balance
            if (dt > 0L && drop > 0.0) {
                totalConsumed += drop
                totalDurationMs += dt
            }
        }
        if (totalConsumed <= 0.05 || totalDurationMs < 6L * 3600L * 1000L) return null
        val dailyAvg = totalConsumed / (totalDurationMs.toDouble() / ONE_DAY_MS.toDouble())
        if (dailyAvg <= 0.05) return null
        return ceil(currentBalance / dailyAvg).toInt().coerceIn(1, 999)
    }

    private suspend fun showToast(context: Context, text: String) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderAllWidgets(context: Context, snapshot: ElectricityWidgetSnapshot) {
        val appWidgetManager = AppWidgetManager.getInstance(context)

        val compactComponent = ComponentName(context, ElectricityWidgetProvider.Compact::class.java)
        val compactIds = appWidgetManager.getAppWidgetIds(compactComponent)
        compactIds.forEach { widgetId ->
            val options = appWidgetManager.getAppWidgetOptions(widgetId)
            val compactViews = ElectricityWidgetRenderer.renderCompact(context, snapshot)
            WidgetSizingHelper.applySquarePadding(context, compactViews, options)
            appWidgetManager.updateAppWidget(widgetId, compactViews)
        }

        val detailedComponent = ComponentName(context, ElectricityWidgetProvider.Detailed::class.java)
        val detailedIds = appWidgetManager.getAppWidgetIds(detailedComponent)
        if (detailedIds.isNotEmpty()) {
            val detailedViews = ElectricityWidgetRenderer.renderDetailed(context, snapshot)
            appWidgetManager.updateAppWidget(detailedIds, detailedViews)
        }
    }
}
