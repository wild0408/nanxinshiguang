package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ThemeSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.appSettings

    ThemeSettingsContent(
        uiState = ThemeSettingsUiState(
            themeMode = settings.themeMode.toShared(),
            materialLevel = settings.materialLevel,
            trueProgressiveBlur = settings.trueProgressiveBlur,
            predictiveBackEnabled = settings.predictiveBackEnabled,
            hapticFeedbackEnabled = settings.hapticFeedbackEnabled,
        ),
        actions = remember(viewModel) {
            ThemeSettingsActions(
                onThemeModeChanged = { viewModel.onThemeModeChanged(it.toAppThemeMode()) },
                onMaterialLevelChanged = viewModel::onMaterialLevelChanged,
                onTrueProgressiveBlurChanged = viewModel::onTrueProgressiveBlurChanged,
                onPredictiveBackEnabledChanged = viewModel::onPredictiveBackEnabledChanged,
                onHapticFeedbackEnabledChanged = viewModel::onHapticFeedbackEnabledChanged,
            )
        },
        onBack = onBack,
    )
}
