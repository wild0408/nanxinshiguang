package com.wild0408.nanxinshiguang.core.ui.utils

import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong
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
