package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityConfig
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceNowBrief
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceSectionPresets
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import java.util.Locale

internal val BentoBoundGreen = Color(0xFF2E9E5B)
internal val BentoAlertRed = Color(0xFFD93F3C)
internal val BentoWarmAmber = Color(0xFFE0821D)
internal val BentoAcademicIndigo = Color(0xFF4A6CF7)
internal val BentoExamViolet = Color(0xFF7B5CE6)
internal val BentoRoomTeal = Color(0xFF0E9AA7)
internal val BentoPocketUniRose = Color(0xFFDC547A)
internal val BentoBusBlue = Color(0xFF2B8AE2)
internal val BentoExpressAmber = Color(0xFFCF7A1E)
internal val BentoBookingOrange = Color(0xFFE07528)
internal val BentoLibraryEmerald = Color(0xFF1F8A70)
internal val BentoBulletinBlue = Color(0xFF3A7BD5)

@Immutable
internal data class UpcomingExamBrief(
    val record: ExamRecord,
    val daysUntil: Int,
)

@Immutable
internal data class ServiceBentoRenderData(
    val portalState: PortalBindingState,
    val cardSummary: CampusCardSummaryCache?,
    val electricityConfig: ElectricityConfig?,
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
)

@Immutable
internal data class ServiceCardMeta(
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val heroValue: String,
    val isNumericHero: Boolean,
    @DrawableRes val iconRes: Int,
    val accent: Color,
    val destination: Destination,
    val badgeText: String? = null,
    val badgeColor: Color = accent,
    val tinyBadge: String? = null,
)

@Composable
internal fun resolveSectionTitle(item: ServiceLayoutItem): String {
    item.customTitle?.takeIf { it.isNotBlank() }?.let { return it }
    return resolvePresetSectionTitle(item.sectionPresetKey)
}

@Composable
internal fun resolvePresetSectionTitle(presetKey: String?): String = when (presetKey) {
    ServiceSectionPresets.ASSETS -> stringResource(R.string.service_section_assets)
    ServiceSectionPresets.ACADEMIC -> stringResource(R.string.service_section_academic)
    ServiceSectionPresets.CAMPUS_LIFE -> stringResource(R.string.service_section_campus_life)
    ServiceSectionPresets.BULLETIN -> stringResource(R.string.service_section_bulletin)
    else -> stringResource(R.string.service_section_custom_default)
}

@Composable
internal fun resolveServiceCardMeta(
    type: ServiceCardType,
    data: ServiceBentoRenderData,
): ServiceCardMeta = when (type) {
    ServiceCardType.CAMPUS_CARD -> {
        val active = if (data.portalState is PortalBindingState.Bound) data.cardSummary else null
        val isLost = active?.isLost == true
        val accent = if (isLost) BentoAlertRed else BentoBoundGreen
        val value = active?.let { "¥${String.format(Locale.US, "%.2f", it.elecBalanceYuan)}" }
            ?: stringResource(R.string.service_card_view_balance)
        val maskedBankAcc = active?.maskedBankAcc
        val sub = when {
            isLost -> stringResource(R.string.service_card_lost_subtitle)
            maskedBankAcc != null -> stringResource(R.string.service_card_bank_subtitle, maskedBankAcc)
            else -> stringResource(R.string.service_card_default_subtitle)
        }
        ServiceCardMeta(
            title = stringResource(R.string.service_card_title),
            shortTitle = stringResource(R.string.service_short_card),
            subtitle = if (active != null) "$value · $sub" else sub,
            heroValue = value,
            isNumericHero = active != null,
            iconRes = R.drawable.credit_card_24px,
            accent = accent,
            destination = Destination.CampusCard,
            badgeText = if (isLost) stringResource(R.string.service_card_badge_lost) else null,
            badgeColor = BentoAlertRed,
            tinyBadge = if (isLost) "!" else null,
        )
    }

    ServiceCardType.ELECTRICITY -> {
        val cfg = data.electricityConfig
        val bal = cfg?.cachedBalance
        val isLow = bal != null && bal < 15.0
        val accent = if (isLow) BentoAlertRed else BentoWarmAmber
        val value = when {
            bal != null -> stringResource(R.string.service_elec_value_format, String.format(Locale.US, "%.1f", bal))
            cfg != null -> stringResource(R.string.service_elec_query_action)
            else -> stringResource(R.string.service_elec_bind_action)
        }
        val defaultSub = stringResource(R.string.service_elec_default_subtitle)
        val roomSub = cfg?.let {
            listOf(it.building.name, it.room.name).filter(String::isNotBlank).joinToString(" ")
        }?.takeIf { it.isNotBlank() } ?: defaultSub
        ServiceCardMeta(
            title = stringResource(R.string.title_electricity_center),
            shortTitle = stringResource(R.string.service_short_electricity),
            subtitle = if (bal != null) "$value · $roomSub" else roomSub,
            heroValue = value,
            isNumericHero = bal != null,
            iconRes = R.drawable.electricity_24px,
            accent = accent,
            destination = Destination.ElectricityCenter,
            badgeText = if (isLow) stringResource(R.string.service_elec_badge_low) else null,
            badgeColor = BentoAlertRed,
            tinyBadge = if (isLow) "!" else null,
        )
    }

    ServiceCardType.GRADE -> {
        val s = data.academicSummary
        val gpa = s?.gpa?.trim()?.takeIf { it.isNotBlank() }
        val credits = s?.earnedCredits?.trim()?.takeIf { it.isNotBlank() }
        val parts = buildList {
            gpa?.let { add(stringResource(R.string.service_gpa_format, it)) }
            credits?.let { add(stringResource(R.string.service_earned_credits_format, it)) }
        }
        val subtitle = parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
            ?: stringResource(R.string.service_grade_default_subtitle)
        ServiceCardMeta(
            title = stringResource(R.string.title_grade_center),
            shortTitle = stringResource(R.string.service_short_grade),
            subtitle = subtitle,
            heroValue = gpa ?: stringResource(R.string.service_bento_view_detail),
            isNumericHero = gpa != null,
            iconRes = R.drawable.list_alt_24px,
            accent = BentoAcademicIndigo,
            destination = Destination.GradeCenter,
            badgeText = gpa?.let { "GPA $it" },
            badgeColor = BentoAcademicIndigo,
        )
    }

    ServiceCardType.EXAM -> {
        val next = data.upcomingExams.firstOrNull()
        val badge = next?.let {
            when (it.daysUntil) {
                0 -> stringResource(R.string.service_day_today)
                1 -> stringResource(R.string.service_day_tomorrow)
                else -> stringResource(R.string.service_days_later_compact, it.daysUntil)
            }
        }
        val urgent = next != null && next.daysUntil <= 3
        val badgeColor = if (urgent) BentoAlertRed else BentoExamViolet
        val subtitle = next?.let {
            "${it.record.courseName} · ${it.record.location.ifBlank { it.record.date }}"
        } ?: stringResource(R.string.service_exam_default_subtitle)
        ServiceCardMeta(
            title = stringResource(R.string.service_exam_title),
            shortTitle = stringResource(R.string.service_short_exam),
            subtitle = subtitle,
            heroValue = badge ?: stringResource(R.string.service_bento_no_upcoming),
            isNumericHero = next != null,
            iconRes = R.drawable.calendar_today_24px,
            accent = BentoExamViolet,
            destination = Destination.ExamSchedule,
            badgeText = badge,
            badgeColor = badgeColor,
            tinyBadge = next?.let { if (it.daysUntil == 0) "今" else "${it.daysUntil}天" },
        )
    }

    ServiceCardType.FREE_CLASSROOM -> ServiceCardMeta(
        title = stringResource(R.string.service_free_classroom_title),
        shortTitle = stringResource(R.string.service_short_classroom),
        subtitle = stringResource(R.string.service_free_classroom_subtitle),
        heroValue = stringResource(R.string.service_free_classroom_title),
        isNumericHero = false,
        iconRes = R.drawable.class_24px,
        accent = BentoRoomTeal,
        destination = Destination.FreeClassroom,
    )

    ServiceCardType.POCKET_UNI -> {
        val loggedIn = data.puAuthState is PocketUniAuthState.LoggedIn
        val summary = data.puCreditSummary
        val badge = when {
            loggedIn && summary != null ->
                stringResource(R.string.service_pu_credit_badge, String.format(Locale.US, "%.1f", summary.totalCredit))
            loggedIn -> stringResource(R.string.service_pu_logged_in)
            else -> null
        }
        val sub = when {
            loggedIn && summary != null ->
                stringResource(
                    R.string.service_pu_credit_subtitle,
                    String.format(Locale.US, "%.1f", summary.activityCredit),
                    String.format(Locale.US, "%.1f", summary.applyCredit),
                )
            loggedIn -> stringResource(R.string.service_pu_logged_in_subtitle)
            else -> stringResource(R.string.service_pu_default_subtitle)
        }
        ServiceCardMeta(
            title = stringResource(R.string.service_pocket_uni_title),
            shortTitle = stringResource(R.string.service_short_pu),
            subtitle = sub,
            heroValue = if (loggedIn && summary != null) {
                String.format(Locale.US, "%.1f", summary.totalCredit)
            } else {
                stringResource(R.string.service_bento_view_detail)
            },
            isNumericHero = loggedIn && summary != null,
            iconRes = R.drawable.favorite_24px,
            accent = BentoPocketUniRose,
            destination = Destination.PocketUni,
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
                badge = stringResource(R.string.sevenma_status_riding)
                badgeColor = BentoBoundGreen
                subtitle = order?.carNumber?.takeIf { it.isNotBlank() }?.let {
                    stringResource(R.string.service_sevenma_riding_subtitle, it)
                } ?: stringResource(R.string.service_sevenma_default_subtitle)
                hero = order?.carNumber?.takeIf { it.isNotBlank() } ?: badge
                isNum = false
            }
            loggedIn && auth?.hasUnpaidOrder == true && order != null -> {
                badge = stringResource(R.string.service_sevenma_unpaid_badge, order.orderAmount)
                badgeColor = BentoAlertRed
                subtitle = stringResource(R.string.service_sevenma_unpaid_subtitle)
                hero = "¥${order.orderAmount}"
                isNum = true
            }
            loggedIn -> {
                badge = stringResource(R.string.sevenma_status_logged_in)
                badgeColor = BentoBoundGreen
                subtitle = if (balance != null) {
                    stringResource(R.string.service_sevenma_balance_subtitle, balance)
                } else {
                    stringResource(R.string.service_sevenma_default_subtitle)
                }
                hero = balance?.let { "¥$it" } ?: badge
                isNum = balance != null
            }
            else -> {
                badge = null
                badgeColor = BentoBusBlue
                subtitle = stringResource(R.string.service_sevenma_default_subtitle)
                hero = stringResource(R.string.service_bento_sevenma_scan)
                isNum = false
            }
        }
        ServiceCardMeta(
            title = stringResource(R.string.sevenma_title),
            shortTitle = stringResource(R.string.service_short_sevenma),
            subtitle = subtitle,
            heroValue = hero,
            isNumericHero = isNum,
            iconRes = R.drawable.pedal_bike_24px,
            accent = BentoBusBlue,
            destination = Destination.SevenMa(),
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
            stringResource(R.string.service_express_pending_badge, it)
        }
        ServiceCardMeta(
            title = stringResource(R.string.service_express_title),
            shortTitle = stringResource(R.string.service_short_express),
            subtitle = latest?.let { "${it.pickupCode} · ${it.station}" }
                ?: stringResource(R.string.service_express_default_subtitle),
            heroValue = latest?.pickupCode ?: stringResource(R.string.widget_express_empty_title),
            isNumericHero = latest != null,
            iconRes = R.drawable.inventory_2_24px,
            accent = BentoExpressAmber,
            destination = Destination.ExpressDelivery,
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
            stringResource(R.string.service_weather_picker_subtitle)
        }
        ServiceCardMeta(
            title = stringResource(R.string.service_weather_title),
            shortTitle = stringResource(R.string.service_short_weather),
            subtitle = subtitle,
            heroValue = snap?.let { formatTemp(it.temperatureC) } ?: "--°",
            isNumericHero = snap != null,
            iconRes = R.drawable.wb_sunny_24px,
            accent = accent,
            destination = Destination.Service,
            badgeText = cond,
            badgeColor = accent,
        )
    }

    ServiceCardType.NOW_ACTION -> {
        val accent = nowBriefAccent(data.nowBrief.tone)
        ServiceCardMeta(
            title = stringResource(R.string.service_now_card_title),
            shortTitle = stringResource(R.string.service_short_now),
            subtitle = "${data.nowBrief.badge} · ${data.nowBrief.headline}",
            heroValue = data.nowBrief.headline,
            isNumericHero = false,
            iconRes = R.drawable.schedule_24px,
            accent = accent,
            destination = destinationForNowChip(data.nowBrief.primaryAction),
            badgeText = data.nowBrief.badge,
            badgeColor = accent,
        )
    }

    ServiceCardType.CAMPUS_MAP -> ServiceCardMeta(
        title = stringResource(R.string.service_campus_map_title),
        shortTitle = stringResource(R.string.service_short_map),
        subtitle = stringResource(R.string.service_campus_map_subtitle),
        heroValue = stringResource(R.string.service_campus_map_title),
        isNumericHero = false,
        iconRes = R.drawable.map_24px,
        accent = BentoBoundGreen,
        destination = Destination.CampusMap(),
        badgeText = stringResource(R.string.service_campus_map_badge),
        badgeColor = BentoBoundGreen,
    )

    ServiceCardType.BUS_MAP -> ServiceCardMeta(
        title = stringResource(R.string.title_bus_map),
        shortTitle = stringResource(R.string.service_short_bus),
        subtitle = stringResource(R.string.service_bus_subtitle),
        heroValue = stringResource(R.string.title_bus_map),
        isNumericHero = false,
        iconRes = R.drawable.directions_bus_24px,
        accent = BentoBusBlue,
        destination = Destination.BusMap,
    )

    ServiceCardType.BOOKING -> ServiceCardMeta(
        title = stringResource(R.string.service_booking_title),
        shortTitle = stringResource(R.string.service_short_booking),
        subtitle = stringResource(R.string.service_booking_subtitle),
        heroValue = stringResource(R.string.service_booking_title),
        isNumericHero = false,
        iconRes = R.drawable.event_available_24px,
        accent = BentoBookingOrange,
        destination = Destination.CampusBooking,
        badgeText = stringResource(R.string.service_booking_badge),
        badgeColor = BentoBookingOrange,
    )

    ServiceCardType.LIBRARY -> ServiceCardMeta(
        title = stringResource(R.string.service_library_title),
        shortTitle = stringResource(R.string.service_short_library),
        subtitle = stringResource(R.string.service_library_subtitle),
        heroValue = stringResource(R.string.service_library_title),
        isNumericHero = false,
        iconRes = R.drawable.local_library_24px,
        accent = BentoLibraryEmerald,
        destination = Destination.Library,
    )

    ServiceCardType.BULLETIN -> {
        val unreadCount = data.bulletinItems.count { it.id !in data.bulletinReadIds }
        val latest = data.bulletinItems.firstOrNull()
        ServiceCardMeta(
            title = stringResource(R.string.service_section_bulletin),
            shortTitle = stringResource(R.string.service_short_bulletin),
            subtitle = latest?.title ?: stringResource(R.string.service_bulletin_empty_hint),
            heroValue = latest?.title ?: stringResource(R.string.service_section_bulletin),
            isNumericHero = false,
            iconRes = R.drawable.ic_bulletin,
            accent = BentoBulletinBlue,
            destination = Destination.Bulletin(),
            badgeText = if (data.bulletinHasSubscription) stringResource(R.string.service_bulletin_subscribed) else null,
            badgeColor = BentoBoundGreen,
            tinyBadge = unreadCount.takeIf { it > 0 }?.toString(),
        )
    }

    ServiceCardType.SECTION_HEADER -> ServiceCardMeta(
        title = stringResource(R.string.service_bento_section_header_name),
        shortTitle = stringResource(R.string.service_bento_section_header_name),
        subtitle = stringResource(R.string.service_bento_section_header_desc),
        heroValue = "",
        isNumericHero = false,
        iconRes = R.drawable.view_agenda_24px,
        accent = BentoAcademicIndigo,
        destination = Destination.Service,
    )
}
