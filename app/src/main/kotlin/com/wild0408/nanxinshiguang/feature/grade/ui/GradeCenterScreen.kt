package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import org.koin.compose.viewmodel.koinViewModel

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

    GradeCenterContent(
        details = details,
        effectiveUiState = effectiveUiState,
        syncState = syncState,
        academicState = academicState,
        laborState = laborState,
        innovationState = innovationState,
        onRefreshAll = {
            academicSummaryViewModel.refresh()
            gradeSyncViewModel.refresh()
            laborScoreViewModel.refresh()
            innovationCreditViewModel.refresh()
        },
        onRefreshGrades = gradeSyncViewModel::refresh,
        onRefreshLabor = laborScoreViewModel::refresh,
        onOpenPortalAccount = { onNavigate(Destination.PortalAccount) },
        onOpenGradeDetails = { onNavigate(Destination.GradeDetails) },
        onOpenLaborDetails = { onNavigate(Destination.LaborScoreDetails) },
        onOpenInnovationDetails = { onNavigate(Destination.InnovationCreditDetails) },
        onBack = onBack,
    )
}
