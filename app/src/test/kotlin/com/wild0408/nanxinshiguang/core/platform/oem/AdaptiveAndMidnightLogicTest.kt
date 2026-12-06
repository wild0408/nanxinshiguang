package com.wild0408.nanxinshiguang.core.platform.oem

import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveWindowTier
import com.wild0408.nanxinshiguang.core.ui.components.classifyAdaptiveWindow
import com.wild0408.nanxinshiguang.widget.WidgetMidnightRefreshReceiver
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptiveAndMidnightLogicTest {

    @Test
    fun `midnight widget refresh schedules next day 00-00-05`() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = LocalDateTime.of(2026, 12, 3, 23, 59, 50)
        val triggerMs = WidgetMidnightRefreshReceiver.computeNextMidnightTriggerMillis(now, zone)
        val triggerDt = Instant.ofEpochMilli(triggerMs).atZone(zone).toLocalDateTime()
        assertEquals(LocalDateTime.of(2026, 12, 4, 0, 0, 5), triggerDt)
    }

    @Test
    fun `classifies freeform, phone, foldable expanded, and tablet windows accurately`() {
        val freeform = classifyAdaptiveWindow(widthDp = 310, heightDp = 520)
        assertEquals(AdaptiveWindowTier.FREEFORM_COMPACT, freeform.tier)
        assertTrue(freeform.preferCollapsedTopBar)
        assertFalse(freeform.isExpandedWidth)

        // 澎湃 OS 等国产自由小窗常维持 384dp 虚拟宽、614dp 高，但 isInMultiWindowMode = true
        val hyperOsFreeform = classifyAdaptiveWindow(widthDp = 384, heightDp = 614, isInMultiWindowMode = true)
        assertEquals(AdaptiveWindowTier.FREEFORM_COMPACT, hyperOsFreeform.tier)
        assertTrue(hyperOsFreeform.preferCollapsedTopBar)
        assertFalse(hyperOsFreeform.isExpandedWidth)

        val phone = classifyAdaptiveWindow(widthDp = 412, heightDp = 915)
        assertEquals(AdaptiveWindowTier.PHONE, phone.tier)
        assertFalse(phone.preferCollapsedTopBar)
        assertFalse(phone.isExpandedWidth)

        val foldable = classifyAdaptiveWindow(widthDp = 712, heightDp = 820)
        assertEquals(AdaptiveWindowTier.MEDIUM_EXPANDED, foldable.tier)
        assertTrue(foldable.isExpandedWidth)
        assertEquals(640f, foldable.contentMaxWidth.value)

        val tablet = classifyAdaptiveWindow(widthDp = 1024, heightDp = 768)
        assertEquals(AdaptiveWindowTier.LARGE_TABLET, tablet.tier)
        assertTrue(tablet.isExpandedWidth)
        assertEquals(760f, tablet.contentMaxWidth.value)
    }
}
