package com.wild0408.nanxinshiguang.ui.service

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.LaborOfficialResult
import com.wild0408.nanxinshiguang.data.model.LaborScore
import com.wild0408.nanxinshiguang.data.model.updatedAtText
import com.wild0408.nanxinshiguang.data.repository.LaborScoreState
import com.wild0408.nanxinshiguang.data.repository.LaborScoreStatus
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.laborConfirmationText
import com.wild0408.nanxinshiguang.ui.components.laborFiledText
import com.wild0408.nanxinshiguang.ui.components.laborLiveFields
import com.wild0408.nanxinshiguang.ui.components.laborOfficialFields
import com.wild0408.nanxinshiguang.ui.components.laborScoreEmptyMessage
import com.wild0408.nanxinshiguang.ui.components.laborScoreEmptyTitle
import com.wild0408.nanxinshiguang.ui.viewmodel.service.labor.LaborScoreViewModel
import org.koin.compose.viewmodel.koinViewModel

private val LaborPositiveGreen = Color(0xFF2E9E5B)

@Composable
fun LaborScoreDetailsScreen(
    onBack: () -> Unit,
    onBind: () -> Unit,
    viewModel: LaborScoreViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val score = state.score

    DocumentPageScaffold(
        title = stringResource(R.string.title_labor_score),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = { viewModel.refresh() },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(R.string.labor_score_refresh),
                enabled = !state.loading,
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
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (score == null) {
                item(key = "empty") {
                    LaborEmptyCard(state = state, onBind = onBind, onRetry = viewModel::refresh)
                }
            } else {
                // 1. 劳动总分主卡
                item(key = "summary") {
                    LaborSummaryCard(score)
                }
                // 2. 缓存展示时的刷新错误提示
                if (state.error != null) {
                    item(key = "error") {
                        LaborErrorCard(state = state, onBind = onBind, onRetry = viewModel::refresh)
                    }
                }
                // 3. 官方认定结果区（字段网格 + 确认/归档状态徽章 + 更新/归档日期）
                item(key = "official") {
                    if (score.hasOfficialData) {
                        LaborOfficialSection(requireNotNull(score.official))
                    } else {
                        LaborSectionCard(
                            title = stringResource(R.string.labor_score_official),
                            subtitle = stringResource(R.string.labor_score_official_source),
                        ) {
                            NexioText(
                                text = stringResource(R.string.labor_score_official_empty),
                                style = NexioTheme.textStyles.body2,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
                // 4. 实时劳动积分区（与官方结果并列展示）
                if (score.hasLiveData) {
                    item(key = "live") {
                        LaborSectionCard(
                            title = stringResource(R.string.labor_score_live),
                            subtitle = stringResource(R.string.labor_score_live_source),
                        ) {
                            LaborValueGrid(laborLiveFields(score))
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
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NexioText(
                text = stringResource(R.string.labor_score_total),
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = score.officialTotalDisplay,
                fontSize = 40.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.Bold,
                color = primary,
            )
            if (!score.hasOfficialData) {
                NexioText(
                    text = stringResource(R.string.labor_score_pending),
                    style = NexioTheme.textStyles.body2,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            NexioText(
                text = stringResource(R.string.labor_score_updated_format, score.updatedAtText()),
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun LaborOfficialSection(result: LaborOfficialResult) {
    LaborSectionCard(
        title = stringResource(R.string.labor_score_official),
        subtitle = stringResource(R.string.labor_score_official_source),
    ) {
        LaborValueGrid(laborOfficialFields(result))
        LaborStatusRow(
            label = stringResource(R.string.labor_score_confirmed),
            value = laborConfirmationText(result.confirmed),
            positive = result.isConfirmed,
        )
        LaborStatusRow(
            label = stringResource(R.string.labor_score_filed),
            value = laborFiledText(result.filed),
            positive = result.isFiled,
        )
        if (result.updatedAt.isNotBlank()) {
            LaborDetailRow(stringResource(R.string.labor_score_updated_date), result.updatedAt)
        }
        if (result.filedAt.isNotBlank()) {
            LaborDetailRow(stringResource(R.string.labor_score_filed_date), result.filedAt)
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
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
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
        modifier = Modifier.fillMaxWidth(),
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
        modifier = Modifier.fillMaxWidth(),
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
            style = NexioTheme.textStyles.body2,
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
                        text = stringResource(R.string.labor_score_bind),
                        onClick = onBind,
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                LaborScoreStatus.Empty, LaborScoreStatus.Error -> {
                    NexioTextButton(
                        text = stringResource(R.string.labor_score_retry),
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
                    text = stringResource(R.string.labor_score_bind),
                    onClick = onBind,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                NexioTextButton(
                    text = stringResource(R.string.labor_score_retry),
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
