package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.exam_badge_short
import com.wild0408.nanxinshiguang.uishared.resources.exam_status_finished
import com.wild0408.nanxinshiguang.uishared.resources.location_on_24px
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import com.haooz.softglass.shape.ContinuousCapsule

@Composable
internal fun CleanTimelineCourseItem(
    item: TodayCourseItem,
    dotColor: Color,
    phase: TodayCoursePhase,
    isFirst: Boolean,
    isLast: Boolean,
    onOpenLocation: (String) -> Unit,
    onClickExam: (ExamRecord) -> Unit,
) {
    val isFinished = phase == TodayCoursePhase.FINISHED
    val isOngoing = phase == TodayCoursePhase.ONGOING
    val examAccent = if (NexioTheme.isDark) TodayExamAccentDark else TodayExamAccentLight
    val ongoingAccent = if (item.isExam) TodayExamBadgeBg else OngoingGreen
    val lineColor = NexioTheme.colorScheme.outline.copy(alpha = 0.18f)
    val nodeColor = when (phase) {
        TodayCoursePhase.ONGOING -> ongoingAccent
        TodayCoursePhase.UPCOMING -> dotColor
        TodayCoursePhase.FINISHED -> NexioTheme.colorScheme.outline.copy(alpha = 0.42f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 48.dp)
                .fillMaxHeight()
                .padding(end = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Center,
        ) {
            NexioText(
                text = item.startTime ?: "${item.course.startSection ?: 1}节",
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 13.sp,
                fontWeight = if (isOngoing) FontWeight.Bold else FontWeight.SemiBold,
                color = when (phase) {
                    TodayCoursePhase.ONGOING -> ongoingAccent
                    TodayCoursePhase.UPCOMING -> NexioTheme.colorScheme.onSurface
                    TodayCoursePhase.FINISHED -> NexioTheme.colorScheme.onSurfaceVariantSummary
                },
            )
            item.endTime?.let { end ->
                NexioText(
                    text = end,
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 10.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.72f),
                )
            }
        }

        Column(
            modifier = Modifier
                .width(20.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .weight(1f)
                    .background(if (isFirst) Color.Transparent else lineColor),
            )
            Box(
                modifier = Modifier.size(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isOngoing) {
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(ContinuousCapsule)
                            .background(ongoingAccent.copy(alpha = 0.2f)),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(if (isOngoing) 8.dp else 7.dp)
                        .clip(ContinuousCapsule)
                        .background(nodeColor),
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .weight(1f)
                    .background(if (isLast) Color.Transparent else lineColor),
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        val examRecord = item.examRecord
        Card(
            modifier = Modifier
                .weight(1f)
                .alpha(if (isFinished) 0.54f else 1f)
                .then(
                    if (examRecord != null) {
                        Modifier.pressSpringClickable(
                            pressedScale = 0.98f,
                            hapticOnClick = true,
                            onClick = { onClickExam(examRecord) },
                        )
                    } else {
                        Modifier
                    },
                )
                .semantics(mergeDescendants = true) {},
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (item.isExam) {
                        Box(
                            modifier = Modifier
                                .clip(ContinuousRoundedRectangle(5.dp))
                                .background(TodayExamBadgeBg)
                                .padding(horizontal = 5.dp, vertical = 1.5.dp),
                        ) {
                            NexioText(
                                text = stringResource(Res.string.exam_badge_short),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                    NexioText(
                        text = item.course.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val secStart = item.course.startSection
                    val secEnd = item.course.endSection
                    val trailingText = when {
                        item.isExam && isOngoing -> "考试进行中"
                        item.isExam && phase == TodayCoursePhase.UPCOMING -> "即将开考"
                        item.isExam -> stringResource(Res.string.exam_status_finished)
                        isOngoing -> "上课中"
                        secStart != null && secEnd != null -> if (secStart == secEnd) "第${secStart}节" else "${secStart}–${secEnd}节"
                        else -> null
                    }
                    trailingText?.let { tag ->
                        NexioText(
                            text = tag,
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 11.sp,
                            fontWeight = if (isOngoing || (item.isExam && !isFinished)) FontWeight.SemiBold else FontWeight.Normal,
                            color = when {
                                isOngoing -> ongoingAccent
                                item.isExam && !isFinished -> examAccent
                                else -> NexioTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                }

                val position = item.course.position.trim()
                val teacher = item.course.teacher.trim()
                if (position.isNotBlank() || teacher.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (position.isNotBlank()) {
                            ClassroomLocationBadge(
                                position = position,
                                accentColor = when {
                                    isOngoing -> ongoingAccent
                                    item.isExam -> examAccent
                                    else -> NexioTheme.colorScheme.primary
                                },
                                onClick = { onOpenLocation(position) },
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (teacher.isNotBlank()) {
                            NexioText(
                                text = teacher,
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ClassroomLocationBadge(
    position: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { ContinuousRoundedRectangle(7.dp) }
    Row(
        modifier = modifier
            .clip(shape)
            .background(accentColor.copy(alpha = 0.11f))
            .clickable(
                onClickLabel = "在校园地图中查看",
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "教室位置 $position，点击在校园地图中查看"
            }
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        NexioIcon(
            imageVector = vectorResource(Res.drawable.location_on_24px),
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(13.dp),
        )
        NexioText(
            text = position,
            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun QuietDailyQuoteFooter(
    quote: DailyQuote,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    AnimatedContent(
        targetState = quote,
        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
        label = "dailyQuoteTransition",
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 12.dp),
    ) { q ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .clip(ContinuousCapsule)
                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.35f)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                NexioText(
                    text = q.text,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                val src = q.source
                if (!src.isNullOrBlank()) {
                    NexioText(
                        text = "— $src",
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.72f),
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        }
    }
}
