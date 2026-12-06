package com.wild0408.nanxinshiguang.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSizingHelperTest {

    @Test
    fun `tall 2x2 launcher cell applies symmetric vertical squaring padding`() {
        val spec = WidgetSizingHelper.computeSquarePaddingSpec(widthDp = 160f, heightDp = 210f)
        assertEquals(25f, spec.verticalPaddingDp, 0.001f)
        assertEquals(160, spec.effectiveHeightDp)
    }

    @Test
    fun `already square 2x2 cell applies zero padding`() {
        val spec = WidgetSizingHelper.computeSquarePaddingSpec(widthDp = 160f, heightDp = 160f)
        assertEquals(0f, spec.verticalPaddingDp, 0.001f)
        assertEquals(160, spec.effectiveHeightDp)
    }

    @Test
    fun `wider than tall cell applies zero padding`() {
        val spec = WidgetSizingHelper.computeSquarePaddingSpec(widthDp = 180f, heightDp = 150f)
        assertEquals(0f, spec.verticalPaddingDp, 0.001f)
        assertEquals(150, spec.effectiveHeightDp)
    }

    @Test
    fun `user stretched 2x3 cell exceeds aspect threshold and applies zero padding`() {
        val spec = WidgetSizingHelper.computeSquarePaddingSpec(widthDp = 160f, heightDp = 300f)
        assertEquals(0f, spec.verticalPaddingDp, 0.001f)
        assertEquals(300, spec.effectiveHeightDp)
    }

    @Test
    fun `aspect ratio boundary at 1_55 squares while above 1_55 resets`() {
        val atBoundary = WidgetSizingHelper.computeSquarePaddingSpec(widthDp = 160f, heightDp = 248f)
        assertEquals(44f, atBoundary.verticalPaddingDp, 0.001f)
        assertEquals(160, atBoundary.effectiveHeightDp)

        val aboveBoundary = WidgetSizingHelper.computeSquarePaddingSpec(widthDp = 160f, heightDp = 249f)
        assertEquals(0f, aboveBoundary.verticalPaddingDp, 0.001f)
        assertEquals(249, aboveBoundary.effectiveHeightDp)
    }

    @Test
    fun `invalid zero dimensions safely fall back with zero padding`() {
        val missingWidth = WidgetSizingHelper.computeSquarePaddingSpec(widthDp = 0f, heightDp = 200f)
        assertEquals(0f, missingWidth.verticalPaddingDp, 0.001f)
        assertEquals(200, missingWidth.effectiveHeightDp)

        val missingBoth = WidgetSizingHelper.computeSquarePaddingSpec(widthDp = 0f, heightDp = 0f)
        assertEquals(0f, missingBoth.verticalPaddingDp, 0.001f)
        assertEquals(110, missingBoth.effectiveHeightDp)
    }
}
