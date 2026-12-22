package com.wild0408.nanxinshiguang.feature.exam.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ExamScheduleScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: ExamScheduleViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ExamScheduleContent(
        state = state,
        onRefresh = viewModel::refresh,
        onOpenPortalAccount = { onNavigate(Destination.PortalAccount) },
        onBack = onBack,
    )
}
