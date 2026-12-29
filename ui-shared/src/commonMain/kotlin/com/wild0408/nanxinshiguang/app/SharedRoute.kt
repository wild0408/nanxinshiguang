package com.wild0408.nanxinshiguang.app

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import kotlinx.serialization.Serializable

/**
 * 跨平台统一类型安全路由定义（`@Serializable`）：
 * 供 Desktop / iOS / HarmonyOS NEXT 共享栈与 Android `DestinationRouteBridge` 严格对齐。
 */
@Serializable
sealed interface SharedRoute {
    @Serializable data object Shell : SharedRoute
    @Serializable data object QuickActions : SharedRoute
    @Serializable data object Tweak : SharedRoute
    @Serializable data object QuickDelete : SharedRoute
    @Serializable data object TimeSlots : SharedRoute
    @Serializable data class EditSingleTimeSchedule(val scheduleId: String?, val isPublic: Boolean) : SharedRoute
    @Serializable data class EditComboTimeSchedule(val comboId: String?) : SharedRoute
    @Serializable data object PortalAccount : SharedRoute
    @Serializable data object Exam : SharedRoute
    @Serializable data object Classroom : SharedRoute
    @Serializable data object Library : SharedRoute
    @Serializable data object Electricity : SharedRoute
    @Serializable data object Grade : SharedRoute
    @Serializable data object PocketUni : SharedRoute
    @Serializable data object Booking : SharedRoute
    @Serializable data object CampusCard : SharedRoute
    @Serializable data class SevenMa(val autoOpenScan: Boolean = false) : SharedRoute
    @Serializable data object Bus : SharedRoute
    @Serializable data class CampusMap(val initialQuery: String = "") : SharedRoute
    @Serializable data object Express : SharedRoute
    @Serializable data object Bulletin : SharedRoute
    @Serializable data class BulletinDetail(val item: BulletinItem) : SharedRoute
    @Serializable data object ThemeSettings : SharedRoute
    @Serializable data object StyleSettings : SharedRoute
    @Serializable data object NotificationSettings : SharedRoute
    @Serializable data object Backup : SharedRoute
    @Serializable data object MoreOptions : SharedRoute
    @Serializable data object SystemDiagnostics : SharedRoute
    @Serializable data object OpenSourceLicenses : SharedRoute
    @Serializable data object ManageCourseTables : SharedRoute
    @Serializable data object CourseTableConversion : SharedRoute
    @Serializable data object CourseManagement : SharedRoute
    @Serializable data class CourseDetail(val courseName: String) : SharedRoute
    @Serializable data object SemesterReport : SharedRoute
}

fun SharedRoute.routeKey(): String = when (this) {
    SharedRoute.QuickActions -> "QuickActions"
    SharedRoute.Tweak -> "Tweak"
    SharedRoute.QuickDelete -> "QuickDelete"
    SharedRoute.TimeSlots -> "TimeSlots"
    is SharedRoute.EditSingleTimeSchedule -> "EditSingleTimeSchedule:${scheduleId.orEmpty()}:$isPublic"
    is SharedRoute.EditComboTimeSchedule -> "EditComboTimeSchedule:${comboId.orEmpty()}"
    SharedRoute.Shell -> "shell"
    SharedRoute.PortalAccount -> "portal_account"
    SharedRoute.Exam -> "exam"
    SharedRoute.Classroom -> "classroom"
    SharedRoute.Library -> "library"
    SharedRoute.Electricity -> "electricity"
    SharedRoute.Grade -> "grade"
    SharedRoute.PocketUni -> "pocketuni"
    SharedRoute.Booking -> "booking"
    SharedRoute.CampusCard -> "campuscard"
    is SharedRoute.SevenMa -> "sevenma:$autoOpenScan"
    SharedRoute.Bus -> "bus"
    is SharedRoute.CampusMap -> "campusmap:$initialQuery"
    SharedRoute.Express -> "express"
    SharedRoute.Bulletin -> "bulletin"
    is SharedRoute.BulletinDetail -> "bulletin_detail:${item.id.ifBlank { item.url }}"
    SharedRoute.ThemeSettings -> "theme_settings"
    SharedRoute.StyleSettings -> "style_settings"
    SharedRoute.NotificationSettings -> "notification_settings"
    SharedRoute.Backup -> "backup"
    SharedRoute.MoreOptions -> "more_options"
    SharedRoute.SystemDiagnostics -> "system_diagnostics"
    SharedRoute.OpenSourceLicenses -> "open_source_licenses"
    SharedRoute.ManageCourseTables -> "manage_course_tables"
    SharedRoute.CourseTableConversion -> "course_table_conversion"
    SharedRoute.CourseManagement -> "course_management"
    is SharedRoute.CourseDetail -> "course_detail:$courseName"
    SharedRoute.SemesterReport -> "semester_report"
}
