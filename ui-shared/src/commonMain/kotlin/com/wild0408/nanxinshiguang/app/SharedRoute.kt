package com.wild0408.nanxinshiguang.app

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem

internal sealed interface SharedRoute {
    data object QuickActions : SharedRoute
    data object Tweak : SharedRoute
    data object QuickDelete : SharedRoute
    data object TimeSlots : SharedRoute
    data class EditSingleTimeSchedule(val scheduleId: String?, val isPublic: Boolean) : SharedRoute
    data class EditComboTimeSchedule(val comboId: String?) : SharedRoute
    data object Shell : SharedRoute
    data object PortalAccount : SharedRoute
    data object Exam : SharedRoute
    data object Classroom : SharedRoute
    data object Library : SharedRoute
    data object Electricity : SharedRoute
    data object Grade : SharedRoute
    data object PocketUni : SharedRoute
    data object Booking : SharedRoute
    data object CampusCard : SharedRoute
    data class SevenMa(val autoOpenScan: Boolean = false) : SharedRoute
    data object Bus : SharedRoute
    data class CampusMap(val initialQuery: String = "") : SharedRoute
    data object Express : SharedRoute
    data object Bulletin : SharedRoute
    data class BulletinDetail(val item: BulletinItem) : SharedRoute
    data object ThemeSettings : SharedRoute
    data object StyleSettings : SharedRoute
    data object NotificationSettings : SharedRoute
    data object Backup : SharedRoute
    data object MoreOptions : SharedRoute
    data object SystemDiagnostics : SharedRoute
    data object OpenSourceLicenses : SharedRoute
    data object ManageCourseTables : SharedRoute
    data object CourseTableConversion : SharedRoute
    data object CourseManagement : SharedRoute
    data class CourseDetail(val courseName: String) : SharedRoute
}

internal fun SharedRoute.routeKey(): String = when (this) {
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
}
