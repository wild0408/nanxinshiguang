package com.wild0408.nanxinshiguang.core.navigation

import com.wild0408.nanxinshiguang.app.SharedRoute
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DestinationRouteBridgeTest {

    @Test
    fun sharedRoutesRoundTripThroughAndroidDestination() {
        val routes: List<SharedRoute> = listOf(
            SharedRoute.Shell,
            SharedRoute.QuickActions,
            SharedRoute.Tweak,
            SharedRoute.QuickDelete,
            SharedRoute.TimeSlots,
            SharedRoute.EditSingleTimeSchedule("t1", true),
            SharedRoute.EditComboTimeSchedule("c1"),
            SharedRoute.PortalAccount,
            SharedRoute.Exam,
            SharedRoute.Classroom,
            SharedRoute.Library,
            SharedRoute.Electricity,
            SharedRoute.Grade,
            SharedRoute.PocketUni,
            SharedRoute.Booking,
            SharedRoute.CampusCard,
            SharedRoute.SevenMa(autoOpenScan = true),
            SharedRoute.Bus,
            SharedRoute.CampusMap(initialQuery = "明德楼"),
            SharedRoute.Express,
            SharedRoute.Bulletin,
            SharedRoute.BulletinDetail(
                BulletinItem("id1", "通知标题", "https://www.nuist.edu.cn/1.htm", "教务处", "2026-12-30", "教学"),
            ),
            SharedRoute.ThemeSettings,
            SharedRoute.StyleSettings,
            SharedRoute.NotificationSettings,
            SharedRoute.Backup,
            SharedRoute.MoreOptions,
            SharedRoute.SystemDiagnostics,
            SharedRoute.OpenSourceLicenses,
            SharedRoute.ManageCourseTables,
            SharedRoute.CourseTableConversion,
            SharedRoute.CourseManagement,
            SharedRoute.CourseDetail("高等数学"),
            SharedRoute.SemesterReport,
        )

        for (route in routes) {
            val destination = route.toAndroidDestination()
            assertEquals(route, destination.toSharedRouteOrNull())
        }
    }

    @Test
    fun androidOnlyDestinationsReturnNullSharedRoute() {
        assertNull(Destination.WidgetGallery.toSharedRouteOrNull())
        assertNull(Destination.PortalBind.toSharedRouteOrNull())
        assertNull(Destination.PortalQrScan.toSharedRouteOrNull())
        assertNull(Destination.AddEditCourse("c1").toSharedRouteOrNull())
    }
}
