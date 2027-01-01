package com.wild0408.nanxinshiguang.feature.settings.ui

import com.wild0408.nanxinshiguang.feature.portal.ui.PortalScanButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.LocalTabReselectFlow
import com.wild0408.nanxinshiguang.core.network.CampusNetworkState
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.platform.AppLocaleManager
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalQrScanBottomSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalPassportCard
import com.wild0408.nanxinshiguang.feature.settings.data.AppThemeMode
import com.wild0408.nanxinshiguang.feature.settings.data.StartScreen

@Composable
fun SettingsScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    viewModel: SettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val badgeUpdate by viewModel.badgeUpdate.collectAsStateWithLifecycle()
    val portalState by viewModel.portalBindingState.collectAsStateWithLifecycle()
    val portalProfile by viewModel.portalProfile.collectAsStateWithLifecycle()
    val networkState by viewModel.networkState.collectAsStateWithLifecycle()
    val networkProbing by viewModel.networkProbing.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val settings = uiState.appSettings
    val config = uiState.courseConfig
    val portalBound = portalState is PortalBindingState.Bound
    val romInfo = remember { RomDetector.current() }
    var showQrScanSheet by remember { mutableStateOf(false) }
    var reselectCounter by remember { mutableIntStateOf(0) }

    val context = LocalContext.current
    var selectedLanguageTag by remember {
        mutableStateOf(AppLocaleManager.getLanguageTag(context))
    }

    val tabReselectFlow = LocalTabReselectFlow.current
    LaunchedEffect(tabReselectFlow) {
        tabReselectFlow.collect { tab ->
            if (tab == Destination.Settings) {
                reselectCounter += 1
            }
        }
    }

    val contentState = SettingsContentUiState(
        dailyAutoSyncSchedule = settings.dailyAutoSyncSchedule,
        lastScheduleAutoSyncDate = settings.lastScheduleAutoSyncDate,
        showWeekends = config?.showWeekends ?: false,
        showNonCurrentWeekCourses = settings.showNonCurrentWeekCourses,
        showExamsInSchedule = settings.showExamsInSchedule,
        themeMode = settings.themeMode.toShared(),
        startScreen = settings.startScreen.toShared(),
        selectedLanguageTag = selectedLanguageTag,
        showWidgetEntry = !romInfo.isContainerEnvironment,
        badgeUpdateVersion = badgeUpdate?.versionName,
    )

    val actions = remember(onNavigate, viewModel, context) {
        SettingsContentActions(
            onOpenCourseTableConversion = { onNavigate(Destination.CourseTableConversion) },
            onOpenManageCourseTables = { onNavigate(Destination.ManageCourseTables) },
            onOpenCourseManagement = { onNavigate(Destination.CourseManagementList) },
            onOpenQuickActions = { onNavigate(Destination.QuickActions) },
            onShowWeekendsChanged = viewModel::onShowWeekendsChanged,
            onShowNonCurrentWeekChanged = viewModel::onShowNonCurrentWeekChanged,
            onShowExamsInScheduleChanged = viewModel::onShowExamsInScheduleChanged,
            onDailyAutoSyncChanged = viewModel::onDailyAutoSyncChanged,
            onOpenThemeSettings = { onNavigate(Destination.ThemeSettings) },
            onOpenStyleSettings = { onNavigate(Destination.StyleSettings) },
            onStartScreenChanged = { viewModel.onStartScreenChanged(it.toAppStartScreen()) },
            onLanguageTagChanged = { tag ->
                selectedLanguageTag = tag
                AppLocaleManager.setLanguageTag(context, tag)
            },
            onOpenNotificationSettings = { onNavigate(Destination.NotificationSettings) },
            onOpenWidgetGallery = { onNavigate(Destination.WidgetGallery) },
            onOpenBackupAndRestore = { onNavigate(Destination.BackupAndRestore) },
            onOpenMoreOptions = { onNavigate(Destination.MoreOptions) },
            onOpenSemesterReport = { onNavigate(Destination.SemesterReport) },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsContent(
            uiState = contentState,
            contentBackdrop = contentBackdrop,
            actions = actions,
            reselectCounter = reselectCounter,
            extraBackdropKey = listOf(portalState, portalProfile, networkState, networkProbing, vpnState),
            endAction = if (portalBound) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    PortalScanButton(backdropAlpha, shadowAlpha, backdrop, { showQrScanSheet = true })
                }
            } else {
                null
            },
            headerCard = {
                val showNetworkPill = portalBound && (
                    networkProbing ||
                        networkState != CampusNetworkState.Unknown ||
                        vpnState !is CampusVpnGateway.State.Disconnected
                    )
                val isOnCampus = networkState == CampusNetworkState.OnCampus
                val verified = (vpnState as? CampusVpnGateway.State.Ready)?.reachedTarget == true
                val pillText = if (showNetworkPill) {
                    when {
                        vpnState is CampusVpnGateway.State.Connecting -> stringResource(R.string.service_net_vpn_connecting)
                        vpnState is CampusVpnGateway.State.Ready && !isOnCampus -> stringResource(if (verified) R.string.service_net_vpn_ready else R.string.service_net_vpn_established)
                        networkProbing && networkState == CampusNetworkState.Unknown -> stringResource(R.string.service_net_probing)
                        isOnCampus -> stringResource(R.string.service_net_on_campus)
                        else -> stringResource(R.string.service_net_off_campus)
                    }
                } else {
                    null
                }
                val passportGreen = Color(0xFF2E9E5B)
                val pillColor = when {
                    vpnState is CampusVpnGateway.State.Connecting -> NexioTheme.colorScheme.primary
                    verified && !isOnCampus -> passportGreen
                    networkProbing && networkState == CampusNetworkState.Unknown ->
                        NexioTheme.colorScheme.onSurfaceVariantSummary
                    isOnCampus -> passportGreen
                    else -> NexioTheme.colorScheme.primary
                }
                SharedPortalPassportCard(
                    portalState = portalState,
                    profile = portalProfile,
                    statusPillText = pillText,
                    statusPillColor = pillColor,
                    onStatusPillClick = { viewModel.refreshNetworkProbe(force = true) },
                    onClick = {
                        onNavigate(
                            if (portalBound) Destination.PortalAccount else Destination.PortalBind,
                        )
                    },
                )
            },
        )

        PortalQrScanBottomSheet(
            show = showQrScanSheet,
            onDismiss = { showQrScanSheet = false },
        )
    }
}

internal fun AppThemeMode.toShared(): SharedThemeMode = when (this) {
    AppThemeMode.FOLLOW_SYSTEM -> SharedThemeMode.FOLLOW_SYSTEM
    AppThemeMode.LIGHT -> SharedThemeMode.LIGHT
    AppThemeMode.DARK -> SharedThemeMode.DARK
}

internal fun SharedThemeMode.toAppThemeMode(): AppThemeMode = when (this) {
    SharedThemeMode.FOLLOW_SYSTEM -> AppThemeMode.FOLLOW_SYSTEM
    SharedThemeMode.LIGHT -> AppThemeMode.LIGHT
    SharedThemeMode.DARK -> AppThemeMode.DARK
}

internal fun StartScreen.toShared(): SharedStartScreen = when (this) {
    StartScreen.COURSE_SCHEDULE -> SharedStartScreen.COURSE_SCHEDULE
    StartScreen.TODAY_SCHEDULE -> SharedStartScreen.TODAY_SCHEDULE
}

internal fun SharedStartScreen.toAppStartScreen(): StartScreen = when (this) {
    SharedStartScreen.COURSE_SCHEDULE -> StartScreen.COURSE_SCHEDULE
    SharedStartScreen.TODAY_SCHEDULE -> StartScreen.TODAY_SCHEDULE
}
