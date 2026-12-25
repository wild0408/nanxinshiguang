package com.wild0408.nanxinshiguang.feature.schedule.ui

import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.data.model.schedule_style.ScheduleModeProto
import com.wild0408.nanxinshiguang.feature.schedule.data.timeToSharedGridScale
import kotlinx.datetime.LocalTime

internal fun timeToGridScale(
    time: LocalTime,
    timeSlots: List<TimeSlot>,
    mode: ScheduleModeProto,
): Float = timeToSharedGridScale(time, timeSlots.map { it.toScheduleTimeSlotModel() }, mode.toSharedGridMode())

/**
 * 反向坐标时间换算器
 * 将 Layout 的浮点偏移量 (0f..maxSection) 完美逆向转换为真实的物理 LocalTime
 */
internal fun gridScaleToTime(
    gridSection: Float,
    timeSlots: List<TimeSlot>,
    mode: ScheduleModeProto,
): LocalTime {
    return when (mode) {
        ScheduleModeProto.TIME_24H_MODE -> {
            val totalMinutes = (gridSection * 60f).toInt().coerceIn(0, 24 * 60 - 1)
            val hour = totalMinutes / 60
            val minute = totalMinutes % 60
            LocalTime(hour, minute)
        }
        ScheduleModeProto.SECTION_MODE -> {
            if (timeSlots.isEmpty()) return LocalTime(8, 0)
            val sortedSlots = timeSlots.sortedBy { it.number }

            val targetScale = gridSection + 1.0f
            val integerPart = targetScale.toInt()
            val fraction = targetScale - integerPart

            val matchedSlot = sortedSlots.find { it.number == integerPart }
            if (matchedSlot != null) {
                val sTime = LocalTime.parse(matchedSlot.startTime)
                val eTime = LocalTime.parse(matchedSlot.endTime)
                val totalDuration = (eTime.toSecondOfDay() - sTime.toSecondOfDay()) / 60
                val addedMinutes = (fraction * totalDuration).toInt()
                val totalSeconds = sTime.toSecondOfDay() + addedMinutes * 60
                val finalHour = (totalSeconds / 3600) % 24
                val finalMinute = (totalSeconds % 3600) / 60
                LocalTime(finalHour, finalMinute)
            } else {
                if (integerPart < sortedSlots.first().number) {
                    LocalTime.parse(sortedSlots.first().startTime)
                } else {
                    LocalTime.parse(sortedSlots.last().endTime)
                }
            }
        }
    }
}
