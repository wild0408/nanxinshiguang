package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PocketUniScreen(
    onBack: () -> Unit,
    viewModel: PocketUniViewModel = koinViewModel(),
) {
    val authState by viewModel.controller.authState.collectAsStateWithLifecycle()
    val profile by viewModel.controller.profile.collectAsStateWithLifecycle()
    val creditSummary by viewModel.controller.creditSummary.collectAsStateWithLifecycle()
    val uiState by viewModel.controller.uiState.collectAsStateWithLifecycle()

    PocketUniContent(
        authState = authState,
        profile = profile,
        creditSummary = creditSummary,
        uiState = uiState,
        actions = viewModel.controller.actions,
        onBack = onBack,
    )
}
