package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamDateUtils
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridMode
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleMergedBlock
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.exam_badge_short
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringResource

internal val WeeklyExamAccentLight = Color(0xFFD97706)
internal val WeeklyExamAccentDark = Color(0xFFF59E0B)
internal val WeeklyExamSurfaceLight = Color(0xFFFEEBD0)
internal val WeeklyExamSurfaceDark = Color(0xFF5C2E14)
internal val WeeklyExamBadgeBg = Color(0xFFE05A47)

internal fun List<ScheduleMergedBlock>.hasActiveWeekendCourse(): Boolean =
    any { !it.isVisualDemoted && (it.day == 6 || it.day == 7) }

@Composable
internal fun WeeklySchedulePageGrid(
    pageCourses: List<ScheduleMergedBlock>,
    timeSlots: List<ScheduleTimeSlotModel>,
    slotCount: Int,
    style: ScheduleGridStyleComposed,
    cardShape: ContinuousRoundedRectangle,
    gridLineColor: Color,
    sectionHeightPx: Float,
    gridLineStrokePx: Float,
    pageColWidth: Dp,
    pageDayColIndexMap: Map<Int, Int>,
    isCurrentWeekPage: Boolean,
    currentSectionIndex: Int,
    today: LocalDate,
    isDark: Boolean,
    hasWallpaper: Boolean,
    examRecordsByCourseId: Map<String, ExamRecord>,
    onExamClick: (ExamRecord) -> Unit,
    onBlockClick: (ScheduleMergedBlock) -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        WeeklyTimeAxisColumn(
            timeSlots = timeSlots,
            slotCount = slotCount,
            style = style,
            isCurrentWeekPage = isCurrentWeekPage,
            currentSectionIndex = currentSectionIndex,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .drawBehind {
                    if (!style.hideGridLines) {
                        for (row in 1 until slotCount) {
                            val y = sectionHeightPx * row
                            drawLine(
                                color = gridLineColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = gridLineStrokePx,
                            )
                        }
                    }
                },
        ) {
            val renderBlocks = remember(pageCourses) {
                pageCourses
                    .groupBy { Triple(it.day, it.startSection, it.endSection) }
                    .values
                    .map { group ->
                        val primaryBlock = group.firstOrNull { b ->
                            b.courses.firstOrNull()?.let { ScheduleExamDateUtils.isExamCourseId(it.id) } == true
                        } ?: group.firstOrNull { !it.isVisualDemoted } ?: group.first()
                        val orderedGroup = listOf(primaryBlock) + group.filter { it !== primaryBlock }
                        val mergedCluster = (orderedGroup.flatMap { it.clusterCourses } + orderedGroup.flatMap { it.courses })
                            .distinctBy { it.id }
                            .sortedByDescending { ScheduleExamDateUtils.isExamCourseId(it.id) }
                        primaryBlock.copy(
                            courses = orderedGroup.flatMap { it.courses }.distinctBy { it.id },
                            clusterCourses = mergedCluster,
                        )
                    }
            }
            renderBlocks.forEach { block ->
                val colIdx = pageDayColIndexMap[block.day] ?: return@forEach
                val topOffset = style.sectionHeight * block.startSection
                val blockHeight = (style.sectionHeight * (block.endSection - block.startSection))
                    .coerceAtLeast(24.dp)
                val primaryCourse = block.courses.firstOrNull() ?: return@forEach
                val isExamBlock = ScheduleExamDateUtils.isExamCourseId(primaryCourse.id)
                val examAccent = if (isDark) WeeklyExamAccentDark else WeeklyExamAccentLight
                val dual = style.courseColorMaps.getOrNull(primaryCourse.colorInt)
                val baseColor = when {
                    isExamBlock -> if (isDark) WeeklyExamSurfaceDark else WeeklyExamSurfaceLight
                    block.isVisualDemoted -> NexioTheme.colorScheme.surfaceContainerHigh
                    dual != null -> if (isDark) dual.darkColor else dual.lightColor
                    else -> NexioTheme.colorScheme.primary
                }

                val staggeredOverlap = renderBlocks.any { other ->
                    other !== block &&
                        other.day == block.day &&
                        other.startSection < block.endSection - 0.01f &&
                        other.endSection > block.startSection + 0.01f
                }
                val subColInfo = if (staggeredOverlap) block.nonActiveRanges.firstOrNull() else null
                val totalSubCols = subColInfo?.second?.toInt()?.coerceAtLeast(1) ?: 1
                val subColIdx = subColInfo?.first?.toInt()?.coerceIn(0, totalSubCols - 1) ?: 0
                val cardWidth = pageColWidth / totalSubCols
                val cardX = pageColWidth * colIdx + cardWidth * subColIdx

                val isOngoing = isCurrentWeekPage &&
                    block.day == today.dayOfWeek.isoDayNumber &&
                    currentSectionIndex >= 1 &&
                    block.startSection <= (currentSectionIndex - 1f) &&
                    block.endSection > (currentSectionIndex - 1f)

                ScheduleCourseCard(
                    block = block,
                    baseColor = baseColor,
                    alpha = when {
                        isExamBlock -> style.courseBlockAlpha.coerceAtLeast(0.88f)
                        block.isVisualDemoted -> 0.45f
                        else -> style.courseBlockAlpha
                    },
                    shape = cardShape,
                    hasWallpaper = hasWallpaper && !NexioMaterial.isNone(),
                    style = style,
                    isOngoing = isOngoing,
                    isExam = isExamBlock,
                    examAccentColor = examAccent,
                    modifier = Modifier
                        .offset(x = cardX, y = topOffset)
                        .width(cardWidth)
                        .height(blockHeight)
                        .padding(style.courseBlockOuterPadding),
                    onClick = {
                        val allInBlock = (block.clusterCourses.ifEmpty { block.courses })
                            .distinctBy { it.id }
                        val singleCourse = allInBlock.singleOrNull()
                        if (singleCourse != null && ScheduleExamDateUtils.isExamCourseId(singleCourse.id)) {
                            val examRecord = examRecordsByCourseId[singleCourse.id]
                            if (examRecord != null) {
                                onExamClick(examRecord)
                            } else {
                                onBlockClick(block)
                            }
                        } else {
                            onBlockClick(block)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun WeeklyTimeAxisColumn(
    timeSlots: List<ScheduleTimeSlotModel>,
    slotCount: Int,
    style: ScheduleGridStyleComposed,
    isCurrentWeekPage: Boolean,
    currentSectionIndex: Int,
) {
    Column(
        modifier = Modifier
            .width(style.timeColumnWidth)
            .fillMaxHeight(),
    ) {
        for (idx in 0 until slotCount) {
            val hourly = style.scheduleMode == ScheduleGridMode.TIME_24H_MODE
            val slot = if (hourly) null else timeSlots.getOrNull(idx)
            val isCurrent = !hourly && isCurrentWeekPage && currentSectionIndex == (idx + 1)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(style.sectionHeight),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NexioText(
                        text = if (hourly) "${idx.toString().padStart(2, '0')}:00" else "${slot?.number ?: (idx + 1)}",
                        fontSize = 12.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCurrent) {
                            NexioTheme.colorScheme.primary
                        } else {
                            (style.pageTextColor ?: NexioTheme.colorScheme.onSurface).copy(alpha = 0.85f)
                        },
                    )
                    if (!style.hideSectionTime && slot != null) {
                        NexioText(
                            text = slot.startTime,
                            fontSize = 9.sp,
                            color = (style.pageTextColor ?: NexioTheme.colorScheme.onSurfaceVariantSummary).copy(alpha = 0.7f),
                        )
                        if (slot.endTime.isNotBlank()) {
                            NexioText(
                                text = slot.endTime,
                                fontSize = 9.sp,
                                color = (style.pageTextColor ?: NexioTheme.colorScheme.onSurfaceVariantSummary).copy(alpha = 0.7f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScheduleCourseCard(
    block: ScheduleMergedBlock,
    baseColor: Color,
    alpha: Float,
    shape: ContinuousRoundedRectangle,
    hasWallpaper: Boolean,
    style: ScheduleGridStyleComposed,
    isOngoing: Boolean = false,
    isExam: Boolean = false,
    examAccentColor: Color = WeeklyExamAccentLight,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = block.courses.firstOrNull() ?: return
    val resolvedAlpha = alpha.coerceIn(0.15f, 1f)
    val textPalette = resolveCourseCardTextPalette(
        baseColor = baseColor,
        alpha = resolvedAlpha,
        backdropColor = NexioTheme.colorScheme.background,
        explicitTextColor = if (isExam) null else style.courseTextColor,
        isVisualDemoted = !isExam && block.isVisualDemoted,
        demotedFallback = NexioTheme.colorScheme.onSurfaceVariantSummary,
    )
    val textColor = textPalette.primaryText

    val surfaceModifier = when {
        isExam -> Modifier
            .clip(shape)
            .background(baseColor.copy(alpha = resolvedAlpha))
            .border(
                if (isOngoing) 2.dp else 1.dp,
                if (isOngoing) WeeklyExamBadgeBg else examAccentColor,
                shape,
            )

        hasWallpaper -> Modifier
            .clip(shape)
            .background(baseColor.copy(alpha = resolvedAlpha))
            .border(
                if (isOngoing) 2.dp else 0.5.dp,
                if (isOngoing) {
                    Color(0xFF2F6FED)
                } else if (textPalette.isLightSurface) {
                    Color.Black.copy(alpha = 0.08f)
                } else {
                    Color.White.copy(alpha = 0.26f)
                },
                shape,
            )

        else -> Modifier
            .clip(shape)
            .background(baseColor.copy(alpha = resolvedAlpha))
            .border(
                if (isOngoing) 2.dp else 0.dp,
                if (isOngoing) Color(0xFF2F6FED) else Color.Transparent,
                shape,
            )
    }

    val totalCount = maxOf(block.courses.size, block.clusterCourses.size)

    Box(
        modifier = modifier
            .pressSpringClickable(pressedScale = 0.94f, onClick = onClick)
            .then(surfaceModifier)
            .padding(style.courseBlockInnerPadding),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(if (style.textAlignCenterVertical) Alignment.Center else Alignment.TopStart),
            horizontalAlignment = if (style.textAlignCenterHorizontal) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!isExam && block.isVisualDemoted) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(4.dp))
                        .background(NexioTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    NexioText(
                        text = "非本周",
                        fontSize = (8.5f * style.fontScale).sp,
                        lineHeight = (10f * style.fontScale).sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
            }
            NexioText(
                text = primary.name,
                fontSize = (11.5f * style.fontScale).sp,
                lineHeight = (14f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                textAlign = if (style.textAlignCenterHorizontal) TextAlign.Center else TextAlign.Start,
                maxLines = if (block.isVisualDemoted) 2 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = if (isExam) Modifier.padding(end = 18.dp) else Modifier,
            )
            if (isExam && !primary.customStartTime.isNullOrBlank() && !primary.customEndTime.isNullOrBlank()) {
                NexioText(
                    text = "${primary.customStartTime}-${primary.customEndTime}",
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = (9.5f * style.fontScale).sp,
                    lineHeight = (11.5f * style.fontScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPalette.secondaryText,
                    textAlign = if (style.textAlignCenterHorizontal) TextAlign.Center else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if ((isExam || !style.hideLocation) && primary.position.isNotBlank()) {
                val loc = if (style.removeLocationAt) {
                    primary.position.removePrefix("@")
                } else {
                    "@${primary.position.removePrefix("@")}"
                }
                NexioText(
                    text = loc,
                    fontSize = (10f * style.fontScale).sp,
                    lineHeight = (12f * style.fontScale).sp,
                    color = textPalette.secondaryText,
                    textAlign = if (style.textAlignCenterHorizontal) TextAlign.Center else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!isExam && !style.hideTeacher && primary.teacher.isNotBlank()) {
                NexioText(
                    text = primary.teacher,
                    fontSize = (9.5f * style.fontScale).sp,
                    color = textPalette.tertiaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (isExam) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(ContinuousRoundedRectangle(4.dp))
                    .background(WeeklyExamBadgeBg)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                NexioText(
                    text = stringResource(Res.string.exam_badge_short),
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        if (totalCount > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(ContinuousRoundedRectangle(5.dp))
                    .background(textPalette.badgeBackground)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                NexioText(
                    text = "${totalCount}门",
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPalette.badgeText,
                    maxLines = 1,
                )
            }
        }
    }
}
