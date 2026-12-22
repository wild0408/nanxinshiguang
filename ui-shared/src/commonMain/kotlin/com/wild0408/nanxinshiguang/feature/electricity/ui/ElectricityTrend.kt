package com.wild0408.nanxinshiguang.feature.electricity.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.electricity_trend_range_days30
import com.wild0408.nanxinshiguang.uishared.resources.electricity_trend_range_days7
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Instant

enum class ElectricityTrendRange(val labelRes: StringResource) {
    DAYS_7(Res.string.electricity_trend_range_days7),
    DAYS_30(Res.string.electricity_trend_range_days30),
}

enum class ElectricityChartMode(val label: String) {
    BALANCE("剩余电量"),
    DAILY_USAGE("每日耗电"),
}

@Immutable
data class ElectricityTrendPoint(
    val time: Long,
    val balance: Double,
    val isRecharge: Boolean = false,
)

@Immutable
data class ElectricityDailyUsagePoint(
    val time: Long,
    val usedKwh: Double,
    val endBalance: Double,
)

fun List<Pair<Long, Double>>.withoutConsecutiveDuplicates(): List<Pair<Long, Double>> =
    fold(mutableListOf()) { result, item ->
        if (result.lastOrNull()?.second != item.second) result += item
        result
    }

fun List<Pair<Long, Double>>.forRange(range: ElectricityTrendRange): List<ElectricityTrendPoint> {
    val zone = TimeZone.currentSystemDefault()
    val grouped = groupBy { (time, _) ->
        val date = Instant.fromEpochMilliseconds(time).toLocalDateTime(zone)
        "${date.year}-${date.month.number}-${date.day}"
    }
    val days = if (range == ElectricityTrendRange.DAYS_7) 7 else 30
    val latestTime = maxOfOrNull { it.first } ?: return emptyList()
    val sorted = grouped.values.map { entries ->
        val latest = entries.maxBy { it.first }
        latest.first to latest.second
    }.filter { it.first >= latestTime - days * 24L * 60L * 60L * 1000L }.sortedBy { it.first }

    return sorted.mapIndexed { idx, (time, balance) ->
        val prevBalance = sorted.getOrNull(idx - 1)?.second
        val isRecharge = prevBalance != null && (balance - prevBalance) > 0.5
        ElectricityTrendPoint(time = time, balance = balance, isRecharge = isRecharge)
    }
}

/**
 * 按天计算每日实际耗电量（自动过滤充值造成的余额跳升）。
 */
fun List<ElectricityTrendPoint>.toDailyUsagePoints(): List<ElectricityDailyUsagePoint> {
    if (size < 2) return emptyList()
    val result = ArrayList<ElectricityDailyUsagePoint>(size - 1)
    for (i in 1 until size) {
        val prev = this[i - 1]
        val curr = this[i]
        val drop = (prev.balance - curr.balance).coerceAtLeast(0.0)
        result += ElectricityDailyUsagePoint(
            time = curr.time,
            usedKwh = drop,
            endBalance = curr.balance,
        )
    }
    return result
}
