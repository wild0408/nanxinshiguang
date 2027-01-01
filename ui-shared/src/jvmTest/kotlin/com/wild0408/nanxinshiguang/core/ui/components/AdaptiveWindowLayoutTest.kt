package com.wild0408.nanxinshiguang.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptiveWindowLayoutTest {

    @Test
    fun phonePortraitUsesStandardBottomBar() {
        val m = classifyAdaptiveWindow(widthDp = 412, heightDp = 915)
        assertEquals(AdaptiveWindowTier.PHONE, m.tier)
        assertFalse(m.isLandscape)
        assertEquals(AdaptiveNavigationMode.BOTTOM_BAR, m.navigationMode)
        assertFalse(m.usesSidebar)
        assertFalse(m.isExpandedWidth)
    }

    @Test
    fun phoneLandscapeUsesCompactRailAndNotTablet() {
        val m = classifyAdaptiveWindow(widthDp = 840, heightDp = 390)
        assertEquals(AdaptiveWindowTier.PHONE, m.tier)
        assertTrue(m.isLandscape)
        assertTrue(m.isCompactHeight)
        assertEquals(AdaptiveNavigationMode.COMPACT_RAIL, m.navigationMode)
        assertTrue(m.usesSidebar)
        assertTrue(m.preferCollapsedTopBar)
        assertFalse(m.isExpandedWidth)
    }

    @Test
    fun tabletPortraitKeepsCenteredBottomBarWithExpandedContentWidth() {
        val m = classifyAdaptiveWindow(widthDp = 768, heightDp = 1024)
        assertEquals(AdaptiveWindowTier.MEDIUM_EXPANDED, m.tier)
        assertFalse(m.isLandscape)
        assertEquals(AdaptiveNavigationMode.BOTTOM_BAR, m.navigationMode)
        assertFalse(m.usesSidebar)
        assertTrue(m.isExpandedWidth)
    }

    @Test
    fun foldablePortraitKeepsCenteredBottomBar() {
        val m = classifyAdaptiveWindow(widthDp = 680, heightDp = 760)
        assertEquals(AdaptiveWindowTier.MEDIUM_EXPANDED, m.tier)
        assertFalse(m.isLandscape)
        assertEquals(AdaptiveNavigationMode.BOTTOM_BAR, m.navigationMode)
        assertFalse(m.usesSidebar)
    }

    @Test
    fun tabletLandscapeUsesFloatingRail() {
        val m = classifyAdaptiveWindow(widthDp = 1194, heightDp = 834)
        assertEquals(AdaptiveWindowTier.LARGE_TABLET, m.tier)
        assertTrue(m.isLandscape)
        assertEquals(AdaptiveNavigationMode.FLOATING_RAIL, m.navigationMode)
        assertTrue(m.usesSidebar)
        assertTrue(m.isExpandedWidth)
    }

    @Test
    fun freeformCompactUsesCompactBottomBar() {
        val m = classifyAdaptiveWindow(widthDp = 384, heightDp = 600, isInMultiWindowMode = true)
        assertEquals(AdaptiveWindowTier.FREEFORM_COMPACT, m.tier)
        assertEquals(AdaptiveNavigationMode.COMPACT_BOTTOM_BAR, m.navigationMode)
        assertFalse(m.usesSidebar)
        assertTrue(m.preferCollapsedTopBar)
    }
}
