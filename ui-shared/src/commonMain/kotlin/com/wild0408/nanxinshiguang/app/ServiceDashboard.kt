package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.servicehub.data.*
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceBentoRenderData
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

private fun MultiplatformScheduleState.slotsFor(date: LocalDate, start: LocalDate): List<NowCourseSlot> {
    val day = start.daysUntil(date)
    if (day < 0) return emptyList()
    val week = day / 7 + 1
    if (week > (activeTable?.totalWeeks ?: 20)) return emptyList()
    fun minutes(value: String): Int? = runCatching { LocalTime.parse(value).toSecondOfDay() / 60 }.getOrNull()
    return activeCourses.filter { it.day == date.dayOfWeek.isoDayNumber && (it.weeks.isEmpty() || week in it.weeks) }
        .mapNotNull { course ->
            val from = timeSlots.find { it.number == course.startSection }?.startTime ?: return@mapNotNull null
            val to = timeSlots.find { it.number == course.endSection }?.endTime ?: return@mapNotNull null
            NowCourseSlot(course.name, course.position, minutes(from) ?: return@mapNotNull null,
                minutes(to) ?: return@mapNotNull null, from, to)
        }.sortedBy { it.startMinuteOfDay }
}

private fun NowQuickChip.forDashboard() = when (target) {
    NowActionTarget.SEVEN_MA_SCAN, NowActionTarget.SEVEN_MA_HOME -> NowQuickChip("查看 7MA", NowActionTarget.SEVEN_MA_HOME)
    NowActionTarget.ELECTRICITY_CENTER -> copy(label = "查看电费")
    else -> this
}

@Composable
fun serviceDashboard(
    services: CampusServices,
    now: LocalDateTime,
    schedule: MultiplatformScheduleState,
    semesterStart: LocalDate,
    weatherState: CampusWeatherState,
    expressState: ExpressState,
): ServiceBentoRenderData {
    val runtime = services.runtime
    val bulletinRepo = runtime.bulletinRepository
    val bulletinItems by bulletinRepo.previewItems.collectAsState()
    val bulletinReadIds by bulletinRepo.readIds.collectAsState()
    val bulletinLoading by bulletinRepo.previewLoading.collectAsState()
    val bulletinErrorRaw by bulletinRepo.previewError.collectAsState()
    val bulletinSubscription by bulletinRepo.subscription.collectAsState()
    val pendingParcels = remember(expressState.parcels) { expressState.parcels.filter { !it.isPickedUp } }
    val puAuth by runtime.pocketSession.auth.collectAsState()
    val puCredit by runtime.pocketSession.credit.collectAsState()
    val sevenAuth by runtime.sevenSession.auth.collectAsState()
    val seven by runtime.sevenSession.overview.collectAsState()
    val dorm = services.dorm
    val balance = dorm?.history?.lastOrNull()?.second
    val upcomingExams = upcoming(services.exams.snapshot, now.date)
    val minute = now.hour * 60 + now.minute
    val brief = remember(schedule, semesterStart, now.date, minute, weatherState.snapshot, pendingParcels, seven, balance) {
        ServiceNowBriefEngine.compute(
            NowBriefInput(
                nowMinuteOfDay = minute,
                todayCourses = schedule.slotsFor(now.date, semesterStart),
                tomorrowCourses = schedule.slotsFor(now.date.plus(1, DateTimeUnit.DAY), semesterStart),
                weather = weatherState.snapshot,
                pendingParcels = pendingParcels,
                sevenMaRiding = seven.canControlRide,
                sevenMaRidingCar = seven.authority?.order?.carNumber,
                sevenMaUnpaidAmount = seven.authority?.takeIf { it.hasUnpaidOrder }?.order?.orderAmount,
                electricityBalance = balance,
            ),
        )
    }

    return ServiceBentoRenderData(
        portalBound = services.bound,
        cardSummary = services.summary,
        electricityConfigured = dorm != null,
        electricityBalance = balance,
        electricityRoomLabel = dorm?.let { "${it.building.name} ${it.room.name}" },
        academicSummary = services.academic.summary,
        upcomingExams = upcomingExams,
        puAuthState = puAuth,
        puCreditSummary = puCredit,
        sevenMaAuthState = sevenAuth,
        sevenMaOverviewState = seven,
        pendingExpressParcels = pendingParcels,
        weatherState = weatherState,
        nowBrief = brief.copy(primaryAction = brief.primaryAction.forDashboard(),
            secondaryAction = brief.secondaryAction?.forDashboard()),
        supportsRideScan = false,
        examHint = when {
            !services.bound -> "登录查看"
            services.exams.loading -> "查询中"
            services.exams.error != null -> "点击重试"
            services.exams.snapshot == null -> "查看考试"
            else -> null
        },
        bulletinItems = bulletinItems,
        bulletinReadIds = bulletinReadIds,
        bulletinLoading = bulletinLoading,
        bulletinError = bulletinErrorRaw?.let { friendlyErrorMessageText(it, "公告加载失败") },
        bulletinHasSubscription = bulletinSubscription.hasRules,
    )
}
