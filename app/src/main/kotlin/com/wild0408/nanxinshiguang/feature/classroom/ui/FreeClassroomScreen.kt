package com.wild0408.nanxinshiguang.feature.classroom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun FreeClassroomScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: FreeClassroomViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FreeClassroomContent(
        state = state,
        onSelectDate = viewModel::selectDate,
        onSelectBuilding = viewModel::selectBuilding,
        onTogglePeriodGroup = viewModel::togglePeriodGroup,
        onSelectFloor = viewModel::selectFloor,
        onRefresh = viewModel::refresh,
        onOpenPortalAccount = { onNavigate(Destination.PortalAccount) },
        onBack = onBack,
    )
}
