package com.wild0408.nanxinshiguang.ui.service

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.data.model.ExamRecord
import com.wild0408.nanxinshiguang.data.repository.ExamScheduleStatus
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.viewmodel.service.ExamScheduleViewModel
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock

@Composable
fun ExamScheduleScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: ExamScheduleViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
        title = "考试安排",
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = { if (!state.loading) viewModel.refresh() },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = "刷新考试安排",
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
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
                                    text = "尚未绑定统一门户",
                                    style = NexioTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = "绑定一次统一门户后即可查询教务考试安排与考前倒计时",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = "前往绑定",
                                    primary = true,
                                    onClick = { onNavigate(Destination.PortalAccount) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                state.loading && state.snapshot == null -> {
                    item(key = "loading") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = "正在从教务同步考试安排...",
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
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
                                    text = "当前学期暂无已发布的考试安排",
                                    style = NexioTheme.textStyles.body1,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                val sem = state.snapshot?.semesterName.orEmpty()
                                NexioText(
                                    text = if (sem.isNotBlank()) "$sem · 教务发布排考后点右上角即可刷新" else "教务发布排考后点右上角刷新同步",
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
                            SmallTitle(text = "即将考试（${upcoming.size} 门）")
                        }
                        items(upcoming, key = { "up_${it.first.id}" }) { (exam, daysLeft) ->
                            ExamItemCard(exam = exam, daysLeft = daysLeft, finished = false)
                        }
                    }

                    if (finished.isNotEmpty()) {
                        item(key = "finished_title") {
                            SmallTitle(text = "已结束（${finished.size} 门）")
                        }
                        items(finished, key = { "done_${it.first.id}" }) { (exam, daysLeft) ->
                            ExamItemCard(exam = exam, daysLeft = daysLeft, finished = true)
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
        0 -> "今天"
        1 -> "明天"
        else -> "$daysLeft 天"
    }

    Card(modifier = Modifier.fillMaxWidth()) {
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = "下一场考试",
                        style = NexioTheme.textStyles.footnote2,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                    )
                }
                NexioText(
                    text = if (semesterName.isNotBlank()) "$semesterName · 待考 $remainingCount 门" else "待考 $remainingCount 门",
                    style = NexioTheme.textStyles.footnote1,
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
                        style = NexioTheme.textStyles.body2,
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
                        text = if (daysLeft <= 1) "倒计时" else "还有",
                        style = NexioTheme.textStyles.footnote2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = countdownText,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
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
        finished -> "已结束"
        daysLeft == 0 -> "今天"
        daysLeft == 1 -> "明天"
        else -> "${daysLeft}天后"
    }

    Card(modifier = Modifier.fillMaxWidth()) {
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
                    .clip(RoundedCornerShape(2.dp))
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
                    style = NexioTheme.textStyles.footnote1,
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (finished) NexioTheme.colorScheme.surfaceContainer
                        else primary.copy(alpha = 0.12f),
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                NexioText(
                    text = badgeText,
                    style = NexioTheme.textStyles.footnote2,
                    fontWeight = FontWeight.SemiBold,
                    color = if (finished) NexioTheme.colorScheme.onSurfaceVariantSummary else primary,
                )
            }
        }
    }
}

private fun formatExamDateLine(dateStr: String): String {
    val d = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return dateStr
    val wd = when (d.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
    return "${d.month.number}月${d.day}日 $wd"
}
