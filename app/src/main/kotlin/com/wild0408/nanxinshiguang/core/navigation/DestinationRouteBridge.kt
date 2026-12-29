package com.wild0408.nanxinshiguang.core.navigation

import com.wild0408.nanxinshiguang.app.SharedRoute
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem

/**
 * Android [Destination] 与跨平台 [SharedRoute] 的编译期穷尽桥接表：
 * - 任何新增页面若未同步到跨端或未显式归类为 Android 专属路由，编译期 `when` 穷尽检查会立即报错；
 * - 为阶段 3 单根合拢（`composeApp` 统一路由栈）提供零回归的双向映射契约。
 */
fun Destination.toSharedRouteOrNull(): SharedRoute? = when (this) {
    is Destination.MainDestination -> SharedRoute.Shell
    Destination.TimeScheduleManagement -> SharedRoute.TimeSlots
    Destination.ManageCourseTables -> SharedRoute.ManageCourseTables
    Destination.CourseTableConversion -> SharedRoute.CourseTableConversion
    Destination.NotificationSettings -> SharedRoute.NotificationSettings
    Destination.SystemDiagnostics -> SharedRoute.SystemDiagnostics
    Destination.MoreOptions -> SharedRoute.MoreOptions
    Destination.SemesterReport -> SharedRoute.SemesterReport
    Destination.OpenSourceLicenses -> SharedRoute.OpenSourceLicenses
    Destination.QuickActions -> SharedRoute.QuickActions
    Destination.TweakSchedule -> SharedRoute.Tweak
    Destination.QuickDelete -> SharedRoute.QuickDelete
    Destination.CourseManagementList -> SharedRoute.CourseManagement
    Destination.StyleSettings -> SharedRoute.StyleSettings
    Destination.ThemeSettings -> SharedRoute.ThemeSettings
    Destination.BackupAndRestore -> SharedRoute.Backup
    Destination.GradeCenter,
    Destination.GradeDetails,
    Destination.LaborScoreDetails,
    Destination.InnovationCreditDetails,
    -> SharedRoute.Grade
    Destination.ExamSchedule -> SharedRoute.Exam
    Destination.FreeClassroom -> SharedRoute.Classroom
    Destination.Library -> SharedRoute.Library
    Destination.ElectricityCenter -> SharedRoute.Electricity
    Destination.CampusCard -> SharedRoute.CampusCard
    Destination.BusMap -> SharedRoute.Bus
    is Destination.CampusMap -> SharedRoute.CampusMap(initialQuery = initialQuery.orEmpty())
    Destination.CampusBooking -> SharedRoute.Booking
    Destination.PocketUni -> SharedRoute.PocketUni
    is Destination.SevenMa -> SharedRoute.SevenMa(autoOpenScan = autoOpenScan)
    Destination.ExpressDelivery -> SharedRoute.Express
    Destination.PortalAccount -> SharedRoute.PortalAccount
    is Destination.Bulletin -> SharedRoute.Bulletin
    is Destination.BulletinDetail -> SharedRoute.BulletinDetail(
        BulletinItem(
            id = id,
            title = title,
            url = url,
            publisher = publisher,
            publishDate = publishDate,
            categoryLabel = categoryLabel,
        ),
    )
    is Destination.CourseManagementDetail -> SharedRoute.CourseDetail(courseName)
    is Destination.SingleScheduleEdit -> SharedRoute.EditSingleTimeSchedule(tableId, isPublic)
    is Destination.ComboScheduleEdit -> SharedRoute.EditComboTimeSchedule(comboId)
    // Android 独立二级页 / 弹窗路由（在 KMP 端以底部 Sheet 或平台专属功能形态呈现）
    Destination.WidgetGallery,
    Destination.PortalBind,
    Destination.PortalQrScan,
    is Destination.AddEditCourse,
    -> null
}

fun SharedRoute.toAndroidDestination(): Destination = when (this) {
    SharedRoute.Shell -> Destination.CourseSchedule
    SharedRoute.QuickActions -> Destination.QuickActions
    SharedRoute.Tweak -> Destination.TweakSchedule
    SharedRoute.QuickDelete -> Destination.QuickDelete
    SharedRoute.TimeSlots -> Destination.TimeScheduleManagement
    is SharedRoute.EditSingleTimeSchedule -> Destination.SingleScheduleEdit(tableId = scheduleId, isPublic = isPublic)
    is SharedRoute.EditComboTimeSchedule -> Destination.ComboScheduleEdit(comboId = comboId)
    SharedRoute.PortalAccount -> Destination.PortalAccount
    SharedRoute.Exam -> Destination.ExamSchedule
    SharedRoute.Classroom -> Destination.FreeClassroom
    SharedRoute.Library -> Destination.Library
    SharedRoute.Electricity -> Destination.ElectricityCenter
    SharedRoute.Grade -> Destination.GradeCenter
    SharedRoute.PocketUni -> Destination.PocketUni
    SharedRoute.Booking -> Destination.CampusBooking
    SharedRoute.CampusCard -> Destination.CampusCard
    is SharedRoute.SevenMa -> Destination.SevenMa(autoOpenScan = autoOpenScan)
    SharedRoute.Bus -> Destination.BusMap
    is SharedRoute.CampusMap -> Destination.CampusMap(initialQuery = initialQuery.ifBlank { null })
    SharedRoute.Express -> Destination.ExpressDelivery
    SharedRoute.Bulletin -> Destination.Bulletin()
    is SharedRoute.BulletinDetail -> Destination.BulletinDetail(
        id = item.id,
        title = item.title,
        url = item.url,
        publisher = item.publisher,
        publishDate = item.publishDate,
        categoryLabel = item.categoryLabel,
    )
    SharedRoute.ThemeSettings -> Destination.ThemeSettings
    SharedRoute.StyleSettings -> Destination.StyleSettings
    SharedRoute.NotificationSettings -> Destination.NotificationSettings
    SharedRoute.Backup -> Destination.BackupAndRestore
    SharedRoute.MoreOptions -> Destination.MoreOptions
    SharedRoute.SemesterReport -> Destination.SemesterReport
    SharedRoute.SystemDiagnostics -> Destination.SystemDiagnostics
    SharedRoute.OpenSourceLicenses -> Destination.OpenSourceLicenses
    SharedRoute.ManageCourseTables -> Destination.ManageCourseTables
    SharedRoute.CourseTableConversion -> Destination.CourseTableConversion
    SharedRoute.CourseManagement -> Destination.CourseManagementList
    is SharedRoute.CourseDetail -> Destination.CourseManagementDetail(courseName)
}
