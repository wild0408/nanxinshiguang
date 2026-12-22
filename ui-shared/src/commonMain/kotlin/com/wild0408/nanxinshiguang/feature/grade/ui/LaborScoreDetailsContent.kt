package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.grade.data.LaborOfficialResult
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreState
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreStatus
import com.wild0408.nanxinshiguang.feature.grade.data.updatedAtText
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_bind
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_confirmed
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_filed
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_filed_date
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_live
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_live_source
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_official
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_official_empty
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_official_source
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_pending
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_refresh
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_retry
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_total
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_updated_date
import com.wild0408.nanxinshiguang.uishared.resources.labor_score_updated_format
import com.wild0408.nanxinshiguang.uishared.resources.title_labor_score
import org.jetbrains.compose.resources.stringResource

private val LaborPositiveGreen = Color(0xFF2E9E5B)

@Composable
fun LaborScoreDetailsContent(
    state: LaborScoreState,
    onRefresh: () -> Unit,
    onBind: () -> Unit,
    onBack: () -> Unit,
) {
    val score = state.score

    DocumentPageScaffold(
        title = stringResource(Res.string.title_labor_score),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = onRefresh,
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(Res.string.labor_score_refresh),
                enabled = !state.loading,
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        NexioPullRefreshBox(
            isRefreshing = state.loading,
            onRefresh = onRefresh,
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
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (score == null && state.loading) {
                    item(key = "loading_skeleton") {
                        NexioSkeletonListCard(rows = 4)
                    }
                } else if (score == null) {
                    item(key = "empty") {
                        LaborEmptyCard(state = state, onBind = onBind, onRetry = onRefresh)
                    }
                } else {
                    item(key = "summary") {
                        LaborSummaryCard(score)
                    }
                    if (state.error != null) {
                        item(key = "error") {
                            LaborErrorCard(state = state, onBind = onBind, onRetry = onRefresh)
                        }
                    }
                    item(key = "official") {
                        if (score.hasOfficialData) {
                            LaborOfficialSection(requireNotNull(score.official))
                        } else {
                            LaborSectionCard(
                                title = stringResource(Res.string.labor_score_official),
                                subtitle = stringResource(Res.string.labor_score_official_source),
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.labor_score_official_empty),
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                    if (score.hasLiveData) {
                        item(key = "live") {
                            LaborSectionCard(
                                title = stringResource(Res.string.labor_score_live),
                                subtitle = stringResource(Res.string.labor_score_live_source),
                            ) {
                                LaborValueGrid(laborLiveFields(score))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LaborSummaryCard(score: LaborScore) {
    val primary = NexioTheme.colorScheme.primary
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NexioText(
                text = stringResource(Res.string.labor_score_total),
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = score.officialTotalDisplay,
                style = TextStyle(
                    fontSize = 40.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = primary,
            )
            if (!score.hasOfficialData) {
                NexioText(
                    text = stringResource(Res.string.labor_score_pending),
                    style = NexioTheme.textStyles.body2,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            NexioText(
                text = stringResource(Res.string.labor_score_updated_format, score.updatedAtText()),
                style = NexioTheme.textStyles.footnote1.copy(
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun LaborOfficialSection(result: LaborOfficialResult) {
    LaborSectionCard(
        title = stringResource(Res.string.labor_score_official),
        subtitle = stringResource(Res.string.labor_score_official_source),
    ) {
        LaborValueGrid(laborOfficialFields(result))
        LaborStatusRow(
            label = stringResource(Res.string.labor_score_confirmed),
            value = laborConfirmationText(result.confirmed),
            positive = result.isConfirmed,
        )
        LaborStatusRow(
            label = stringResource(Res.string.labor_score_filed),
            value = laborFiledText(result.filed),
            positive = result.isFiled,
        )
        if (result.updatedAt.isNotBlank()) {
            LaborDetailRow(stringResource(Res.string.labor_score_updated_date), result.updatedAt)
        }
        if (result.filedAt.isNotBlank()) {
            LaborDetailRow(stringResource(Res.string.labor_score_filed_date), result.filedAt)
        }
    }
}

@Composable
private fun LaborSectionCard(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.title3,
                    fontWeight = FontWeight.SemiBold,
                )
                NexioText(
                    text = subtitle,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            content()
        }
    }
}

@Composable
private fun LaborValueGrid(values: List<Pair<String, String?>>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        values.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { (label, value) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(ContinuousRoundedRectangle(12.dp))
                            .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                            .semantics(mergeDescendants = true) {}
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        NexioText(
                            text = label,
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = value?.ifBlank { "--" } ?: "--",
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LaborStatusRow(label: String, value: String, positive: Boolean) {
    val chipColor = if (positive) LaborPositiveGreen else NexioTheme.colorScheme.onSurfaceVariantSummary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        Box(
            modifier = Modifier
                .clip(ContinuousRoundedRectangle(9.dp))
                .background(
                    if (positive) LaborPositiveGreen.copy(alpha = 0.14f)
                    else NexioTheme.colorScheme.surfaceContainerHigh,
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            NexioText(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = chipColor,
            )
        }
    }
}

@Composable
private fun LaborDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.body2.copy(
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LaborEmptyCard(
    state: LaborScoreState,
    onBind: () -> Unit,
    onRetry: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = laborScoreEmptyTitle(state),
                style = NexioTheme.textStyles.title4,
                fontWeight = FontWeight.SemiBold,
            )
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
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun LaborErrorCard(
    state: LaborScoreState,
    onBind: () -> Unit,
    onRetry: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = state.error.orEmpty(),
                style = NexioTheme.textStyles.body2,
                color = NexioTheme.colorScheme.error,
            )
            if (state.status == LaborScoreStatus.NotLoggedIn) {
                NexioTextButton(
                    text = stringResource(Res.string.labor_score_bind),
                    onClick = onBind,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                NexioTextButton(
                    text = stringResource(Res.string.labor_score_retry),
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
