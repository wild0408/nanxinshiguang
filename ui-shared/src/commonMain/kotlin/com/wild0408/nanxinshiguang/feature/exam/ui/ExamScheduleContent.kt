package com.wild0408.nanxinshiguang.feature.exam.ui

import com.wild0408.nanxinshiguang.uishared.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.wild0408.nanxinshiguang.uishared.resources.date_format_month_day
import com.wild0408.nanxinshiguang.uishared.resources.exam_countdown_in
import com.wild0408.nanxinshiguang.uishared.resources.exam_countdown_label
import com.wild0408.nanxinshiguang.uishared.resources.exam_days_left_format
import com.wild0408.nanxinshiguang.uishared.resources.exam_empty_desc_default
import com.wild0408.nanxinshiguang.uishared.resources.exam_empty_desc_with_sem
import com.wild0408.nanxinshiguang.uishared.resources.exam_empty_title
import com.wild0408.nanxinshiguang.uishared.resources.exam_next_badge
import com.wild0408.nanxinshiguang.uishared.resources.exam_refresh_a11y
import com.wild0408.nanxinshiguang.uishared.resources.exam_remaining_only
import com.wild0408.nanxinshiguang.uishared.resources.exam_remaining_with_sem
import com.wild0408.nanxinshiguang.uishared.resources.exam_section_finished
import com.wild0408.nanxinshiguang.uishared.resources.exam_section_upcoming
import com.wild0408.nanxinshiguang.uishared.resources.exam_status_finished
import com.wild0408.nanxinshiguang.uishared.resources.exam_title
import com.wild0408.nanxinshiguang.uishared.resources.exam_unbound_action
import com.wild0408.nanxinshiguang.uishared.resources.exam_unbound_desc
import com.wild0408.nanxinshiguang.uishared.resources.exam_unbound_title
import com.wild0408.nanxinshiguang.uishared.resources.service_day_today
import com.wild0408.nanxinshiguang.uishared.resources.service_day_tomorrow
import com.wild0408.nanxinshiguang.uishared.resources.service_days_later_compact
import org.jetbrains.compose.resources.stringArrayResource
import com.wild0408.nanxinshiguang.uishared.resources.week_days_names

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleStatus
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import com.haooz.softglass.shape.ContinuousRoundedRectangle

@Composable
fun ExamScheduleContent(
    state: ExamScheduleState,
    onRefresh: () -> Unit,
    onOpenPortalAccount: () -> Unit,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }

    val exams = state.snapshot?.exams.orEmpty()
    val (upcoming, finished) = remember(exams, today) {
        val up = mutableListOf<Pair<ExamRecord, Int>>()
        val done = mutableListOf<Pair<ExamRecord, Int>>()
        exams.forEach { exam ->
            val d = runCatching { LocalDate.parse(exam.date) }.getOrNull()
            val daysLeft = if (d != null) today.daysUntil(d) else 0
            if (daysLeft >= 0) up.add(exam to daysLeft) else done.add(exam to daysLeft)
        }
        up to done.reversed()
    }

    DocumentPageScaffold(
        title = stringResource(Res.string.exam_title),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = {
                    if (!state.loading) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefresh()
                    }
                },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(Res.string.exam_refresh_a11y),
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        NexioPullRefreshBox(
            isRefreshing = state.loading,
            onRefresh = { if (!state.loading) onRefresh() },
            indicatorTopPadding = paddingValues.calculateTopPadding(),
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            if (!state.error.isNullOrBlank()) {
                item(key = "error_banner") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = state.error.orEmpty(),
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            when {
                state.status == ExamScheduleStatus.NotLoggedIn && state.snapshot == null -> {
                    item(key = "not_logged_in") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.exam_unbound_title),
                                    style = NexioTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = stringResource(Res.string.exam_unbound_desc),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = stringResource(Res.string.exam_unbound_action),
                                    primary = true,
                                    onClick = { onOpenPortalAccount() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                state.loading && state.snapshot == null -> {
                    item(key = "loading_skeleton") {
                        NexioSkeletonListCard(rows = 4)
                    }
                }

                exams.isEmpty() -> {
                    item(key = "empty") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 30.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.exam_empty_title),
                                    style = NexioTheme.textStyles.body1,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                val sem = state.snapshot?.semesterName.orEmpty()
                                NexioText(
                                    text = if (sem.isNotBlank()) {
                                        stringResource(Res.string.exam_empty_desc_with_sem, sem)
                                    } else {
                                        stringResource(Res.string.exam_empty_desc_default)
                                    },
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }

                else -> {
                    // 顶部最近一场考试倒计时纯净主卡
                    val nextExam = upcoming.firstOrNull()
                    if (nextExam != null) {
                        item(key = "next_exam_hero") {
                            NextExamHeroCard(
                                exam = nextExam.first,
                                daysLeft = nextExam.second,
                                semesterName = state.snapshot?.semesterName.orEmpty(),
                                remainingCount = upcoming.size,
                            )
                        }
                    }

                    if (upcoming.isNotEmpty()) {
                        item(key = "upcoming_title") {
                            SmallTitle(text = stringResource(Res.string.exam_section_upcoming, upcoming.size))
                        }
                        itemsIndexed(upcoming, key = { index, item -> "up_${index}_${item.first.id}" }) { _, (exam, daysLeft) ->
                            ExamItemCard(exam = exam, daysLeft = daysLeft, finished = false)
                        }
                    }

                    if (finished.isNotEmpty()) {
                        item(key = "finished_title") {
                            SmallTitle(text = stringResource(Res.string.exam_section_finished, finished.size))
                        }
                        itemsIndexed(finished, key = { index, item -> "done_${index}_${item.first.id}" }) { _, (exam, daysLeft) ->
                            ExamItemCard(exam = exam, daysLeft = daysLeft, finished = true)
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun NextExamHeroCard(
    exam: ExamRecord,
    daysLeft: Int,
    semesterName: String,
    remainingCount: Int,
) {
    val primary = NexioTheme.colorScheme.primary
    val countdownText = when (daysLeft) {
        0 -> stringResource(Res.string.service_day_today)
        1 -> stringResource(Res.string.service_day_tomorrow)
        else -> stringResource(Res.string.exam_days_left_format, daysLeft)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(8.dp))
                        .background(primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.exam_next_badge),
                        style = NexioTheme.textStyles.footnote2,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                    )
                }
                NexioText(
                    text = if (semesterName.isNotBlank()) {
                        stringResource(Res.string.exam_remaining_with_sem, semesterName, remainingCount)
                    } else {
                        stringResource(Res.string.exam_remaining_only, remainingCount)
                    },
                    style = NexioTheme.textStyles.footnote1.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NexioText(
                        text = exam.courseName,
                        style = NexioTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    NexioText(
                        text = "${formatExamDateLine(exam.date)} ${exam.startTime}-${exam.endTime}",
                        style = NexioTheme.textStyles.body2.copy(
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (exam.location.isNotBlank()) {
                        NexioText(
                            text = exam.location,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    NexioText(
                        text = if (daysLeft <= 1) stringResource(Res.string.exam_countdown_label) else stringResource(Res.string.exam_countdown_in),
                        style = NexioTheme.textStyles.footnote2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = countdownText,
                        style = TextStyle(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExamItemCard(
    exam: ExamRecord,
    daysLeft: Int,
    finished: Boolean,
) {
    val primary = NexioTheme.colorScheme.primary
    val badgeText = when {
        finished -> stringResource(Res.string.exam_status_finished)
        daysLeft == 0 -> stringResource(Res.string.service_day_today)
        daysLeft == 1 -> stringResource(Res.string.service_day_tomorrow)
        else -> stringResource(Res.string.service_days_later_compact, daysLeft)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(42.dp)
                    .clip(ContinuousRoundedRectangle(2.dp))
                    .background(
                        if (finished) NexioTheme.colorScheme.outline.copy(alpha = 0.45f)
                        else primary,
                    ),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                NexioText(
                    text = exam.courseName,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = if (finished) NexioTheme.colorScheme.onSurfaceVariantSummary else NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = "${formatExamDateLine(exam.date)} ${exam.startTime}-${exam.endTime}" +
                        if (exam.location.isNotBlank()) " · ${exam.location}" else "",
                    style = NexioTheme.textStyles.footnote1.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (exam.remark.isNotBlank()) {
                    NexioText(
                        text = exam.remark,
                        style = NexioTheme.textStyles.footnote2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(ContinuousRoundedRectangle(8.dp))
                    .background(
                        if (finished) NexioTheme.colorScheme.surfaceContainer
                        else primary.copy(alpha = 0.12f),
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                NexioText(
                    text = badgeText,
                    style = NexioTheme.textStyles.footnote2.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = if (finished) NexioTheme.colorScheme.onSurfaceVariantSummary else primary,
                )
            }
        }
    }
}

@Composable
private fun formatExamDateLine(dateStr: String): String {
    val d = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return dateStr
    val weekDays = stringArrayResource(Res.array.week_days_names)
    val wdIdx = when (d.dayOfWeek) {
        DayOfWeek.MONDAY -> 0
        DayOfWeek.TUESDAY -> 1
        DayOfWeek.WEDNESDAY -> 2
        DayOfWeek.THURSDAY -> 3
        DayOfWeek.FRIDAY -> 4
        DayOfWeek.SATURDAY -> 5
        DayOfWeek.SUNDAY -> 6
    }
    val wd = weekDays.getOrElse(wdIdx) { "" }
    val monthDay = stringResource(Res.string.date_format_month_day, d.month.number, d.day)
    return "$monthDay $wd".trim()
}
