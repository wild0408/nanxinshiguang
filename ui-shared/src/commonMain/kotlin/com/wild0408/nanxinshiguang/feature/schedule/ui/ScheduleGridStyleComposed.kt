package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.DualColor
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleBorderType
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridMode

/** 将纯 ARGB 模型转换为 Compose [Color]（浅色模式）。 */
val DualColor.lightColor: Color
    get() = Color(lightArgb)

/** 将纯 ARGB 模型转换为 Compose [Color]（深色模式）。 */
val DualColor.darkColor: Color
    get() = Color(darkArgb)

/**
 * 跨平台课表网格渲染样式模型（强类型 Dp/Color，零 Protobuf/Android 依赖）。
 */
@Immutable
data class ScheduleGridStyleComposed(
    val timeColumnWidth: Dp = 40.dp,
    val dayHeaderHeight: Dp = 45.dp,
    val sectionHeight: Dp = 70.dp,
    val courseBlockCornerRadius: Dp = 4.dp,
    val courseBlockOuterPadding: Dp = 1.dp,
    val courseBlockInnerPadding: Dp = 4.dp,
    val courseBlockAlpha: Float = 1f,
    val backgroundImagePath: String = "",
    val fontScale: Float = 1f,
    val courseColorMaps: List<DualColor> = DEFAULT_SCHEDULE_COLOR_MAPS,
    val hideGridLines: Boolean = false,
    val hideSectionTime: Boolean = false,
    val hideDateUnderDay: Boolean = false,
    val showStartTime: Boolean = false,
    val hideLocation: Boolean = false,
    val hideTeacher: Boolean = false,
    val removeLocationAt: Boolean = false,
    val textAlignCenterHorizontal: Boolean = false,
    val textAlignCenterVertical: Boolean = false,
    val borderType: ScheduleBorderType = ScheduleBorderType.NONE,
    val scheduleMode: ScheduleGridMode = ScheduleGridMode.SECTION_MODE,
    val pageTextColor: Color? = null,
    val courseTextColor: Color? = null,
) {
    companion object {
        val DEFAULT = ScheduleGridStyleComposed()
    }
}
