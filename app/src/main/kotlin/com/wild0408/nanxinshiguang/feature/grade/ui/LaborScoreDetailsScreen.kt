package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun LaborScoreDetailsScreen(
    onBack: () -> Unit,
    onBind: () -> Unit,
    viewModel: LaborScoreViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaborScoreDetailsContent(
        state = state,
        onRefresh = viewModel::refresh,
        onBind = onBind,
        onBack = onBack,
    )
}
