package com.wild0408.nanxinshiguang.core.ui.utils

import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * 跨平台纯 Kotlin 数字/日期格式化工具（替代 JVM `String.format` / `SimpleDateFormat`）。
 */
fun formatDecimal(
    value: Double,
    decimals: Int,
    signed: Boolean = false,
): String {
    if (decimals <= 0) {
        val rounded = value.roundToLong()
        val prefix = when {
            rounded < 0L -> "-"
            signed && rounded > 0L -> "+"
            signed -> "+"
            else -> ""
        }
        return "$prefix${abs(rounded)}"
    }
    val factor = 10.0.pow(decimals)
    val scaled = (value * factor).roundToLong()
    val sign = when {
        scaled < 0L -> "-"
        signed -> "+"
        else -> ""
    }
    val absScaled = abs(scaled)
    val divisor = factor.roundToLong()
    val intPart = absScaled / divisor
    val fracPart = (absScaled % divisor).toString().padStart(decimals, '0')
    return "$sign$intPart.$fracPart"
}

fun formatHourMinute(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    val h = dt.hour.toString().padStart(2, '0')
    val min = dt.minute.toString().padStart(2, '0')
    return "$h:$min"
}

fun formatMonthDay(epochMillis: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    val m = dt.month.number.toString().padStart(2, '0')
    val d = dt.day.toString().padStart(2, '0')
    return "$m-$d"
}

fun formatMonthDayHourMinute(epochMillis: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    val m = dt.month.number.toString().padStart(2, '0')
    val d = dt.day.toString().padStart(2, '0')
    val h = dt.hour.toString().padStart(2, '0')
    val min = dt.minute.toString().padStart(2, '0')
    return "$m-$d $h:$min"
}

fun formatYearMonthDayHourMinute(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    val y = dt.year.toString().padStart(4, '0')
    val m = dt.month.number.toString().padStart(2, '0')
    val d = dt.day.toString().padStart(2, '0')
    val h = dt.hour.toString().padStart(2, '0')
    val min = dt.minute.toString().padStart(2, '0')
    return "$y-$m-$d $h:$min"
}

fun formatRelativeShortTime(
    epochMillis: Long,
    yesterdayTemplateWithPlaceholder: String,
    placeholder: String = "__TIME__",
): String {
    if (epochMillis <= 0L) return ""
    val tz = TimeZone.currentSystemDefault()
    val nowDt = Clock.System.now().toLocalDateTime(tz)
    val targetDt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(tz)
    val h = targetDt.hour.toString().padStart(2, '0')
    val min = targetDt.minute.toString().padStart(2, '0')
    val hm = "$h:$min"
    val dayDiff = nowDt.date.toEpochDays() - targetDt.date.toEpochDays()
    return when {
        dayDiff == 0L -> hm
        dayDiff == 1L -> yesterdayTemplateWithPlaceholder.replace(placeholder, hm)
        nowDt.year == targetDt.year -> {
            val m = targetDt.month.number.toString().padStart(2, '0')
            val d = targetDt.day.toString().padStart(2, '0')
            "$m-$d $hm"
        }
        else -> {
            val y = targetDt.year.toString().padStart(4, '0')
            val m = targetDt.month.number.toString().padStart(2, '0')
            val d = targetDt.day.toString().padStart(2, '0')
            "$y-$m-$d"
        }
    }
}
