package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import kotlinx.coroutines.delay
import kotlinx.datetime.*
import kotlin.time.Clock

@Composable
fun rememberCampusTime(): LocalDateTime {
    val now by produceState(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())) {
        while (true) {
            delay(60_000L - Clock.System.now().toEpochMilliseconds() % 60_000L)
            value = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        }
    }
    return now
}

fun upcoming(snapshot: ExamScheduleSnapshot?, today: LocalDate) =
    snapshot?.exams.orEmpty().mapNotNull { exam ->
        val day = runCatching { LocalDate.parse(exam.date.trim()) }.getOrNull() ?: return@mapNotNull null
        if (day < today) null else UpcomingExamBrief(exam, today.daysUntil(day))
    }.sortedWith(compareBy({ it.daysUntil }, { it.record.startTime }))
