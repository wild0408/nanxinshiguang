package com.wild0408.nanxinshiguang.feature.electricity.data

import kotlin.math.roundToInt

/**
 * 宿舍电费近 7 天消耗与剩余可用天数预测结果。
 */
data class ElectricityForecast(
    val currentBalanceKwh: Double,
    val dailyUsageKwh: Double?,
    val estimatedDaysLeft: Double?,
    val isLowBalance: Boolean,
    val isUrgentDaysLeft: Boolean,
    val thresholdKwh: Double,
) {
    val estimatedDaysRounded: Int?
        get() = estimatedDaysLeft?.roundToInt()?.coerceIn(0, 999)
}

/**
 * 校园一卡通低余额预警判定结果。
 */
data class CampusCardBalanceAlert(
    val currentBalanceYuan: Double,
    val thresholdYuan: Double,
    val isLowBalance: Boolean,
)

/**
 * 跨平台电费 / 一卡通低余额预警与剩余天数预测引擎（纯 Kotlin，四端通用）。
 */
object BalanceForecastEngine {
    const val DEFAULT_ELECTRICITY_THRESHOLD_KWH = 15.0
    const val DEFAULT_CAMPUS_CARD_THRESHOLD_YUAN = 20.0
    const val URGENT_DAYS_THRESHOLD = 3.0
    const val ALERT_COOLDOWN_MS = 24L * 60L * 60L * 1000L
    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L
    private const val ONE_DAY_MS = 86_400_000.0

    /**
     * 基于历史电量采样点 `(timestampMs, balanceKwh)` 计算近 7 天日均耗电与预计可用天数：
     * - 自动忽略充值引起的电量跳涨（仅累计 `prev - next > 0` 的净消耗）；
     * - 当日均耗电过低（< 0.05 度/天）或样本不足 2 条时仅返回低余额阈值判定。
     */
    fun forecastElectricity(
        currentBalanceKwh: Double,
        history: List<Pair<Long, Double>>,
        thresholdKwh: Double = DEFAULT_ELECTRICITY_THRESHOLD_KWH,
        nowMillis: Long? = null,
    ): ElectricityForecast {
        val sorted = history.sortedBy { it.first }
        val anchorNow = nowMillis ?: sorted.lastOrNull()?.first ?: 0L
        val windowStart = anchorNow - SEVEN_DAYS_MS
        val recent = sorted.filter { it.first >= windowStart }

        var dailyUsage: Double? = null
        if (recent.size >= 2) {
            var totalDrop = 0.0
            for (i in 1 until recent.size) {
                val diff = recent[i - 1].second - recent[i].second
                if (diff > 0.0) {
                    totalDrop += diff
                }
            }
            val spanDays = ((recent.last().first - recent.first().first).toDouble() / ONE_DAY_MS)
                .coerceAtLeast(1.0)
            if (totalDrop > 0.05) {
                val avg = totalDrop / spanDays
                if (avg >= 0.05) {
                    dailyUsage = avg
                }
            }
        }

        val estimatedDays = if (dailyUsage != null && currentBalanceKwh > 0.0) {
            (currentBalanceKwh / dailyUsage).coerceIn(0.0, 999.0)
        } else if (dailyUsage != null && currentBalanceKwh <= 0.0) {
            0.0
        } else {
            null
        }

        val lowByThreshold = thresholdKwh > 0.0 && currentBalanceKwh <= thresholdKwh
        val urgentDays = estimatedDays != null && estimatedDays <= URGENT_DAYS_THRESHOLD

        return ElectricityForecast(
            currentBalanceKwh = currentBalanceKwh,
            dailyUsageKwh = dailyUsage,
            estimatedDaysLeft = estimatedDays,
            isLowBalance = lowByThreshold,
            isUrgentDaysLeft = urgentDays,
            thresholdKwh = thresholdKwh,
        )
    }

    fun evaluateCampusCardAlert(
        currentBalanceYuan: Double,
        thresholdYuan: Double = DEFAULT_CAMPUS_CARD_THRESHOLD_YUAN,
    ): CampusCardBalanceAlert = CampusCardBalanceAlert(
        currentBalanceYuan = currentBalanceYuan,
        thresholdYuan = thresholdYuan,
        isLowBalance = thresholdYuan > 0.0 && currentBalanceYuan <= thresholdYuan,
    )

    fun shouldNotify(
        isLow: Boolean,
        lastNotifiedAtMs: Long,
        nowMillis: Long,
        cooldownMs: Long = ALERT_COOLDOWN_MS,
    ): Boolean {
        if (!isLow) return false
        if (lastNotifiedAtMs <= 0L) return true
        return nowMillis - lastNotifiedAtMs >= cooldownMs
    }
}
