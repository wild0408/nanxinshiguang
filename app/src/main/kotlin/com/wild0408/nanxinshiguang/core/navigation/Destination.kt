package com.wild0408.nanxinshiguang.core.navigation

import kotlinx.serialization.Serializable

/**
 * 应用所有目的地（页面）的定义。
 */
@Serializable
sealed interface Destination {

    val routeId: String
        get() = this::class.simpleName ?: toString()

    /** 标记一级主界面的子接口 */
    sealed interface MainDestination : Destination

    // --- 一级导航页面（底栏对应页面） ---
    @Serializable data object TodaySchedule : MainDestination
    @Serializable data object CourseSchedule : MainDestination
    @Serializable data object Service : MainDestination
    @Serializable data object Settings : MainDestination

    // --- 二级功能页面 ---
    @Serializable data object TimeScheduleManagement : Destination
    @Serializable data object ManageCourseTables : Destination
    @Serializable data object CourseTableConversion : Destination
    @Serializable data object NotificationSettings : Destination
    @Serializable data object WidgetGallery : Destination
    @Serializable data object SystemDiagnostics : Destination
    @Serializable data object MoreOptions : Destination
    @Serializable data object SemesterReport : Destination
    @Serializable data object OpenSourceLicenses : Destination
    @Serializable data object QuickActions : Destination
    @Serializable data object TweakSchedule : Destination
    @Serializable data object QuickDelete : Destination
    @Serializable data object CourseManagementList : Destination
    @Serializable data object StyleSettings : Destination
    @Serializable data object ThemeSettings : Destination
    @Serializable data object BackupAndRestore : Destination
    @Serializable data object GradeCenter : Destination
    @Serializable data object GradeDetails : Destination
    @Serializable data object LaborScoreDetails : Destination
    @Serializable data object InnovationCreditDetails : Destination
    @Serializable data object ExamSchedule : Destination
    @Serializable data object FreeClassroom : Destination
    @Serializable data object Library : Destination
    @Serializable data object ElectricityCenter : Destination
    @Serializable data object CampusCard : Destination
    @Serializable data object BusMap : Destination
    @Serializable
    data class CampusMap(
        val initialQuery: String? = null,
    ) : Destination {
        override val routeId: String get() = "CampusMap:${initialQuery.orEmpty()}"
    }
    @Serializable data object CampusBooking : Destination
    @Serializable data object PocketUni : Destination
    @Serializable
    data class SevenMa(
        val autoOpenScan: Boolean = false,
    ) : Destination {
        override val routeId: String get() = "SevenMa:$autoOpenScan"
    }
    @Serializable data object ExpressDelivery : Destination
    @Serializable data object PortalAccount : Destination
    @Serializable data object PortalBind : Destination
    @Serializable data object PortalQrScan : Destination

    @Serializable
    data class Bulletin(
        val initialSubscribedTab: Boolean = false,
    ) : Destination {
        override val routeId: String get() = "Bulletin:$initialSubscribedTab"
    }

    @Serializable
    data class BulletinDetail(
        val id: String,
        val title: String,
        val url: String,
        val publisher: String = "",
        val publishDate: String = "",
        val categoryLabel: String = "",
    ) : Destination {
        override val routeId: String get() = "BulletinDetail:$id"
    }

    @Serializable
    data class AddEditCourse(
        val courseId: String? = null
    ) : Destination {
        override val routeId: String get() = "AddEditCourse:${courseId.orEmpty()}"
    }

    @Serializable
    data class CourseManagementDetail(
        val courseName: String
    ) : Destination {
        override val routeId: String get() = "CourseManagementDetail:$courseName"
    }

    @Serializable
    data class SingleScheduleEdit(
        val tableId: String? = null,
        val isPublic: Boolean = false,
        val copyFromId: String? = null
    ) : Destination {
        override val routeId: String get() = "SingleScheduleEdit:${tableId.orEmpty()}:$isPublic:${copyFromId.orEmpty()}"
    }

    @Serializable
    data class ComboScheduleEdit(
        val comboId: String? = null,
        val copyFromId: String? = null
    ) : Destination {
        override val routeId: String get() = "ComboScheduleEdit:${comboId.orEmpty()}:${copyFromId.orEmpty()}"
    }
}

val Destination.isMainScreen: Boolean
    get() = this is Destination.MainDestination

val Destination.mainDestinationRank: Int
    get() = when (this) {
        Destination.TodaySchedule -> 0
        Destination.CourseSchedule -> 1
        Destination.Service -> 2
        Destination.Settings -> 3
        else -> -1
    }
