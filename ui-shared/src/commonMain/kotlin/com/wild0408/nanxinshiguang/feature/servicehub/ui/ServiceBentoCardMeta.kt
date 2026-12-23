package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceNowBrief
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceSectionPresets
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.calendar_today_24px
import com.wild0408.nanxinshiguang.uishared.resources.class_24px
import com.wild0408.nanxinshiguang.uishared.resources.credit_card_24px
import com.wild0408.nanxinshiguang.uishared.resources.directions_bus_24px
import com.wild0408.nanxinshiguang.uishared.resources.electricity_24px
import com.wild0408.nanxinshiguang.uishared.resources.event_available_24px
import com.wild0408.nanxinshiguang.uishared.resources.favorite_24px
import com.wild0408.nanxinshiguang.uishared.resources.ic_bulletin
import com.wild0408.nanxinshiguang.uishared.resources.inventory_2_24px
import com.wild0408.nanxinshiguang.uishared.resources.list_alt_24px
import com.wild0408.nanxinshiguang.uishared.resources.local_library_24px
import com.wild0408.nanxinshiguang.uishared.resources.map_24px
import com.wild0408.nanxinshiguang.uishared.resources.pedal_bike_24px
import com.wild0408.nanxinshiguang.uishared.resources.schedule_24px
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_no_upcoming
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_section_header_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_section_header_name
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_sevenma_scan
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_view_detail
import com.wild0408.nanxinshiguang.uishared.resources.service_booking_badge
import com.wild0408.nanxinshiguang.uishared.resources.service_booking_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_booking_title
import com.wild0408.nanxinshiguang.uishared.resources.service_bulletin_empty_hint
import com.wild0408.nanxinshiguang.uishared.resources.service_bulletin_subscribed
import com.wild0408.nanxinshiguang.uishared.resources.service_bus_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_campus_map_badge
import com.wild0408.nanxinshiguang.uishared.resources.service_campus_map_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_campus_map_title
import com.wild0408.nanxinshiguang.uishared.resources.service_card_badge_lost
import com.wild0408.nanxinshiguang.uishared.resources.service_card_bank_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_card_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_card_lost_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_card_title
import com.wild0408.nanxinshiguang.uishared.resources.service_card_view_balance
import com.wild0408.nanxinshiguang.uishared.resources.service_day_today
import com.wild0408.nanxinshiguang.uishared.resources.service_day_tomorrow
import com.wild0408.nanxinshiguang.uishared.resources.service_days_later_compact
import com.wild0408.nanxinshiguang.uishared.resources.service_earned_credits_format
import com.wild0408.nanxinshiguang.uishared.resources.service_elec_badge_low
import com.wild0408.nanxinshiguang.uishared.resources.service_elec_bind_action
import com.wild0408.nanxinshiguang.uishared.resources.service_elec_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_elec_query_action
import com.wild0408.nanxinshiguang.uishared.resources.service_elec_value_format
import com.wild0408.nanxinshiguang.uishared.resources.service_exam_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_exam_title
import com.wild0408.nanxinshiguang.uishared.resources.service_express_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_express_pending_badge
import com.wild0408.nanxinshiguang.uishared.resources.service_express_title
import com.wild0408.nanxinshiguang.uishared.resources.service_free_classroom_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_free_classroom_title
import com.wild0408.nanxinshiguang.uishared.resources.service_gpa_format
import com.wild0408.nanxinshiguang.uishared.resources.service_grade_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_library_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_library_title
import com.wild0408.nanxinshiguang.uishared.resources.service_now_card_title
import com.wild0408.nanxinshiguang.uishared.resources.service_pocket_uni_title
import com.wild0408.nanxinshiguang.uishared.resources.service_pu_credit_badge
import com.wild0408.nanxinshiguang.uishared.resources.service_pu_credit_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_pu_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_pu_logged_in
import com.wild0408.nanxinshiguang.uishared.resources.service_pu_logged_in_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_section_academic
import com.wild0408.nanxinshiguang.uishared.resources.service_section_assets
import com.wild0408.nanxinshiguang.uishared.resources.service_section_bulletin
import com.wild0408.nanxinshiguang.uishared.resources.service_section_campus_life
import com.wild0408.nanxinshiguang.uishared.resources.service_section_custom_default
import com.wild0408.nanxinshiguang.uishared.resources.service_sevenma_balance_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_sevenma_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_sevenma_riding_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_sevenma_unpaid_badge
import com.wild0408.nanxinshiguang.uishared.resources.service_sevenma_unpaid_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_short_booking
import com.wild0408.nanxinshiguang.uishared.resources.service_short_bulletin
import com.wild0408.nanxinshiguang.uishared.resources.service_short_bus
import com.wild0408.nanxinshiguang.uishared.resources.service_short_card
import com.wild0408.nanxinshiguang.uishared.resources.service_short_classroom
import com.wild0408.nanxinshiguang.uishared.resources.service_short_electricity
import com.wild0408.nanxinshiguang.uishared.resources.service_short_exam
import com.wild0408.nanxinshiguang.uishared.resources.service_short_express
import com.wild0408.nanxinshiguang.uishared.resources.service_short_grade
import com.wild0408.nanxinshiguang.uishared.resources.service_short_library
import com.wild0408.nanxinshiguang.uishared.resources.service_short_map
import com.wild0408.nanxinshiguang.uishared.resources.service_short_now
import com.wild0408.nanxinshiguang.uishared.resources.service_short_pu
import com.wild0408.nanxinshiguang.uishared.resources.service_short_sevenma
import com.wild0408.nanxinshiguang.uishared.resources.service_short_weather
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_picker_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_status_logged_in
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_status_riding
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_title
import com.wild0408.nanxinshiguang.uishared.resources.title_bus_map
import com.wild0408.nanxinshiguang.uishared.resources.title_electricity_center
import com.wild0408.nanxinshiguang.uishared.resources.title_grade_center
import com.wild0408.nanxinshiguang.uishared.resources.view_agenda_24px
import com.wild0408.nanxinshiguang.uishared.resources.wb_sunny_24px
import com.wild0408.nanxinshiguang.uishared.resources.widget_express_empty_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/**
 * 跨平台服务页导航目标，由各平台宿主（Android / Desktop / iOS / HarmonyOS）映射到原生路由。
 */
sealed interface ServiceHubTarget {
    data object CampusCard : ServiceHubTarget
    data object ElectricityCenter : ServiceHubTarget
    data object GradeCenter : ServiceHubTarget
    data object ExamSchedule : ServiceHubTarget
    data object FreeClassroom : ServiceHubTarget
    data object PocketUni : ServiceHubTarget
    data class SevenMa(val autoOpenScan: Boolean = false) : ServiceHubTarget
    data object ExpressDelivery : ServiceHubTarget
    data class CampusMap(val initialQuery: String? = null) : ServiceHubTarget
    data object BusMap : ServiceHubTarget
    data object CampusBooking : ServiceHubTarget
    data object Library : ServiceHubTarget
    data object TodaySchedule : ServiceHubTarget
    data object ServiceHome : ServiceHubTarget
    data class Bulletin(val initialSubscribedTab: Boolean = false) : ServiceHubTarget
}

@Immutable
data class UpcomingExamBrief(
    val record: ExamRecord,
    val daysUntil: Int,
)

@Immutable
data class ServiceBentoRenderData(
    val portalBound: Boolean,
    val cardSummary: CampusCardSummaryCache?,
    val electricityConfigured: Boolean,
    val electricityBalance: Double?,
    val electricityRoomLabel: String?,
    val academicSummary: AcademicSummary?,
    val upcomingExams: List<UpcomingExamBrief>,
    val puAuthState: PocketUniAuthState,
    val puCreditSummary: PocketUniCreditSummary?,
    val sevenMaAuthState: SevenMaAuthState,
    val sevenMaOverviewState: SevenMaOverviewState,
    val pendingExpressParcels: List<ExpressParcel>,
    val weatherState: CampusWeatherState,
    val nowBrief: ServiceNowBrief,
    val bulletinItems: List<BulletinItem>,
    val bulletinReadIds: Set<String>,
    val bulletinLoading: Boolean,
    val bulletinError: String?,
    val bulletinHasSubscription: Boolean,
    val supportsRideScan: Boolean = true,
    val examHint: String? = null,
)

@Immutable
internal data class ServiceCardMeta(
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val heroValue: String,
    val isNumericHero: Boolean,
    val icon: DrawableResource,
    val accent: Color,
    val target: ServiceHubTarget,
    val badgeText: String? = null,
    val badgeColor: Color = accent,
    val tinyBadge: String? = null,
)

fun targetForCardType(type: ServiceCardType): ServiceHubTarget = when (type) {
    ServiceCardType.CAMPUS_CARD -> ServiceHubTarget.CampusCard
    ServiceCardType.ELECTRICITY -> ServiceHubTarget.ElectricityCenter
    ServiceCardType.GRADE -> ServiceHubTarget.GradeCenter
    ServiceCardType.EXAM -> ServiceHubTarget.ExamSchedule
    ServiceCardType.FREE_CLASSROOM -> ServiceHubTarget.FreeClassroom
    ServiceCardType.POCKET_UNI -> ServiceHubTarget.PocketUni
    ServiceCardType.SEVEN_MA -> ServiceHubTarget.SevenMa()
    ServiceCardType.EXPRESS -> ServiceHubTarget.ExpressDelivery
    ServiceCardType.CAMPUS_MAP -> ServiceHubTarget.CampusMap()
    ServiceCardType.BUS_MAP -> ServiceHubTarget.BusMap
    ServiceCardType.BOOKING -> ServiceHubTarget.CampusBooking
    ServiceCardType.LIBRARY -> ServiceHubTarget.Library
    ServiceCardType.WEATHER -> ServiceHubTarget.ServiceHome
    ServiceCardType.NOW_ACTION -> ServiceHubTarget.TodaySchedule
    ServiceCardType.BULLETIN -> ServiceHubTarget.Bulletin()
    ServiceCardType.SECTION_HEADER -> ServiceHubTarget.ServiceHome
}

@Composable
fun resolveSectionTitle(item: ServiceLayoutItem): String {
    item.customTitle?.takeIf { it.isNotBlank() }?.let { return it }
    return resolvePresetSectionTitle(item.sectionPresetKey)
}

@Composable
internal fun resolvePresetSectionTitle(presetKey: String?): String = when (presetKey) {
    ServiceSectionPresets.ASSETS -> stringResource(Res.string.service_section_assets)
    ServiceSectionPresets.ACADEMIC -> stringResource(Res.string.service_section_academic)
    ServiceSectionPresets.CAMPUS_LIFE -> stringResource(Res.string.service_section_campus_life)
    ServiceSectionPresets.BULLETIN -> stringResource(Res.string.service_section_bulletin)
    else -> stringResource(Res.string.service_section_custom_default)
}

@Composable
internal fun resolveServiceCardMeta(
    type: ServiceCardType,
    data: ServiceBentoRenderData,
): ServiceCardMeta = when (type) {
    ServiceCardType.CAMPUS_CARD -> {
        val active = if (data.portalBound) data.cardSummary else null
        val isLost = active?.isLost == true
        val accent = if (isLost) BentoAlertRed else BentoBoundGreen
        val value = active?.let { "¥${formatDecimal(it.elecBalanceYuan, 2)}" }
            ?: stringResource(Res.string.service_card_view_balance)
        val maskedBankAcc = active?.maskedBankAcc
        val sub = when {
            isLost -> stringResource(Res.string.service_card_lost_subtitle)
            maskedBankAcc != null -> stringResource(Res.string.service_card_bank_subtitle, maskedBankAcc)
            else -> stringResource(Res.string.service_card_default_subtitle)
        }
        ServiceCardMeta(
            title = stringResource(Res.string.service_card_title),
            shortTitle = stringResource(Res.string.service_short_card),
            subtitle = if (active != null) "$value · $sub" else sub,
            heroValue = value,
            isNumericHero = active != null,
            icon = Res.drawable.credit_card_24px,
            accent = accent,
            target = ServiceHubTarget.CampusCard,
            badgeText = if (isLost) stringResource(Res.string.service_card_badge_lost) else null,
            badgeColor = BentoAlertRed,
            tinyBadge = if (isLost) "!" else null,
        )
    }

    ServiceCardType.ELECTRICITY -> {
        val bal = data.electricityBalance
        val isLow = bal != null && bal < 15.0
        val accent = if (isLow) BentoAlertRed else BentoWarmAmber
        val value = when {
            bal != null -> stringResource(Res.string.service_elec_value_format, formatDecimal(bal, 1))
            data.electricityConfigured -> stringResource(Res.string.service_elec_query_action)
            else -> stringResource(Res.string.service_elec_bind_action)
        }
        val defaultSub = stringResource(Res.string.service_elec_default_subtitle)
        val roomSub = data.electricityRoomLabel?.takeIf { it.isNotBlank() } ?: defaultSub
        ServiceCardMeta(
            title = stringResource(Res.string.title_electricity_center),
            shortTitle = stringResource(Res.string.service_short_electricity),
            subtitle = if (bal != null) "$value · $roomSub" else roomSub,
            heroValue = value,
            isNumericHero = bal != null,
            icon = Res.drawable.electricity_24px,
            accent = accent,
            target = ServiceHubTarget.ElectricityCenter,
            badgeText = if (isLow) stringResource(Res.string.service_elec_badge_low) else null,
            badgeColor = BentoAlertRed,
            tinyBadge = if (isLow) "!" else null,
        )
    }

    ServiceCardType.GRADE -> {
        val s = data.academicSummary
        val gpa = s?.gpa?.trim()?.takeIf { it.isNotBlank() }
        val credits = s?.earnedCredits?.trim()?.takeIf { it.isNotBlank() }
        val parts = buildList {
            gpa?.let { add(stringResource(Res.string.service_gpa_format, it)) }
            credits?.let { add(stringResource(Res.string.service_earned_credits_format, it)) }
        }
        val subtitle = parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
            ?: stringResource(Res.string.service_grade_default_subtitle)
        ServiceCardMeta(
            title = stringResource(Res.string.title_grade_center),
            shortTitle = stringResource(Res.string.service_short_grade),
            subtitle = subtitle,
            heroValue = gpa ?: stringResource(Res.string.service_bento_view_detail),
            isNumericHero = gpa != null,
            icon = Res.drawable.list_alt_24px,
            accent = BentoAcademicIndigo,
            target = ServiceHubTarget.GradeCenter,
            badgeText = gpa?.let { "GPA $it" },
            badgeColor = BentoAcademicIndigo,
        )
    }

    ServiceCardType.EXAM -> {
        val next = data.upcomingExams.firstOrNull()
        val badge = next?.let {
            when (it.daysUntil) {
                0 -> stringResource(Res.string.service_day_today)
                1 -> stringResource(Res.string.service_day_tomorrow)
                else -> stringResource(Res.string.service_days_later_compact, it.daysUntil)
            }
        }
        val urgent = next != null && next.daysUntil <= 3
        val badgeColor = if (urgent) BentoAlertRed else BentoExamViolet
        val subtitle = next?.let {
            "${it.record.courseName} · ${it.record.location.ifBlank { it.record.date }}"
        } ?: stringResource(Res.string.service_exam_default_subtitle)
        ServiceCardMeta(
            title = stringResource(Res.string.service_exam_title),
            shortTitle = stringResource(Res.string.service_short_exam),
            subtitle = subtitle,
            heroValue = badge ?: data.examHint ?: stringResource(Res.string.service_bento_no_upcoming),
            isNumericHero = next != null,
            icon = Res.drawable.calendar_today_24px,
            accent = BentoExamViolet,
            target = ServiceHubTarget.ExamSchedule,
            badgeText = badge,
            badgeColor = badgeColor,
            tinyBadge = next?.let { if (it.daysUntil == 0) "今" else "${it.daysUntil}天" },
        )
    }

    ServiceCardType.FREE_CLASSROOM -> ServiceCardMeta(
        title = stringResource(Res.string.service_free_classroom_title),
        shortTitle = stringResource(Res.string.service_short_classroom),
        subtitle = stringResource(Res.string.service_free_classroom_subtitle),
        heroValue = stringResource(Res.string.service_free_classroom_title),
        isNumericHero = false,
        icon = Res.drawable.class_24px,
        accent = BentoRoomTeal,
        target = ServiceHubTarget.FreeClassroom,
    )

    ServiceCardType.POCKET_UNI -> {
        val loggedIn = data.puAuthState is PocketUniAuthState.LoggedIn
        val summary = data.puCreditSummary
        val badge = when {
            loggedIn && summary != null ->
                stringResource(Res.string.service_pu_credit_badge, formatDecimal(summary.totalCredit, 1))
            loggedIn -> stringResource(Res.string.service_pu_logged_in)
            else -> null
        }
        val sub = when {
            loggedIn && summary != null ->
                stringResource(
                    Res.string.service_pu_credit_subtitle,
                    formatDecimal(summary.activityCredit, 1),
                    formatDecimal(summary.applyCredit, 1),
                )
            loggedIn -> stringResource(Res.string.service_pu_logged_in_subtitle)
            else -> stringResource(Res.string.service_pu_default_subtitle)
        }
        ServiceCardMeta(
            title = stringResource(Res.string.service_pocket_uni_title),
            shortTitle = stringResource(Res.string.service_short_pu),
            subtitle = sub,
            heroValue = if (loggedIn && summary != null) {
                formatDecimal(summary.totalCredit, 1)
            } else {
                stringResource(Res.string.service_bento_view_detail)
            },
            isNumericHero = loggedIn && summary != null,
            icon = Res.drawable.favorite_24px,
            accent = BentoPocketUniRose,
            target = ServiceHubTarget.PocketUni,
            badgeText = badge,
            badgeColor = if (loggedIn) BentoBoundGreen else BentoPocketUniRose,
        )
    }

    ServiceCardType.SEVEN_MA -> {
        val loggedIn = data.sevenMaAuthState is SevenMaAuthState.LoggedIn
        val auth = data.sevenMaOverviewState.authority
        val order = auth?.order
        val balance = data.sevenMaOverviewState.profile?.balance?.takeIf { it.isNotBlank() }
        val badge: String?
        val badgeColor: Color
        val subtitle: String
        val hero: String
        val isNum: Boolean
        when {
            loggedIn && auth?.isRiding == true -> {
                badge = stringResource(Res.string.sevenma_status_riding)
                badgeColor = BentoBoundGreen
                subtitle = order?.carNumber?.takeIf { it.isNotBlank() }?.let {
                    stringResource(Res.string.service_sevenma_riding_subtitle, it)
                } ?: stringResource(Res.string.service_sevenma_default_subtitle)
                hero = order?.carNumber?.takeIf { it.isNotBlank() } ?: badge
                isNum = false
            }
            loggedIn && auth?.hasUnpaidOrder == true && order != null -> {
                badge = stringResource(Res.string.service_sevenma_unpaid_badge, order.orderAmount)
                badgeColor = BentoAlertRed
                subtitle = stringResource(Res.string.service_sevenma_unpaid_subtitle)
                hero = "¥${order.orderAmount}"
                isNum = true
            }
            loggedIn -> {
                badge = stringResource(Res.string.sevenma_status_logged_in)
                badgeColor = BentoBoundGreen
                subtitle = if (balance != null) {
                    stringResource(Res.string.service_sevenma_balance_subtitle, balance)
                } else {
                    stringResource(Res.string.service_sevenma_default_subtitle)
                }
                hero = balance?.let { "¥$it" } ?: badge
                isNum = balance != null
            }
            else -> {
                badge = null
                badgeColor = BentoBusBlue
                subtitle = stringResource(Res.string.service_sevenma_default_subtitle)
                hero = if (data.supportsRideScan) stringResource(Res.string.service_bento_sevenma_scan) else "登录"
                isNum = false
            }
        }
        ServiceCardMeta(
            title = stringResource(Res.string.sevenma_title),
            shortTitle = stringResource(Res.string.service_short_sevenma),
            subtitle = subtitle,
            heroValue = hero,
            isNumericHero = isNum,
            icon = Res.drawable.pedal_bike_24px,
            accent = BentoBusBlue,
            target = ServiceHubTarget.SevenMa(),
            badgeText = badge,
            badgeColor = badgeColor,
            tinyBadge = when {
                loggedIn && auth?.isRiding == true -> "骑"
                loggedIn && auth?.hasUnpaidOrder == true -> "!"
                else -> null
            },
        )
    }

    ServiceCardType.EXPRESS -> {
        val pending = data.pendingExpressParcels
        val latest = pending.firstOrNull()
        val badge = pending.size.takeIf { it > 0 }?.let {
            stringResource(Res.string.service_express_pending_badge, it)
        }
        ServiceCardMeta(
            title = stringResource(Res.string.service_express_title),
            shortTitle = stringResource(Res.string.service_short_express),
            subtitle = latest?.let { "${it.pickupCode} · ${it.station}" }
                ?: stringResource(Res.string.service_express_default_subtitle),
            heroValue = latest?.pickupCode ?: stringResource(Res.string.widget_express_empty_title),
            isNumericHero = latest != null,
            icon = Res.drawable.inventory_2_24px,
            accent = BentoExpressAmber,
            target = ServiceHubTarget.ExpressDelivery,
            badgeText = badge,
            badgeColor = BentoExpressAmber,
            tinyBadge = pending.size.takeIf { it > 0 }?.toString(),
        )
    }

    ServiceCardType.WEATHER -> {
        val snap = data.weatherState.snapshot
        val accent = snap?.let { weatherAccentColor(it.condition) } ?: WeatherSunAmber
        val cond = snap?.let { weatherConditionLabel(it.condition) }
        val subtitle = if (snap != null && cond != null) {
            "${formatTemp(snap.temperatureC)} · $cond · ${formatTemp(snap.todayMinC)}~${formatTemp(snap.todayMaxC)}"
        } else {
            stringResource(Res.string.service_weather_picker_subtitle)
        }
        ServiceCardMeta(
            title = stringResource(Res.string.service_weather_title),
            shortTitle = stringResource(Res.string.service_short_weather),
            subtitle = subtitle,
            heroValue = snap?.let { formatTemp(it.temperatureC) } ?: "--°",
            isNumericHero = snap != null,
            icon = Res.drawable.wb_sunny_24px,
            accent = accent,
            target = ServiceHubTarget.ServiceHome,
            badgeText = cond,
            badgeColor = accent,
        )
    }

    ServiceCardType.NOW_ACTION -> {
        val accent = nowBriefAccent(data.nowBrief.tone)
        ServiceCardMeta(
            title = stringResource(Res.string.service_now_card_title),
            shortTitle = stringResource(Res.string.service_short_now),
            subtitle = "${data.nowBrief.badge} · ${data.nowBrief.headline}",
            heroValue = data.nowBrief.headline,
            isNumericHero = false,
            icon = Res.drawable.schedule_24px,
            accent = accent,
            target = targetForNowChip(data.nowBrief.primaryAction),
            badgeText = data.nowBrief.badge,
            badgeColor = accent,
        )
    }

    ServiceCardType.CAMPUS_MAP -> ServiceCardMeta(
        title = stringResource(Res.string.service_campus_map_title),
        shortTitle = stringResource(Res.string.service_short_map),
        subtitle = stringResource(Res.string.service_campus_map_subtitle),
        heroValue = stringResource(Res.string.service_campus_map_title),
        isNumericHero = false,
        icon = Res.drawable.map_24px,
        accent = BentoBoundGreen,
        target = ServiceHubTarget.CampusMap(),
        badgeText = stringResource(Res.string.service_campus_map_badge),
        badgeColor = BentoBoundGreen,
    )

    ServiceCardType.BUS_MAP -> ServiceCardMeta(
        title = stringResource(Res.string.title_bus_map),
        shortTitle = stringResource(Res.string.service_short_bus),
        subtitle = stringResource(Res.string.service_bus_subtitle),
        heroValue = stringResource(Res.string.title_bus_map),
        isNumericHero = false,
        icon = Res.drawable.directions_bus_24px,
        accent = BentoBusBlue,
        target = ServiceHubTarget.BusMap,
    )

    ServiceCardType.BOOKING -> ServiceCardMeta(
        title = stringResource(Res.string.service_booking_title),
        shortTitle = stringResource(Res.string.service_short_booking),
        subtitle = stringResource(Res.string.service_booking_subtitle),
        heroValue = stringResource(Res.string.service_booking_title),
        isNumericHero = false,
        icon = Res.drawable.event_available_24px,
        accent = BentoBookingOrange,
        target = ServiceHubTarget.CampusBooking,
        badgeText = stringResource(Res.string.service_booking_badge),
        badgeColor = BentoBookingOrange,
    )

    ServiceCardType.LIBRARY -> ServiceCardMeta(
        title = stringResource(Res.string.service_library_title),
        shortTitle = stringResource(Res.string.service_short_library),
        subtitle = stringResource(Res.string.service_library_subtitle),
        heroValue = stringResource(Res.string.service_library_title),
        isNumericHero = false,
        icon = Res.drawable.local_library_24px,
        accent = BentoLibraryEmerald,
        target = ServiceHubTarget.Library,
    )

    ServiceCardType.BULLETIN -> {
        val unreadCount = data.bulletinItems.count { it.id !in data.bulletinReadIds }
        val latest = data.bulletinItems.firstOrNull()
        ServiceCardMeta(
            title = stringResource(Res.string.service_section_bulletin),
            shortTitle = stringResource(Res.string.service_short_bulletin),
            subtitle = latest?.title ?: stringResource(Res.string.service_bulletin_empty_hint),
            heroValue = latest?.title ?: stringResource(Res.string.service_section_bulletin),
            isNumericHero = false,
            icon = Res.drawable.ic_bulletin,
            accent = BentoBulletinBlue,
            target = ServiceHubTarget.Bulletin(),
            badgeText = if (data.bulletinHasSubscription) stringResource(Res.string.service_bulletin_subscribed) else null,
            badgeColor = BentoBoundGreen,
            tinyBadge = unreadCount.takeIf { it > 0 }?.toString(),
        )
    }

    ServiceCardType.SECTION_HEADER -> ServiceCardMeta(
        title = stringResource(Res.string.service_bento_section_header_name),
        shortTitle = stringResource(Res.string.service_bento_section_header_name),
        subtitle = stringResource(Res.string.service_bento_section_header_desc),
        heroValue = "",
        isNumericHero = false,
        icon = Res.drawable.view_agenda_24px,
        accent = BentoAcademicIndigo,
        target = ServiceHubTarget.ServiceHome,
    )
}
