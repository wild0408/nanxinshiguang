package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val testStatus = when (val res = uiState.testResult) {
        TestResult.Idle -> BackupTestStatus.Idle
        TestResult.Success -> BackupTestStatus.Success
        is TestResult.Error -> BackupTestStatus.Error(res.message)
    }

    BackupContent(
        uiState = BackupContentUiState(
            baseUrl = uiState.baseUrl,
            username = uiState.username,
            rootPath = uiState.rootPath,
            hasSavedPassword = uiState.hasSavedPassword,
            isTesting = uiState.isTesting,
            isBusy = uiState.isBusy,
            testStatus = testStatus,
        ),
        actions = remember(viewModel) {
            BackupContentActions(
                onTestConnection = viewModel::testWebDavConnection,
                onDisconnect = viewModel::disconnectWebDav,
                onBackupToWebDav = viewModel::backupToWebDav,
                onRestoreFromWebDav = viewModel::restoreFromWebDav,
            )
        },
        onBack = onBack,
    )
}
