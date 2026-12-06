package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapQueryMatcher
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamMapper
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * 周课表 / 今日课表共用的考试详情底部弹窗。
 */
@Composable
fun ExamDetailBottomSheet(
    exam: ExamRecord?,
    onDismiss: () -> Unit,
    onNavigateToMap: (String) -> Unit,
    onOpenAllExams: () -> Unit,
) {
    var displayedExam by remember { mutableStateOf(exam) }
    if (exam != null) {
        displayedExam = exam
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = exam != null,
        title = stringResource(R.string.exam_detail_title),
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val currentExam = displayedExam ?: return@BlurBottomSheet
        val today = remember {
            Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        }
        val examDate = remember(currentExam.date) {
            ScheduleExamMapper.parseExamDate(currentExam)
        }
        val daysLeft = remember(examDate, today) {
            examDate?.let { today.daysUntil(it) }
        }
        val primary = NexioTheme.colorScheme.primary
        val isFinished = daysLeft != null && daysLeft < 0

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))

            // 头部：考徽标 + 课程名称 + 倒计时胶囊
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isFinished) NexioTheme.colorScheme.surfaceContainer
                                    else primary.copy(alpha = 0.14f),
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            NexioText(
                                text = stringResource(R.string.exam_badge_short),
                                style = NexioTheme.textStyles.footnote1,
                                fontWeight = FontWeight.Bold,
                                color = if (isFinished) NexioTheme.colorScheme.onSurfaceVariantSummary else primary,
                            )
                        }

                        NexioText(
                            text = currentExam.courseName,
                            style = NexioTheme.textStyles.title4,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (daysLeft != null) {
                        val countdownText = when {
                            daysLeft < 0 -> stringResource(R.string.exam_status_finished)
                            daysLeft == 0 -> stringResource(R.string.exam_countdown_today)
                            daysLeft == 1 -> stringResource(R.string.exam_countdown_tomorrow)
                            else -> stringResource(R.string.exam_countdown_days_left, daysLeft)
                        }
                        val chipBg = when {
                            daysLeft < 0 -> NexioTheme.colorScheme.surfaceContainer
                            daysLeft == 0 -> NexioTheme.colorScheme.error.copy(alpha = 0.14f)
                            else -> primary.copy(alpha = 0.12f)
                        }
                        val chipFg = when {
                            daysLeft < 0 -> NexioTheme.colorScheme.onSurfaceVariantSummary
                            daysLeft == 0 -> NexioTheme.colorScheme.error
                            else -> primary
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(chipBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            NexioText(
                                text = countdownText,
                                style = NexioTheme.textStyles.footnote1.copy(
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = chipFg,
                            )
                        }
                    }
                }
            }

            // 详情信息卡：日期、精确时间、考场地点、备注/座位
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExamDetailInfoRow(
                        label = stringResource(R.string.exam_detail_date_label),
                        value = formatExamDetailDate(examDate, currentExam.date),
                        useTabularNums = true,
                    )
                    ExamDetailInfoRow(
                        label = stringResource(R.string.exam_detail_time_label),
                        value = "${currentExam.startTime} - ${currentExam.endTime}",
                        useTabularNums = true,
                    )
                    ExamDetailInfoRow(
                        label = stringResource(R.string.exam_detail_location_label),
                        value = currentExam.location.ifBlank {
                            stringResource(R.string.exam_detail_location_tbd)
                        },
                        useTabularNums = false,
                    )
                    if (currentExam.remark.isNotBlank()) {
                        ExamDetailInfoRow(
                            label = stringResource(R.string.exam_detail_remark_label),
                            value = currentExam.remark,
                            useTabularNums = false,
                        )
                    }
                }
            }

            // 操作区：地图查看考场 & 全部考试安排
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NexioTextButton(
                    text = stringResource(R.string.exam_detail_action_map),
                    primary = true,
                    enabled = currentExam.location.isNotBlank(),
                    onClick = {
                        val query = CampusMapQueryMatcher.extractCampusBuildingQuery(currentExam.location)
                        onNavigateToMap(query)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                NexioTextButton(
                    text = stringResource(R.string.exam_detail_action_all_exams),
                    primary = false,
                    onClick = onOpenAllExams,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ExamDetailInfoRow(
    label: String,
    value: String,
    useTabularNums: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(end = 16.dp),
        )
        NexioText(
            text = value,
            style = if (useTabularNums) {
                NexioTheme.textStyles.body2.copy(fontFeatureSettings = TabularNumberFontFeature)
            } else {
                NexioTheme.textStyles.body2
            },
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun formatExamDetailDate(date: LocalDate?, fallback: String): String {
    if (date == null) return fallback
    val weekDays = stringArrayResource(R.array.week_days_names)
    val wdIdx = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> 0
        DayOfWeek.TUESDAY -> 1
        DayOfWeek.WEDNESDAY -> 2
        DayOfWeek.THURSDAY -> 3
        DayOfWeek.FRIDAY -> 4
        DayOfWeek.SATURDAY -> 5
        DayOfWeek.SUNDAY -> 6
    }
    val wd = weekDays.getOrElse(wdIdx) { "" }
    val monthDay = stringResource(R.string.date_format_month_day, date.month.number, date.day)
    return "$monthDay $wd (${date})".trim()
}
