package com.wild0408.nanxinshiguang.service.notification

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class NotificationCoreLogicTest {

    @Test
    fun `course phase and progress transitions accurately across pre-class, in-class, and ended`() {
        val start = 1_000_000L
        val end = start + 45 * 60_000L

        assertEquals(CoursePhase.PRE_CLASS, CourseNotificationRenderer.computePhase(start - 5 * 60_000L, start, end))
        assertEquals(CoursePhase.IN_CLASS, CourseNotificationRenderer.computePhase(start, start, end))
        assertEquals(CoursePhase.IN_CLASS, CourseNotificationRenderer.computePhase(start + 15 * 60_000L, start, end))
        assertEquals(CoursePhase.ENDED, CourseNotificationRenderer.computePhase(end, start, end))

        assertEquals(0, CourseNotificationRenderer.computeProgressPercent(start - 10_000L, start, end))
        assertEquals(33, CourseNotificationRenderer.computeProgressPercent(start + 15 * 60_000L, start, end))
        assertEquals(100, CourseNotificationRenderer.computeProgressPercent(end + 10_000L, start, end))
    }

    @Test
    fun `timeout keeps 30s grace period and clamps to 60s minimum`() {
        val now = 2_000_000L
        assertEquals(35 * 60_000L + 30_000L, CourseNotificationRenderer.computeTimeoutMillis(now, now + 35 * 60_000L))
        assertEquals(60_000L, CourseNotificationRenderer.computeTimeoutMillis(now, now - 10_000L))
    }

    @Test
    fun `bulletin rule keys normalize keywords and slice config cleanly`() {
        val cfg = BulletinSubscriptionConfig(
            categoryIds = setOf("jwc", "xsc"),
            keywords = listOf(" 选课 ", "GPA"),
            notifyEnabled = true,
        )
        val keys = BulletinRepository.buildRuleKeys(cfg)
        assertEquals(setOf("cat:jwc", "cat:xsc", "kw:选课", "kw:gpa"), keys)

        val subset = BulletinRepository.configForRuleKeys(cfg, setOf("cat:xsc", "kw:gpa"))
        assertEquals(setOf("xsc"), subset.categoryIds)
        assertEquals(listOf("GPA"), subset.keywords)
    }
}
