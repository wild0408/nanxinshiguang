package com.wild0408.nanxinshiguang.ui.schedule

import androidx.compose.ui.graphics.Color
import com.wild0408.nanxinshiguang.data.model.ScheduleGridStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CourseCardContrastTest {

    @Test
    fun lightModePastelCardsPickDarkInk() {
        ScheduleGridStyle.DEFAULT_COLOR_MAPS.forEach { dual ->
            val palette = resolveCourseCardTextPalette(
                baseColor = dual.light,
                alpha = 1f,
                backdropColor = Color.White,
            )
            assertTrue(palette.isLightSurface, "Expected dark ink on light pastel ${dual.light}")
        }
    }

    @Test
    fun darkModeDeepCardsPickWhiteText() {
        ScheduleGridStyle.DEFAULT_COLOR_MAPS.forEach { dual ->
            val palette = resolveCourseCardTextPalette(
                baseColor = dual.dark,
                alpha = 1f,
                backdropColor = Color(0xFF121212),
            )
            assertFalse(palette.isLightSurface, "Expected white text on dark card ${dual.dark}")
            assertEquals(Color.White, palette.primaryText)
        }
    }

    @Test
    fun explicitUserColorIsRespected() {
        val custom = Color(0xFF0055FF)
        val palette = resolveCourseCardTextPalette(
            baseColor = Color(0xFFFFE699),
            alpha = 1f,
            backdropColor = Color.White,
            explicitTextColor = custom,
        )
        assertEquals(custom, palette.primaryText)
    }
}
