package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wild0408.nanxinshiguang.core.storage.db.main.Course
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseWithWeeks
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.data.model.schedule_style.BorderTypeProto
import com.wild0408.nanxinshiguang.data.model.schedule_style.ScheduleModeProto
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleBorderType
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridMode
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridStyle
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleMergedBlock
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel

fun BorderTypeProto.toSharedBorderType(): ScheduleBorderType = when (this) {
    BorderTypeProto.BORDER_TYPE_SOLID -> ScheduleBorderType.SOLID
    BorderTypeProto.BORDER_TYPE_DASHED -> ScheduleBorderType.DASHED
    else -> ScheduleBorderType.NONE
}

fun ScheduleModeProto.toSharedGridMode(): ScheduleGridMode = when (this) {
    ScheduleModeProto.TIME_24H_MODE -> ScheduleGridMode.TIME_24H_MODE
    else -> ScheduleGridMode.SECTION_MODE
}

fun ScheduleGridStyle.toComposedStyle(): ScheduleGridStyleComposed = ScheduleGridStyleComposed(
    timeColumnWidth = timeColumnWidthDp.dp,
    dayHeaderHeight = dayHeaderHeightDp.dp,
    sectionHeight = sectionHeightDp.dp,
    courseBlockCornerRadius = courseBlockCornerRadiusDp.dp,
    courseBlockOuterPadding = courseBlockOuterPaddingDp.dp,
    courseBlockInnerPadding = courseBlockInnerPaddingDp.dp,
    courseBlockAlpha = courseBlockAlphaFloat,
    fontScale = courseBlockFontScale,
    courseColorMaps = courseColorMaps,
    hideGridLines = hideGridLines,
    hideSectionTime = hideSectionTime,
    hideDateUnderDay = hideDateUnderDay,
    showStartTime = showStartTime,
    hideLocation = hideLocation,
    hideTeacher = hideTeacher,
    removeLocationAt = removeLocationAt,
    backgroundImagePath = backgroundImagePath ?: "",
    textAlignCenterHorizontal = textAlignCenterHorizontal,
    textAlignCenterVertical = textAlignCenterVertical,
    borderType = borderType.toSharedBorderType(),
    scheduleMode = scheduleMode.toSharedGridMode(),
    pageTextColor = pageTextColorLong?.let { Color(it) },
    courseTextColor = courseTextColorLong?.let { Color(it) },
)

fun Course.toScheduleCourseItem(weeks: List<Int> = emptyList()): ScheduleCourseItem =
    ScheduleCourseItem(
        id = id,
        name = name,
        teacher = teacher,
        position = position,
        day = day,
        startSection = startSection,
        endSection = endSection,
        isCustomTime = isCustomTime,
        customStartTime = customStartTime,
        customEndTime = customEndTime,
        colorInt = colorInt,
        remark = remark,
        weeks = weeks,
    )

fun CourseWithWeeks.toScheduleCourseItem(): ScheduleCourseItem =
    course.toScheduleCourseItem(weeks = weeks.map { it.weekNumber })

fun TimeSlot.toScheduleTimeSlotModel(): ScheduleTimeSlotModel =
    ScheduleTimeSlotModel(number = number, startTime = startTime, endTime = endTime)

fun MergedCourseBlock.toScheduleMergedBlock(): ScheduleMergedBlock =
    ScheduleMergedBlock(
        day = day,
        startSection = startSection,
        endSection = endSection,
        courses = courses.map { it.toScheduleCourseItem() },
        needsProportionalRendering = needsProportionalRendering,
        isVisualDemoted = isVisualDemoted,
        nonActiveRanges = nonActiveRanges,
        clusterCourses = clusterCourses.map { it.toScheduleCourseItem() },
    )
