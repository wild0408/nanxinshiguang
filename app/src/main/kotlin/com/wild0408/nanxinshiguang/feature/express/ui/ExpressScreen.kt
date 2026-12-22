package com.wild0408.nanxinshiguang.feature.express.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.platform.oem.OemSettingsNavigator
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.service.ExpressNotificationListenerService
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ExpressScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: ExpressViewModel = koinViewModel(),
) {
    val expressState by viewModel.expressState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var notifListenerEnabled by remember {
        mutableStateOf(ExpressNotificationListenerService.isEnabled(context))
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionRequestedOnce = true
        viewModel.onPermissionResult(granted)
    }

    LifecycleResumeEffect(Unit) {
        notifListenerEnabled = ExpressNotificationListenerService.isEnabled(context)
        viewModel.onScreenResumed()
        onPauseOrDispose {}
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        viewModel.consumeFeedback()
        ToastManager.show(message)
    }

    val requestSmsSyncOrPermission: () -> Unit = {
        if (uiState.hasSmsPermission) {
            viewModel.syncFromSms(userInitiated = true)
        } else {
            val activity = context.findActivity()
            val permanentlyDenied = permissionRequestedOnce &&
                activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.READ_SMS,
                )
            if (permanentlyDenied) {
                OemSettingsNavigator.openOemAppPermissionSettings(context)
            } else {
                smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
            }
        }
    }

    val oemBanner = uiState.oemSmsHint?.let { hint ->
        ExpressOemSmsBannerModel(
            title = stringResource(hint.titleRes),
            body = stringResource(hint.bodyRes),
            actionLabel = stringResource(hint.actionLabelRes),
            opensOemPermissionSettings = hint.opensOemPermissionSettings,
            isWarning = hint.isWarning,
        )
    }

    val contentState = ExpressContentUiState(
        hasSmsPermission = uiState.hasSmsPermission,
        permissionRequestedOnce = permissionRequestedOnce,
        notifListenerEnabled = notifListenerEnabled,
        isSyncing = uiState.isSyncing,
        selectedTab = uiState.selectedTab,
        selectedStation = uiState.selectedStation,
        oemSmsBanner = oemBanner,
        errorMessage = uiState.errorMessage,
    )

    val actions = remember(viewModel, onBack, onNavigate, context, requestSmsSyncOrPermission) {
        ExpressActions(
            onBack = onBack,
            onRequestSmsSyncOrPermission = requestSmsSyncOrPermission,
            onOpenPermissionSettings = { OemSettingsNavigator.openOemAppPermissionSettings(context) },
            onOpenNotifListenerSettings = { ExpressNotificationListenerService.openSettings(context) },
            onDismissOemHint = viewModel::dismissOemHint,
            onSelectTab = viewModel::selectTab,
            onSelectStation = viewModel::selectStation,
            onChangeScanDays = viewModel::changeScanDays,
            onImportSmsText = viewModel::importFromSmsText,
            onAddManualParcel = viewModel::addManualParcel,
            onUpdateParcel = viewModel::updateParcel,
            onTogglePickedUp = viewModel::togglePickedUp,
            onMarkStationPickedUp = viewModel::markStationPickedUp,
            onDeleteParcel = viewModel::deleteParcel,
            onClearPickedUp = viewModel::clearPickedUp,
            onOpenCampusMap = { query -> onNavigate(Destination.CampusMap(initialQuery = query)) },
        )
    }

    ExpressContent(
        expressState = expressState,
        uiState = contentState,
        actions = actions,
    )
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
