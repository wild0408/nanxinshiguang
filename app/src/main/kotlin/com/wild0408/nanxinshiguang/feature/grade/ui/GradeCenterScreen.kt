package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.grade.data.ALL_GRADE_SEMESTERS
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.GradeSemesterSummary
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationStatusKind
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import com.wild0408.nanxinshiguang.feature.grade.data.isPassed
import com.wild0408.nanxinshiguang.feature.grade.data.latestGradeSemester
import com.wild0408.nanxinshiguang.feature.grade.data.summarizeAllGradeRecords
import com.wild0408.nanxinshiguang.feature.grade.data.summarizeGradeRecords
import com.wild0408.nanxinshiguang.feature.grade.data.updatedAtText
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditState
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditStatus
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreState
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreStatus
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import org.koin.compose.viewmodel.koinViewModel

private val GradeExcellentGreen = Color(0xFF2E9E5B)

@Composable
fun GradeCenterScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    details: Boolean = false,
    gradeSyncViewModel: GradeSyncViewModel = koinViewModel(),
    academicSummaryViewModel: AcademicSummaryViewModel = koinViewModel(),
    laborScoreViewModel: LaborScoreViewModel = koinViewModel(),
    innovationCreditViewModel: InnovationCreditViewModel = koinViewModel(),
) {
    val syncState by gradeSyncViewModel.uiState.collectAsStateWithLifecycle()
    val academicState by academicSummaryViewModel.uiState.collectAsStateWithLifecycle()
    val laborState by laborScoreViewModel.uiState.collectAsStateWithLifecycle()
    val innovationState by innovationCreditViewModel.state.collectAsStateWithLifecycle()
    val effectiveUiState by gradeSyncViewModel.gradeCenterState.collectAsStateWithLifecycle()

    var selectedSemester by remember {
        mutableStateOf(latestGradeSemester(effectiveUiState.semesters) ?: effectiveUiState.selectedSemester)
    }
    LaunchedEffect(effectiveUiState.semesters, effectiveUiState.selectedSemester) {
        if (selectedSemester == null || (selectedSemester !in effectiveUiState.semesters && selectedSemester != ALL_GRADE_SEMESTERS)) {
            selectedSemester = latestGradeSemester(effectiveUiState.semesters) ?: effectiveUiState.selectedSemester
        }
    }

    val filteredRecords = remember(effectiveUiState.records, selectedSemester) {
        val sem = selectedSemester
        if (sem == null || sem == ALL_GRADE_SEMESTERS) effectiveUiState.records
        else effectiveUiState.records.filter { it.semester == sem }
    }
    val activeSummary = remember(effectiveUiState, selectedSemester) {
        val sem = selectedSemester
        when {
            effectiveUiState.records.isEmpty() -> null
            sem == null || sem == ALL_GRADE_SEMESTERS -> summarizeAllGradeRecords(effectiveUiState.records)
            else -> effectiveUiState.semesterSummaries[sem] ?: summarizeGradeRecords(effectiveUiState.records, sem)
        }
    }

    val anyRefreshing = if (details) {
        syncState.loading
    } else {
        academicState.loading || syncState.loading || laborState.loading || innovationState.loading
    }

    DocumentPageScaffold(
        title = stringResource(if (details) R.string.title_grade_details else R.string.title_grade_center),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = {
                    if (details) {
                        gradeSyncViewModel.refresh()
                    } else {
                        academicSummaryViewModel.refresh()
                        gradeSyncViewModel.refresh()
                        laborScoreViewModel.refresh()
                        innovationCreditViewModel.refresh()
                    }
                },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(R.string.action_refresh_grades),
                enabled = !anyRefreshing,
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        NexioPullRefreshBox(
            isRefreshing = anyRefreshing,
            onRefresh = {
                if (details) {
                    gradeSyncViewModel.refresh()
                } else {
                    academicSummaryViewModel.refresh()
                    gradeSyncViewModel.refresh()
                    laborScoreViewModel.refresh()
                    innovationCreditViewModel.refresh()
                }
            },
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
                if (!details) {
                    val isInitialOverviewLoading = anyRefreshing &&
                        academicState.portalBound &&
                        academicState.summary == null &&
                        effectiveUiState.records.isEmpty() &&
                        laborState.score == null &&
                        innovationState.snapshot == null
                    if (isInitialOverviewLoading) {
                        item(key = "overview_skeleton") {
                            NexioSkeletonListCard(rows = 4)
                        }
                    } else {
                        // 1. 学业仪表盘主卡（大字号 GPA + 环形学分进度图 + 核心排名指标）
                        item(key = "academic_hero") {
                            AcademicDashboardHeroCard(
                                state = academicState,
                                onBind = { onNavigate(Destination.PortalAccount) },
                            )
                        }
                        // 2. 学期成绩概览卡（含最新学期 4 指标与最近 3 门课快速预览）
                        item(key = "grade_overview") {
                            GradeDashboardCard(
                                uiState = effectiveUiState,
                                syncState = syncState,
                                onOpenDetails = { onNavigate(Destination.GradeDetails) },
                                onRefresh = gradeSyncViewModel::refresh,
                            )
                        }
                        // 3. 劳动积分总览卡
                        item(key = "labor_overview") {
                            LaborDashboardCard(
                                state = laborState,
                                onOpenDetails = { onNavigate(Destination.LaborScoreDetails) },
                                onRefresh = laborScoreViewModel::refresh,
                                onBind = { onNavigate(Destination.PortalAccount) },
                            )
                        }
                        // 4. 双创学分总览卡
                        item(key = "innovation_overview") {
                            InnovationCreditDashboardCard(
                                state = innovationState,
                                onOpenDetails = { onNavigate(Destination.InnovationCreditDetails) },
                                onBind = { onNavigate(Destination.PortalAccount) },
                            )
                        }
                    }
                } else {
                    // 成绩明细页
                    syncState.errorMessage?.let { err ->
                        item(key = "sync_error") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                NexioText(
                                    text = err,
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.error,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }

                    if (effectiveUiState.records.isEmpty() && syncState.loading) {
                        item(key = "details_skeleton") {
                            NexioSkeletonListCard(rows = 5)
                        }
                    } else if (effectiveUiState.records.isEmpty()) {
                    item(key = "empty_grades") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioText(
                                    text = stringResource(R.string.title_grade_empty),
                                    style = NexioTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                NexioText(
                                    text = if (syncState.loading) stringResource(R.string.status_grade_loading)
                                    else syncState.errorMessage ?: stringResource(R.string.desc_grade_empty),
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = if (syncState.loading) "同步中..." else stringResource(R.string.action_refresh_grades),
                                    onClick = gradeSyncViewModel::refresh,
                                    enabled = !syncState.loading,
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                } else {
                    // 横向滑动学期胶囊栏
                    if (effectiveUiState.semesters.isNotEmpty()) {
                        item(key = "semester_pills") {
                            val chips = remember(effectiveUiState.semesters) {
                                listOf(ALL_GRADE_SEMESTERS) + effectiveUiState.semesters
                            }
                            val allLabel = stringResource(R.string.label_all_semesters)
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(chips, key = { it }) { sem ->
                                    val isSelected = selectedSemester == sem
                                    val chipShape = ContinuousRoundedRectangle(12.dp)
                                    val chipBg by animateColorAsState(
                                        targetValue = if (isSelected) NexioTheme.colorScheme.primary
                                        else NexioTheme.colorScheme.surfaceContainer,
                                        animationSpec = tween(160),
                                        label = "semChipBg",
                                    )
                                    val chipFg by animateColorAsState(
                                        targetValue = if (isSelected) NexioTheme.colorScheme.onPrimary
                                        else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        animationSpec = tween(160),
                                        label = "semChipFg",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .pressSpringClickable(pressedScale = 0.94f) { selectedSemester = sem }
                                            .clip(chipShape)
                                            .background(chipBg)
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        NexioText(
                                            text = if (sem == ALL_GRADE_SEMESTERS) allLabel else sem,
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            color = chipFg,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 当前学期汇总条
                    activeSummary?.let { summary ->
                        item(key = "semester_summary") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                InlineMetricStrip(
                                    items = listOf(
                                        Triple(stringResource(R.string.label_grade_average_score), summary.averageScore, NexioTheme.colorScheme.primary),
                                        Triple(stringResource(R.string.label_credits), summary.totalCredits, NexioTheme.colorScheme.onSurface),
                                        Triple(stringResource(R.string.label_course_count), summary.courseCount.toString(), NexioTheme.colorScheme.onSurface),
                                        Triple(stringResource(R.string.label_passed_count), summary.passedCount.toString(), GradeExcellentGreen),
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                                )
                            }
                        }
                    }

                    // 课程成绩列表
                    items(filteredRecords, key = { it.id }) { record ->
                        GradeDetailRecordCard(record)
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun InnovationCreditDashboardCard(
    state: InnovationCreditState,
    onOpenDetails: () -> Unit,
    onBind: () -> Unit,
) {
    val snapshot = state.snapshot
    val primary = NexioTheme.colorScheme.primary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(
                pressedScale = 0.985f,
                hapticOnClick = true,
                onClick = {
                    if (state.status == InnovationCreditStatus.NotLoggedIn && snapshot == null) {
                        onBind()
                    } else {
                        onOpenDetails()
                    }
                },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = "双创学分",
                    style = NexioTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = when {
                        state.loading -> "同步中..."
                        snapshot != null -> "查看明细 ›"
                        state.status == InnovationCreditStatus.NotLoggedIn -> "去绑定 ›"
                        else -> "查看 ›"
                    },
                    style = NexioTheme.textStyles.footnote1,
                    color = primary,
                    fontWeight = FontWeight.Medium,
                )
            }

            if (snapshot != null) {
                val gradeColor = when (snapshot.gradeKind) {
                    InnovationStatusKind.APPROVED -> GradeExcellentGreen
                    InnovationStatusKind.REJECTED -> NexioTheme.colorScheme.error
                    else -> primary
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NexioText(
                            text = snapshot.totalScore.ifBlank { "0" },
                            style = TextStyle(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = "学分",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (snapshot.gradeText.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(8.dp))
                                    .background(gradeColor.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                NexioText(
                                    text = snapshot.gradeText,
                                    style = NexioTheme.textStyles.footnote2,
                                    fontWeight = FontWeight.SemiBold,
                                    color = gradeColor,
                                )
                            }
                        }
                        NexioText(
                            text = "${snapshot.items.size} 项认定",
                            style = NexioTheme.textStyles.footnote1.copy(
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            } else {
                NexioText(
                    text = state.error
                        ?: if (state.status == InnovationCreditStatus.NotLoggedIn) "绑定统一门户后可查看双创学分总分与认定明细"
                        else "点击右上角刷新同步双创学分",
                    style = NexioTheme.textStyles.footnote1,
                    color = if (!state.error.isNullOrBlank()) NexioTheme.colorScheme.error else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun AcademicDashboardHeroCard(
    state: AcademicSummaryUiState,
    onBind: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = stringResource(R.string.title_academic_summary),
                    style = NexioTheme.textStyles.title3,
                    fontWeight = FontWeight.SemiBold,
                )
                val statusLabel = when {
                    state.loading -> "同步中..."
                    state.summary != null -> state.summary.updatedAtText()
                    else -> null
                }
                statusLabel?.let { label ->
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(9.dp))
                            .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        NexioText(
                            text = label,
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            when {
                state.loading && !state.portalBound -> {
                    NexioText(
                        text = stringResource(R.string.status_academic_summary_loading),
                        style = NexioTheme.textStyles.body2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                !state.portalBound -> {
                    NexioText(
                        text = stringResource(R.string.status_academic_summary_not_bound),
                        style = NexioTheme.textStyles.body2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioTextButton(
                        text = stringResource(R.string.portal_bind_action),
                        onClick = onBind,
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                state.summary == null -> {
                    NexioText(
                        text = if (state.loading) stringResource(R.string.status_academic_summary_loading)
                        else state.errorMessage ?: stringResource(R.string.status_academic_summary_no_data),
                        style = NexioTheme.textStyles.body2,
                        color = if (state.errorMessage == null) NexioTheme.colorScheme.onSurfaceVariantSummary
                        else NexioTheme.colorScheme.error,
                    )
                }

                else -> {
                    AcademicHeroMetrics(state.summary)
                    state.errorMessage?.let { err ->
                        NexioText(
                            text = err,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AcademicHeroMetrics(summary: AcademicSummary) {
    val primary = NexioTheme.colorScheme.primary
    val trackColor = NexioTheme.colorScheme.surfaceContainerHigh
    val earned = summary.earnedCredits.toFloatOrNull() ?: 0f
    val required = summary.requiredCredits.toFloatOrNull()?.takeIf { it > 0f } ?: 0f
    val targetProgress = if (required > 0f) (earned / required).coerceIn(0f, 1f) else 0f
    var ringEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ringEntered = true }
    val progress by animateFloatAsState(
        targetValue = if (ringEntered) targetProgress else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 200f),
        label = "creditRingProgress",
    )

    // 焦点行：左侧大字号 GPA + 平均绩点，右侧环形学分进度图
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NexioText(
                text = stringResource(R.string.label_gpa),
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = summary.gpa.ifBlank { "--" },
                style = TextStyle(
                    fontSize = 42.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = primary,
            )
            val subMetrics = buildList {
                if (summary.averageGradePoint.isNotBlank()) add("平均绩点 ${summary.averageGradePoint}")
                if (summary.classRank.isNotBlank()) add("班排 ${summary.classRank}")
            }.joinToString(" · ")
            if (subMetrics.isNotBlank()) {
                NexioText(
                    text = subMetrics,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        // 环形学分进度
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 7.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = primary,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                NexioText(
                    text = summary.creditProgress.ifBlank { "${(progress * 100).toInt()}%" },
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurface,
                )
            }
            NexioText(
                text = "${summary.earnedCredits}/${summary.requiredCredits} 学分",
                style = TextStyle(
                    fontSize = 10.sp,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }

    // 底部 4 项核心指标条
    InlineMetricStrip(
        items = listOf(
            Triple(stringResource(R.string.label_average_score), summary.averageScore, NexioTheme.colorScheme.onSurface),
            Triple(stringResource(R.string.label_weighted_average_score), summary.weightedAverageScore, NexioTheme.colorScheme.onSurface),
            Triple(stringResource(R.string.label_pass_rate), summary.passRateDisplay, GradeExcellentGreen),
            Triple(stringResource(R.string.label_major_rank), summary.majorRank, primary),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(14.dp))
            .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
            .padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

@Composable
private fun GradeDashboardCard(
    uiState: GradeCenterUiState,
    syncState: GradeSyncUiState,
    onOpenDetails: () -> Unit,
    onRefresh: () -> Unit,
) {
    val latestSem = latestGradeSemester(uiState.semesters) ?: uiState.selectedSemester
    val latestSummary = latestSem?.let {
        uiState.semesterSummaries[it] ?: summarizeGradeRecords(uiState.records, it)
    } ?: summarizeAllGradeRecords(uiState.records)
    val previewRecords = remember(uiState.records, latestSem) {
        val list = if (latestSem != null) uiState.records.filter { it.semester == latestSem } else uiState.records
        list.take(3)
    }
    val dividerColor = NexioTheme.colorScheme.outline.copy(alpha = 0.14f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.975f, onClick = onOpenDetails),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = stringResource(R.string.title_grade_details),
                        style = NexioTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!latestSem.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(ContinuousRoundedRectangle(8.dp))
                                .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            NexioText(
                                text = latestSem,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                color = NexioTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                NexioIcon(
                    imageVector = NexioIcons.ChevronForward,
                    contentDescription = null,
                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (uiState.records.isEmpty()) {
                NexioText(
                    text = when {
                        syncState.loading -> stringResource(R.string.status_grade_loading)
                        syncState.errorMessage != null -> syncState.errorMessage
                        else -> stringResource(R.string.status_grade_no_data)
                    },
                    style = NexioTheme.textStyles.body2,
                    color = if (syncState.errorMessage == null) NexioTheme.colorScheme.onSurfaceVariantSummary
                    else NexioTheme.colorScheme.error,
                )
                if (!syncState.loading) {
                    NexioTextButton(
                        text = stringResource(R.string.action_refresh_grades),
                        onClick = onRefresh,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                InlineMetricStrip(
                    items = listOf(
                        Triple(stringResource(R.string.label_grade_average_score), latestSummary?.averageScore ?: "--", NexioTheme.colorScheme.primary),
                        Triple(stringResource(R.string.label_credits), latestSummary?.totalCredits ?: "--", NexioTheme.colorScheme.onSurface),
                        Triple(stringResource(R.string.label_course_count), latestSummary?.courseCount?.toString() ?: "--", NexioTheme.colorScheme.onSurface),
                        Triple(stringResource(R.string.label_passed_count), latestSummary?.passedCount?.toString() ?: "--", GradeExcellentGreen),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                )

                // 最近 3 门课程成绩快速预览
                if (previewRecords.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        previewRecords.forEachIndexed { idx, rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {},
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                NexioText(
                                    text = rec.courseName,
                                    fontSize = 13.sp,
                                    color = NexioTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                NexioText(
                                    text = rec.score.ifBlank { "--" },
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = TabularNumberFontFeature,
                                    ),
                                    color = scoreAccentColor(rec),
                                )
                            }
                            if (idx < previewRecords.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.5.dp)
                                        .background(dividerColor),
                                )
                            }
                        }
                    }
                }

                NexioText(
                    text = "查看全部 ${uiState.records.size} 门课程成绩",
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun LaborDashboardCard(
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
                        text = stringResource(R.string.title_labor_score),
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
                            text = stringResource(R.string.labor_score_total),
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
                        text = if (!score.hasOfficialData) stringResource(R.string.labor_score_pending)
                        else stringResource(R.string.labor_score_updated_format, score.updatedAtText()),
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
                            text = stringResource(R.string.labor_score_bind),
                            onClick = onBind,
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    LaborScoreStatus.Empty, LaborScoreStatus.Error -> {
                        NexioTextButton(
                            text = stringResource(R.string.labor_score_retry),
                            onClick = onRefresh,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> Unit
                }
            }

            if (state.error != null && score != null) {
                NexioText(
                    text = state.error,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun GradeDetailRecordCard(record: GradeRecord) {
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
                        if (record.credits.isNotBlank()) add("${stringResource(R.string.label_credits)} ${record.credits}")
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
                            text = "${stringResource(R.string.label_grade_point)} ${record.gradePoint}",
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
                record.teacher?.takeIf { it.isNotBlank() }?.let { add("${stringResource(R.string.label_teacher)}：$it") }
                record.scoreComposition?.takeIf { it.isNotBlank() }?.let { add("${stringResource(R.string.label_score_composition)}：$it") }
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
private fun scoreAccentColor(record: GradeRecord): Color {
    if (!record.isPassed()) return NexioTheme.colorScheme.error
    val numeric = record.score.toDoubleOrNull()
    return when {
        numeric != null && numeric >= 90.0 -> GradeExcellentGreen
        record.score.contains("优") -> GradeExcellentGreen
        else -> NexioTheme.colorScheme.primary
    }
}

@Composable
private fun InlineMetricStrip(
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
