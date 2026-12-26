package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.withTabularNumbers
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

enum class WidgetPreviewKind {
    COMPACT_TODAY,
    TINY_NEXT_CLASS,
    DOUBLE_DAYS,
    LIST_VERTICAL,
    ELECTRICITY_COMPACT,
    ELECTRICITY_DETAILED,
    BULLETIN,
    EXPRESS,
}

/**
 * 与 `res/values/colors.xml` 和 `res/values-night/colors.xml` 中的原生小组件 Token 保持 1:1 一致。
 */
@Immutable
private data class NativeWidgetPalette(
    val bg: Color,
    val surfaceSubtle: Color,
    val stroke: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textHint: Color,
    val accentBlue: Color,
    val accentBlueBg: Color,
    val statusOk: Color,
    val statusOkBg: Color,
    val neutralPillBg: Color,
    val coursePurple: Color,
    val courseAmber: Color,
)

@Composable
private fun rememberNativeWidgetPalette(): NativeWidgetPalette {
    val isDark = NexioTheme.isDark
    return remember(isDark) {
        if (isDark) {
            NativeWidgetPalette(
                bg = Color(0xFF1E1E1E),
                surfaceSubtle = Color(0xFF2B2B2E),
                stroke = Color(0x1FFFFFFF),
                divider = Color(0x1AFFFFFF),
                textPrimary = Color(0xFFF2F2F2),
                textSecondary = Color(0xFFA8A8AE),
                textHint = Color(0xFF7E7E85),
                accentBlue = Color(0xFF277AF7),
                accentBlueBg = Color(0x29277AF7),
                statusOk = Color(0xFF4CD980),
                statusOkBg = Color(0x244CD980),
                neutralPillBg = Color(0xFF2E2E32),
                coursePurple = Color(0xFF9D7BFF),
                courseAmber = Color(0xFFF5A642),
            )
        } else {
            NativeWidgetPalette(
                bg = Color(0xFFFFFFFF),
                surfaceSubtle = Color(0xFFF3F5F8),
                stroke = Color(0x14000000),
                divider = Color(0x12000000),
                textPrimary = Color(0xFF1A1A1A),
                textSecondary = Color(0xFF666666),
                textHint = Color(0xFF9499A0),
                accentBlue = Color(0xFF3482FF),
                accentBlueBg = Color(0x1A3482FF),
                statusOk = Color(0xFF2E9E5B),
                statusOkBg = Color(0x1A2E9E5B),
                neutralPillBg = Color(0xFFF0F2F5),
                coursePurple = Color(0xFF7C5CFF),
                courseAmber = Color(0xFFE08A1E),
            )
        }
    }
}

@Composable
internal fun WidgetLivePreviewCard(
    kind: WidgetPreviewKind,
    modifier: Modifier = Modifier,
) {
    val palette = rememberNativeWidgetPalette()
    val isDark = NexioTheme.isDark
    val cardShape = remember { ContinuousRoundedRectangle(20.dp) }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (isDark) 16.dp else 10.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.42f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.48f else 0.16f),
            )
            .clip(cardShape)
            .background(palette.bg)
            .border(width = 0.75.dp, color = palette.stroke, shape = cardShape),
    ) {
        when (kind) {
            WidgetPreviewKind.COMPACT_TODAY -> CompactTodayPreviewContent(palette)
            WidgetPreviewKind.TINY_NEXT_CLASS -> TinyNextClassPreviewContent(palette)
            WidgetPreviewKind.DOUBLE_DAYS -> DoubleDaysPreviewContent(palette)
            WidgetPreviewKind.LIST_VERTICAL -> ListVerticalPreviewContent(palette)
            WidgetPreviewKind.ELECTRICITY_COMPACT -> ElectricityCompactPreviewContent(palette)
            WidgetPreviewKind.ELECTRICITY_DETAILED -> ElectricityDetailedPreviewContent(palette)
            WidgetPreviewKind.BULLETIN -> BulletinPreviewContent(palette)
            WidgetPreviewKind.EXPRESS -> ExpressWidgetPreviewContent()
        }
    }
}

/**
 * 1. 今日课程（2×2）— 对应 `widget_today_compact_native.xml` + `widget_item_course_common.xml`
 */
@Composable
private fun CompactTodayPreviewContent(palette: NativeWidgetPalette) {
    val weekDays = stringArrayResource(R.array.week_days_names)
    val wedLabel = weekDays.getOrElse(2) { "周三" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = wedLabel,
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 13.sp, lineHeight = 15.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(5.dp))
            NexioText(
                text = stringResource(R.string.widget_course_short_remaining, 3),
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp)
                    .withTabularNumbers(),
                color = palette.textHint,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.weight(1f))
            NativePillBadge(
                text = stringResource(R.string.status_current_week_format, 14),
                textColor = palette.accentBlue,
                bgColor = palette.accentBlueBg,
                horizontalPadding = 7.dp,
                verticalPadding = 2.5.dp,
                fontSize = 10.sp,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            CommonCourseRow(
                barColor = palette.statusOk,
                title = stringResource(R.string.widget_gallery_preview_course_math),
                timeRange = "08:00-09:40",
                position = stringResource(R.string.widget_gallery_preview_room_wenming),
                isOngoing = true,
                palette = palette,
            )
            NativeHorizontalDivider(palette)
            CommonCourseRow(
                barColor = palette.accentBlue,
                title = stringResource(R.string.widget_gallery_preview_course_physics),
                timeRange = "10:10-11:50",
                position = stringResource(R.string.widget_gallery_preview_room_mingde),
                isOngoing = false,
                palette = palette,
            )
        }
    }
}

/**
 * 对应 `widget_item_course_common.xml`
 */
@Composable
private fun CommonCourseRow(
    barColor: Color,
    title: String,
    timeRange: String,
    position: String,
    isOngoing: Boolean,
    palette: NativeWidgetPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(28.dp)
                .clip(ContinuousCapsule)
                .background(barColor),
        )
        Spacer(modifier = Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.footnote1.copy(fontSize = 12.sp, lineHeight = 14.sp),
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isOngoing) {
                    Spacer(modifier = Modifier.width(4.dp))
                    NativePillBadge(
                        text = stringResource(R.string.widget_course_ongoing),
                        textColor = palette.statusOk,
                        bgColor = palette.statusOkBg,
                        horizontalPadding = 5.dp,
                        verticalPadding = 1.5.dp,
                        fontSize = 8.5.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = timeRange,
                    style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp)
                        .withTabularNumbers(),
                    color = palette.textSecondary,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(6.dp))
                NexioText(
                    text = position,
                    style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp),
                    color = palette.textHint,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * 2. 下节课提醒（2×1）— 对应 `widget_tiny_native.xml` + `TinyNativeRenderer.kt`
 */
@Composable
private fun TinyNextClassPreviewContent(palette: NativeWidgetPalette) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(36.dp)
                .clip(ContinuousCapsule)
                .background(palette.accentBlue),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            NexioText(
                text = "14:00 - 15:40",
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp)
                    .withTabularNumbers(),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            NexioText(
                text = stringResource(R.string.widget_gallery_preview_course_dsa),
                style = NexioTheme.textStyles.body2.copy(fontSize = 13.sp, lineHeight = 15.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            NexioText(
                text = stringResource(R.string.widget_gallery_preview_room_mingde),
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp),
                color = palette.textHint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        NativePillBadge(
            text = stringResource(R.string.widget_course_short_remaining, 3),
            textColor = palette.accentBlue,
            bgColor = palette.accentBlueBg,
            horizontalPadding = 7.dp,
            verticalPadding = 4.dp,
            fontSize = 9.5.sp,
        )
    }
}

/**
 * 3. 今明双日课表（4×2）— 对应 `widget_double_days_native.xml` + `DoubleDaysNativeRenderer.kt`
 */
@Composable
private fun DoubleDaysPreviewContent(palette: NativeWidgetPalette) {
    val weekDays = stringArrayResource(R.array.week_days_names)
    val wedLabel = weekDays.getOrElse(2) { "周三" }
    val thuLabel = weekDays.getOrElse(3) { "周四" }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DoubleDayColumn(
            dateHeader = "${stringResource(R.string.widget_title_today)} · $wedLabel",
            headerColor = palette.textPrimary,
            badgeText = stringResource(R.string.widget_course_short_remaining, 2),
            badgeTextColor = palette.accentBlue,
            badgeBgColor = palette.accentBlueBg,
            firstBarColor = palette.statusOk,
            firstTitle = stringResource(R.string.widget_gallery_preview_course_dsa),
            firstTime = "14:00-15:40",
            firstRoom = "S302",
            firstOngoing = true,
            secondBarColor = palette.accentBlue,
            secondTitle = stringResource(R.string.widget_gallery_preview_course_os),
            secondTime = "16:00-17:40",
            secondRoom = "N204",
            palette = palette,
            modifier = Modifier.weight(1f),
        )

        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .width(1.dp)
                .fillMaxHeight()
                .background(palette.divider),
        )

        DoubleDayColumn(
            dateHeader = "${stringResource(R.string.widget_title_tomorrow)} · $thuLabel",
            headerColor = palette.textSecondary,
            badgeText = stringResource(R.string.widget_course_short_total, 2),
            badgeTextColor = palette.textSecondary,
            badgeBgColor = palette.neutralPillBg,
            firstBarColor = palette.coursePurple,
            firstTitle = stringResource(R.string.widget_gallery_preview_course_english),
            firstTime = "08:00-09:40",
            firstRoom = "410",
            firstOngoing = false,
            secondBarColor = palette.courseAmber,
            secondTitle = stringResource(R.string.widget_gallery_preview_course_network),
            secondTime = "10:10-11:50",
            secondRoom = "N204",
            palette = palette,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DoubleDayColumn(
    dateHeader: String,
    headerColor: Color,
    badgeText: String,
    badgeTextColor: Color,
    badgeBgColor: Color,
    firstBarColor: Color,
    firstTitle: String,
    firstTime: String,
    firstRoom: String,
    firstOngoing: Boolean,
    secondBarColor: Color,
    secondTitle: String,
    secondTime: String,
    secondRoom: String,
    palette: NativeWidgetPalette,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxHeight()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = dateHeader,
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                fontWeight = FontWeight.Bold,
                color = headerColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(4.dp))
            NativePillBadge(
                text = badgeText,
                textColor = badgeTextColor,
                bgColor = badgeBgColor,
                horizontalPadding = 6.dp,
                verticalPadding = 2.dp,
                fontSize = 9.sp,
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            CommonCourseRow(
                barColor = firstBarColor,
                title = firstTitle,
                timeRange = firstTime,
                position = firstRoom,
                isOngoing = firstOngoing,
                palette = palette,
            )
            NativeHorizontalDivider(palette)
            CommonCourseRow(
                barColor = secondBarColor,
                title = secondTitle,
                timeRange = secondTime,
                position = secondRoom,
                isOngoing = false,
                palette = palette,
            )
        }
    }
}

/**
 * 4. 课表列表（4×2）— 对应 `widget_list_vertical_native.xml` + `widget_item_course_list_node.xml`
 */
@Composable
private fun ListVerticalPreviewContent(palette: NativeWidgetPalette) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = stringResource(R.string.widget_gallery_preview_date_wed),
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 13.5.sp, lineHeight = 16.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(6.dp))
            NativePillBadge(
                text = stringResource(R.string.status_current_week_format, 14),
                textColor = palette.accentBlue,
                bgColor = palette.accentBlueBg,
                horizontalPadding = 7.dp,
                verticalPadding = 2.5.dp,
                fontSize = 10.sp,
            )
            Spacer(modifier = Modifier.weight(1f))
            NexioText(
                text = stringResource(R.string.widget_course_remaining_count, 3),
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 11.sp, lineHeight = 13.sp)
                    .withTabularNumbers(),
                color = palette.textSecondary,
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            ListNodeCourseRow(
                barColor = palette.statusOk,
                startTime = "08:00",
                endTime = "09:40",
                title = stringResource(R.string.widget_gallery_preview_course_math),
                meta = "${stringResource(R.string.widget_gallery_preview_room_wenming)} · ${stringResource(R.string.widget_gallery_preview_teacher_1)}",
                isOngoing = true,
                palette = palette,
            )
            NativeHorizontalDivider(palette)
            ListNodeCourseRow(
                barColor = palette.accentBlue,
                startTime = "10:10",
                endTime = "11:50",
                title = stringResource(R.string.widget_gallery_preview_course_dsa),
                meta = "${stringResource(R.string.widget_gallery_preview_room_mingde)} · ${stringResource(R.string.widget_gallery_preview_teacher_2)}",
                isOngoing = false,
                palette = palette,
            )
        }
    }
}

/**
 * 对应 `widget_item_course_list_node.xml`
 */
@Composable
private fun ListNodeCourseRow(
    barColor: Color,
    startTime: String,
    endTime: String,
    title: String,
    meta: String,
    isOngoing: Boolean,
    palette: NativeWidgetPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(34.dp)
                .clip(ContinuousCapsule)
                .background(barColor),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(
            modifier = Modifier.width(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            NexioText(
                text = startTime,
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 11.5.sp, lineHeight = 13.sp)
                    .withTabularNumbers(),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(3.dp))
            NexioText(
                text = endTime,
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp)
                    .withTabularNumbers(),
                color = palette.textHint,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.footnote1.copy(fontSize = 13.sp, lineHeight = 15.sp),
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isOngoing) {
                    Spacer(modifier = Modifier.width(6.dp))
                    NativePillBadge(
                        text = stringResource(R.string.widget_course_ongoing),
                        textColor = palette.statusOk,
                        bgColor = palette.statusOkBg,
                        horizontalPadding = 6.dp,
                        verticalPadding = 2.dp,
                        fontSize = 9.5.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            NexioText(
                text = meta,
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 11.sp, lineHeight = 13.sp),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 5. 宿舍电费·精简（2×2）— 对应 `widget_electricity_compact.xml` + `ElectricityWidgetRenderer.renderCompact`
 */
@Composable
private fun ElectricityCompactPreviewContent(palette: NativeWidgetPalette) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_electricity),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.accentBlue),
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            NexioText(
                text = stringResource(R.string.widget_gallery_preview_dorm_name),
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 12.sp, lineHeight = 14.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
            )
            NativeRefreshCircleButton(
                size = 26.dp,
                iconSize = 13.dp,
                palette = palette,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                NexioText(
                    text = "86.50",
                    style = NexioTheme.textStyles.title1.copy(fontSize = 28.sp, lineHeight = 30.sp)
                        .withTabularNumbers(),
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(3.dp))
                NexioText(
                    text = stringResource(R.string.widget_electricity_unit),
                    style = NexioTheme.textStyles.footnote2.copy(fontSize = 11.sp, lineHeight = 13.sp),
                    color = palette.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            NexioText(
                text = stringResource(R.string.widget_electricity_change_format, "-2.40"),
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp)
                    .withTabularNumbers(),
                color = palette.textHint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NativeStatusDotPill(
                    text = stringResource(R.string.widget_electricity_normal),
                    dotColor = palette.statusOk,
                    textColor = palette.statusOk,
                    bgColor = palette.statusOkBg,
                    dotSize = 5.5.dp,
                    horizontalPadding = 7.dp,
                    verticalPadding = 3.dp,
                    fontSize = 9.5.sp,
                )
                Spacer(modifier = Modifier.weight(1f))
                NexioText(
                    text = stringResource(R.string.widget_gallery_preview_elec_10m_ago),
                    style = NexioTheme.textStyles.footnote2.copy(fontSize = 9.5.sp, lineHeight = 11.sp)
                        .withTabularNumbers(),
                    color = palette.textHint,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/**
 * 6. 宿舍电费·详细（4×2）— 对应 `widget_electricity_detailed.xml` + `ElectricityWidgetRenderer.renderDetailed`
 */
@Composable
private fun ElectricityDetailedPreviewContent(palette: NativeWidgetPalette) {
    val updatedJustNow = stringResource(R.string.widget_electricity_updated_just_now)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_electricity),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.accentBlue),
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            NexioText(
                text = stringResource(R.string.widget_gallery_preview_dorm_name),
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 13.5.sp, lineHeight = 16.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
            NexioText(
                text = stringResource(R.string.widget_electricity_updated_format, updatedJustNow),
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.5.sp, lineHeight = 12.sp),
                color = palette.textHint,
                maxLines = 1,
                modifier = Modifier.padding(end = 8.dp),
            )
            NativeRefreshCircleButton(
                size = 28.dp,
                iconSize = 14.dp,
                palette = palette,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    NexioText(
                        text = "86.50",
                        style = NexioTheme.textStyles.title1.copy(fontSize = 32.sp, lineHeight = 34.sp)
                            .withTabularNumbers(),
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    NexioText(
                        text = stringResource(R.string.widget_electricity_unit),
                        style = NexioTheme.textStyles.footnote1.copy(fontSize = 12.sp, lineHeight = 14.sp),
                        color = palette.textSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                NativeStatusDotPill(
                    text = stringResource(R.string.widget_electricity_normal),
                    dotColor = palette.statusOk,
                    textColor = palette.statusOk,
                    bgColor = palette.statusOkBg,
                    dotSize = 6.dp,
                    horizontalPadding = 8.dp,
                    verticalPadding = 3.5.dp,
                    fontSize = 10.5.sp,
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(palette.divider),
            )

            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = stringResource(R.string.widget_gallery_preview_elec_health_label),
                        style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.5.sp, lineHeight = 12.sp),
                        color = palette.textSecondary,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    NexioText(
                        text = "87%",
                        style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.5.sp, lineHeight = 12.sp)
                            .withTabularNumbers(),
                        fontWeight = FontWeight.Bold,
                        color = palette.statusOk,
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                NativeHealthProgressBar(
                    progress = 0.87f,
                    fillColor = palette.statusOk,
                    trackColor = palette.surfaceSubtle,
                )
                Spacer(modifier = Modifier.height(8.dp))
                NexioText(
                    text = stringResource(R.string.widget_electricity_change_format, "-2.40"),
                    style = NexioTheme.textStyles.footnote2.copy(fontSize = 11.sp, lineHeight = 13.sp)
                        .withTabularNumbers(),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                NexioText(
                    text = stringResource(R.string.widget_electricity_estimated_days_format, 24),
                    style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.5.sp, lineHeight = 12.sp)
                        .withTabularNumbers(),
                    color = palette.textHint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 7. 信息公告（4×2）— 对应 `widget_bulletin_native.xml` + `widget_item_bulletin_node.xml`
 */
@Composable
private fun BulletinPreviewContent(palette: NativeWidgetPalette) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_bulletin),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.accentBlue),
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            NexioText(
                text = stringResource(R.string.widget_bulletin_title),
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 13.5.sp, lineHeight = 16.sp),
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(8.dp))
            NativeStatusDotPill(
                text = stringResource(R.string.widget_bulletin_mode_subscribed),
                dotColor = palette.statusOk,
                textColor = palette.accentBlue,
                bgColor = palette.accentBlueBg,
                dotSize = 5.5.dp,
                horizontalPadding = 8.dp,
                verticalPadding = 3.5.dp,
                fontSize = 10.sp,
            )
            Spacer(modifier = Modifier.weight(1f))
            NexioText(
                text = stringResource(R.string.widget_bulletin_unread_format, 2),
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.5.sp, lineHeight = 12.sp)
                    .withTabularNumbers(),
                color = palette.accentBlue,
                maxLines = 1,
                modifier = Modifier.padding(end = 8.dp),
            )
            NativeRefreshCircleButton(
                size = 26.dp,
                iconSize = 13.dp,
                palette = palette,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            BulletinNodeRow(
                title = stringResource(R.string.widget_gallery_preview_notice_1),
                category = stringResource(R.string.widget_gallery_preview_bulletin_cat_1),
                publisher = stringResource(R.string.widget_gallery_preview_bulletin_pub_1),
                date = "04-15",
                isUnread = true,
                palette = palette,
            )
            NativeHorizontalDivider(palette)
            BulletinNodeRow(
                title = stringResource(R.string.widget_gallery_preview_notice_2),
                category = stringResource(R.string.widget_gallery_preview_bulletin_cat_2),
                publisher = stringResource(R.string.widget_gallery_preview_bulletin_pub_2),
                date = "04-12",
                isUnread = false,
                palette = palette,
            )
        }
    }
}

/**
 * 对应 `widget_item_bulletin_node.xml`
 */
@Composable
private fun BulletinNodeRow(
    title: String,
    category: String,
    publisher: String,
    date: String,
    isUnread: Boolean,
    palette: NativeWidgetPalette,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isUnread) {
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(6.dp)
                        .clip(ContinuousCapsule)
                        .background(palette.accentBlue),
                )
            }
            NexioText(
                text = title,
                style = NexioTheme.textStyles.footnote1.copy(fontSize = 12.sp, lineHeight = 14.5.sp),
                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                color = if (isUnread) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NativePillBadge(
                text = category,
                textColor = palette.textSecondary,
                bgColor = palette.neutralPillBg,
                horizontalPadding = 6.dp,
                verticalPadding = 2.dp,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Normal,
            )
            Spacer(modifier = Modifier.width(6.dp))
            NexioText(
                text = publisher,
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp),
                color = palette.textHint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
            NexioText(
                text = date,
                style = NexioTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp)
                    .withTabularNumbers(),
                color = palette.textHint,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NativeHorizontalDivider(palette: NativeWidgetPalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.divider),
    )
}

@Composable
private fun NativePillBadge(
    text: String,
    textColor: Color,
    bgColor: Color,
    horizontalPadding: Dp = 7.dp,
    verticalPadding: Dp = 2.5.dp,
    fontSize: TextUnit = 10.sp,
    fontWeight: FontWeight = FontWeight.Bold,
) {
    Box(
        modifier = Modifier
            .clip(ContinuousCapsule)
            .background(bgColor)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote2.copy(fontSize = fontSize, lineHeight = fontSize * 1.2f),
            fontWeight = fontWeight,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NativeStatusDotPill(
    text: String,
    dotColor: Color,
    textColor: Color,
    bgColor: Color,
    dotSize: Dp,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    fontSize: TextUnit,
) {
    Row(
        modifier = Modifier
            .clip(ContinuousCapsule)
            .background(bgColor)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(ContinuousCapsule)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(4.dp))
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote2.copy(fontSize = fontSize, lineHeight = fontSize * 1.2f),
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NativeRefreshCircleButton(
    size: Dp,
    iconSize: Dp,
    palette: NativeWidgetPalette,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(ContinuousCapsule)
            .background(palette.surfaceSubtle),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_refresh),
            contentDescription = null,
            colorFilter = ColorFilter.tint(palette.textSecondary),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun NativeHealthProgressBar(
    progress: Float,
    fillColor: Color,
    trackColor: Color,
) {
    val barShape = remember { ContinuousRoundedRectangle(4.dp) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(barShape)
            .background(trackColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(barShape)
                .background(fillColor),
        )
    }
}
