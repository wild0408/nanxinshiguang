package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun ComboScheduleEditScreen(
    comboId: String?,
    copyFromId: String?,
    onBack: () -> Unit,
    viewModel: ComboScheduleEditViewModel = koinViewModel(parameters = { parametersOf(comboId, copyFromId) }),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onBack()
    }

    LaunchedEffect(uiState.errorMsg) {
        uiState.errorMsg?.let {
            ToastManager.show(it)
            viewModel.clearError()
        }
    }

    val baseOptions = remember(uiState.availablePublicTables) {
        uiState.availablePublicTables.map { ComboBaseTableOption(id = it.id, name = it.name) }
    }
    val rules = remember(uiState.rules) {
        uiState.rules.map { ComboRuleEntry(id = it.id, targetTimeTableId = it.targetTimeTableId) }
    }

    ComboScheduleEditContent(
        isNew = comboId == null,
        name = uiState.name,
        baseTimeTableId = uiState.baseTimeTableId.orEmpty(),
        availablePublicTables = baseOptions,
        rules = rules,
        onNameChange = viewModel::onNameChange,
        onBaseTableChange = viewModel::onBaseTableChange,
        onAddRule = viewModel::addRule,
        onRemoveRule = viewModel::removeRule,
        onSave = viewModel::save,
        onBack = onBack,
    )
}
