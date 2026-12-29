package com.wild0408.nanxinshiguang.app

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedRouteSerializationTest {
    private val json = Json

    @Test
    fun allSharedRoutesRoundTripThroughJsonWithUniqueKeys() {
        val sampleRoutes: List<SharedRoute> = listOf(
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

        val keys = sampleRoutes.map { it.routeKey() }
        assertEquals(sampleRoutes.size, keys.toSet().size, "Every SharedRoute must produce a unique routeKey()")

        for (route in sampleRoutes) {
            val encoded = json.encodeToString(SharedRoute.serializer(), route)
            val decoded = json.decodeFromString(SharedRoute.serializer(), encoded)
            assertEquals(route, decoded)
        }
    }
}
