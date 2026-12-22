package com.wild0408.nanxinshiguang.feature.electricity.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ElectricityCenterScreen(
    onBack: () -> Unit,
    viewModel: ElectricityViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ElectricityCenterContent(
        state = state,
        onBack = onBack,
        onEditConfiguration = viewModel::editConfiguration,
        onRefresh = viewModel::refresh,
        onLoginAndLoadCampuses = viewModel::loginAndLoadCampuses,
        onSelectCampus = viewModel::selectCampus,
        onSelectBuilding = viewModel::selectBuilding,
        onSelectRoom = viewModel::selectRoom,
        onSaveAndQuery = viewModel::saveAndQuery,
    )
}
