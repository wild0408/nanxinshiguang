package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PocketUniScreen(
    onBack: () -> Unit,
    viewModel: PocketUniViewModel = koinViewModel(),
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val creditSummary by viewModel.creditSummary.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val actions = remember(viewModel) {
        PocketUniActions(
            onSelectLoginMode = viewModel::selectLoginMode,
            onUpdateUsername = viewModel::updateUsername,
            onUpdatePassword = viewModel::updatePassword,
            onUpdateRememberPassword = viewModel::updateRememberPassword,
            onSubmitPasswordLogin = viewModel::submitPasswordLogin,
            onUpdateSmsCode = viewModel::updateSmsCode,
            onSendSmsCode = viewModel::sendSmsVerificationCode,
            onSubmitSmsVerification = viewModel::submitSmsVerification,
            onCancelSmsChallenge = viewModel::cancelSmsChallenge,
            onStartQrLogin = viewModel::startQrLogin,
            onStopQrPolling = viewModel::stopQrPolling,
            onRefreshCurrentTab = viewModel::refreshCurrentTab,
            onLogout = viewModel::logout,
            onSelectTab = viewModel::selectTab,
            onSelectCreditSubTab = viewModel::selectCreditSubTab,
            onSelectCreditCategory = viewModel::selectCreditCategory,
            onLoadCreditDetails = viewModel::loadCreditDetails,
            onUpdateActivityQuery = viewModel::updateActivityQuery,
            onSelectActivitySort = viewModel::selectActivitySort,
            onLoadActivities = viewModel::loadActivities,
            onSelectMyActivityType = viewModel::selectMyActivityType,
            onLoadMyActivities = viewModel::loadMyActivities,
            onOpenActivityDetail = viewModel::openActivityDetail,
            onDismissActivityDetail = viewModel::dismissActivityDetail,
            onJoinCurrentActivity = viewModel::joinCurrentActivity,
            onCancelDirectCurrentActivity = viewModel::cancelDirectCurrentActivity,
            onCancelApplyCurrentActivity = viewModel::cancelApplyCurrentActivity,
        )
    }

    PocketUniContent(
        authState = authState,
        profile = profile,
        creditSummary = creditSummary,
        uiState = uiState,
        actions = actions,
        onBack = onBack,
    )
}
