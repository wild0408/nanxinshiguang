package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreState
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreStatus
import com.wild0408.nanxinshiguang.feature.grade.data.isPassed
import com.wild0408.nanxinshiguang.feature.grade.data.updatedAtText
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.label_credits
import com.wild0408.nanxinshiguang.uishared.resources.label_grade_point
import com.wild0408.nanxinshiguang.uishared.resources.label_score_composition
import com.wild0408.nanxinshiguang.uishared.resources.label_teacher
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_bind
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_pending
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_retry
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_total
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_updated_format
import com.wild0408.nanxinshiguang.uishared.resources.title_labor_score
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LaborDashboardCard(
    state: LaborScoreState,
    onOpenDetails: () -> Unit,
    onRefresh: () -> Unit,
    onBind: () -> Unit,
) {
    val score: LaborScore? = state.score
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.975f, onClick = onOpenDetails),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    NexioText(
                        text = stringResource(Res.string.title_labor_score),
                        style = NexioTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                    )
                    NexioText(
                        text = score?.let { laborScoreSource(it) } ?: laborScoreEmptyTitle(state),
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                NexioIcon(
                    imageVector = NexioIcons.ChevronForward,
                    contentDescription = null,
                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (score != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        NexioText(
                            text = stringResource(Res.string.labor_score_total),
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = score.officialTotalDisplay,
                            style = TextStyle(
                                fontSize = 32.sp,
                                lineHeight = 36.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.primary,
                        )
                    }
                    NexioText(
                        text = if (!score.hasOfficialData) stringResource(Res.string.labor_score_pending)
                        else stringResource(Res.string.labor_score_updated_format, score.updatedAtText()),
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                val fields = laborOverviewFields(score)
                if (fields.isNotEmpty()) {
                    InlineMetricStrip(
                        items = fields.take(3).map { (k, v) ->
                            Triple(k, v.orEmpty(), NexioTheme.colorScheme.onSurface)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ContinuousRoundedRectangle(12.dp))
                            .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                    )
                }
            } else {
                NexioText(
                    text = laborScoreEmptyMessage(state),
                    style = NexioTheme.textStyles.body2,
                    color = if (state.error == null) NexioTheme.colorScheme.onSurfaceVariantSummary
                    else NexioTheme.colorScheme.error,
                )
                when (state.status) {
                    LaborScoreStatus.NotLoggedIn -> {
                        NexioTextButton(
                            text = stringResource(Res.string.labor_score_bind),
                            onClick = onBind,
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    LaborScoreStatus.Empty, LaborScoreStatus.Error -> {
                        NexioTextButton(
                            text = stringResource(Res.string.labor_score_retry),
                            onClick = onRefresh,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> Unit
                }
            }

            if (state.error != null && score != null) {
                NexioText(
                    text = state.error.orEmpty(),
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
internal fun GradeDetailRecordCard(record: GradeRecord) {
    val accent = scoreAccentColor(record)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    NexioText(
                        text = record.courseName,
                        style = NexioTheme.textStyles.body1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    val meta = buildList {
                        add(record.semester)
                        if (record.credits.isNotBlank()) add("${stringResource(Res.string.label_credits)} ${record.credits}")
                        record.examType?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }.joinToString(" · ")
                    NexioText(
                        text = meta,
                        style = NexioTheme.textStyles.footnote1.copy(
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(9.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        NexioText(
                            text = record.score.ifBlank { "--" },
                            style = TextStyle(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = accent,
                        )
                    }
                    if (record.gradePoint.isNotBlank()) {
                        NexioText(
                            text = "${stringResource(Res.string.label_grade_point)} ${record.gradePoint}",
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }
            val extra = buildList {
                record.teacher?.takeIf { it.isNotBlank() }?.let { add("${stringResource(Res.string.label_teacher)}：$it") }
                record.scoreComposition?.takeIf { it.isNotBlank() }?.let { add("${stringResource(Res.string.label_score_composition)}：$it") }
            }.joinToString("  ")
            if (extra.isNotBlank()) {
                NexioText(
                    text = extra,
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
internal fun scoreAccentColor(record: GradeRecord): Color {
    if (!record.isPassed()) return NexioTheme.colorScheme.error
    val numeric = record.score.toDoubleOrNull()
    return when {
        numeric != null && numeric >= 90.0 -> GradeExcellentGreen
        record.score.contains("优") -> GradeExcellentGreen
        else -> NexioTheme.colorScheme.primary
    }
}

@Composable
internal fun InlineMetricStrip(
    items: List<Triple<String, String, Color>>,
    modifier: Modifier = Modifier,
) {
    val dividerColor = NexioTheme.colorScheme.outline.copy(alpha = 0.16f)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { idx, (label, value, color) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = value.ifBlank { "--" },
                    style = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = color,
                    maxLines = 1,
                )
                NexioText(
                    text = label,
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
            if (idx < items.lastIndex) {
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(26.dp)
                        .background(dividerColor),
                )
            }
        }
    }
}
