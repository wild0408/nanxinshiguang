package com.wild0408.nanxinshiguang.feature.servicehub.ui

import com.wild0408.nanxinshiguang.core.ui.components.PlatformBackHandler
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
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.motion.TransitionLayerSnapshot
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.LocalTabReselectFlow
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinViewModel
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalAccountViewModel
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowBriefInput
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceNowBriefEngine
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ServiceScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    onNavigateWithMorph: ((Destination, String, Rect, TransitionLayerSnapshot?) -> Unit)? = null,
    isTabActive: Boolean = true,
    portalViewModel: PortalAccountViewModel = koinViewModel(),
    bulletinViewModel: BulletinViewModel = koinViewModel(),
    overviewViewModel: ServiceOverviewViewModel = koinViewModel(),
) {
    val portalState by portalViewModel.state.collectAsStateWithLifecycle()
    val bulletinPreview by bulletinViewModel.previewState.collectAsStateWithLifecycle()
    val overviewState by overviewViewModel.uiState.collectAsStateWithLifecycle()

    var isEditMode by remember { mutableStateOf(false) }
    var reselectCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        overviewViewModel.loadLocalCaches()
    }

    val tabReselectFlow = LocalTabReselectFlow.current
    LaunchedEffect(tabReselectFlow) {
        tabReselectFlow.collect { tab ->
            if (tab == Destination.Service) {
                reselectCounter += 1
            }
        }
    }

    PlatformBackHandler(enabled = isEditMode) {
        isEditMode = false
    }

    val now = rememberCampusTime()
    val upcomingExams = remember(overviewState.examState.snapshot, now.date) {
        upcoming(overviewState.examState.snapshot, now.date)
    }

    val pendingExpress = remember(overviewState.expressState.parcels) {
        overviewState.expressState.pendingParcels
    }

    val nowMinute = now.hour * 60 + now.minute
    val nowBrief = remember(
        nowMinute,
        overviewState.todayCourses,
        overviewState.tomorrowCourses,
        overviewState.weatherState.snapshot,
        pendingExpress,
        overviewState.sevenMaAuthState,
        overviewState.sevenMaOverviewState,
        overviewState.electricityConfig,
    ) {
        val sevenMaLoggedIn = overviewState.sevenMaAuthState is SevenMaAuthState.LoggedIn
        val sevenMaAuth = overviewState.sevenMaOverviewState.authority
        ServiceNowBriefEngine.compute(
            NowBriefInput(
                nowMinuteOfDay = nowMinute,
                todayCourses = overviewState.todayCourses,
                tomorrowCourses = overviewState.tomorrowCourses,
                weather = overviewState.weatherState.snapshot,
                pendingParcels = pendingExpress,
                sevenMaRiding = sevenMaLoggedIn && sevenMaAuth?.isRiding == true,
                sevenMaRidingCar = sevenMaAuth?.order?.carNumber,
                sevenMaUnpaidAmount = if (sevenMaLoggedIn && sevenMaAuth?.hasUnpaidOrder == true) {
                    sevenMaAuth.order?.orderAmount
                } else {
                    null
                },
                electricityBalance = overviewState.electricityConfig?.cachedBalance,
            ),
        )
    }

    val portalBound = portalState is PortalBindingState.Bound
    val elecCfg = overviewState.electricityConfig
    val elecRoomLabel = remember(elecCfg) {
        elecCfg?.let {
            listOf(it.building.name, it.room.name).filter(String::isNotBlank).joinToString(" ")
        }?.takeIf { it.isNotBlank() }
    }
    val renderData = ServiceBentoRenderData(
        portalBound = portalBound,
        cardSummary = overviewState.cardSummary,
        electricityConfigured = elecCfg != null,
        electricityBalance = elecCfg?.cachedBalance,
        electricityRoomLabel = elecRoomLabel,
        academicSummary = overviewState.academicSummary,
        upcomingExams = upcomingExams,
        puAuthState = overviewState.puAuthState,
        puCreditSummary = overviewState.puCreditSummary,
        sevenMaAuthState = overviewState.sevenMaAuthState,
        sevenMaOverviewState = overviewState.sevenMaOverviewState,
        pendingExpressParcels = pendingExpress,
        weatherState = overviewState.weatherState,
        nowBrief = nowBrief,
        bulletinItems = bulletinPreview.items,
        bulletinReadIds = bulletinPreview.readIds,
        bulletinLoading = bulletinPreview.isLoading,
        bulletinError = bulletinPreview.errorMessage,
        bulletinHasSubscription = bulletinPreview.hasSubscription,
    )
    val actions = remember(onNavigate, onNavigateWithMorph, overviewViewModel, bulletinViewModel) {
        ServiceHubActions(
            onNavigate = { target -> onNavigate(target.toDestination()) },
            onNavigateWithMorph = onNavigateWithMorph?.let { morphNav ->
                { target, sourceId, rect, snapshot -> morphNav(target.toDestination(), sourceId, rect, snapshot) }
            },
            onBulletinItemClick = { bulletin ->
                bulletinViewModel.markRead(bulletin.id)
                onNavigate(
                    Destination.BulletinDetail(
                        id = bulletin.id,
                        title = bulletin.title,
                        url = bulletin.url,
                        publisher = bulletin.publisher,
                        publishDate = bulletin.publishDate,
                        categoryLabel = bulletin.categoryLabel,
                    ),
                )
            },
            onBulletinRetry = bulletinViewModel::refreshPreview,
            onMarkExpressPickedUp = overviewViewModel::markExpressParcelPickedUp,
            onRefreshWeather = overviewViewModel::refreshWeather,
            onRefreshAll = {
                overviewViewModel.loadLocalCaches()
                overviewViewModel.refreshWeather()
                bulletinViewModel.refreshPreview()
            },
            onEnsureWeatherRadarLoaded = overviewViewModel::ensureWeatherRadarLoaded,
            onFetchRadarTileBytes = overviewViewModel::fetchRadarTileBytes,
            onConsumeLastAddedCardEvent = overviewViewModel::consumeLastAddedCardEvent,
            onSaveLayoutOrder = overviewViewModel::saveLayoutOrder,
            onResizeLayoutItem = overviewViewModel::resizeLayoutItem,
            onRemoveLayoutItem = overviewViewModel::removeLayoutItem,
            onAddFunctionalCard = overviewViewModel::addFunctionalCard,
            onAddSectionHeader = overviewViewModel::addSectionHeader,
            onRenameSectionHeader = overviewViewModel::renameSectionHeader,
            onApplyLayoutPreset = overviewViewModel::applyLayoutPreset,
            onExportLayoutShareCode = overviewViewModel::exportLayoutShareCode,
            onImportLayoutShareCode = overviewViewModel::importLayoutShareCode,
            onResetLayoutToDefault = overviewViewModel::resetLayoutToDefault,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ServiceContent(
            layoutItems = overviewState.layoutItems,
            renderData = renderData,
            lastAddedCardEvent = overviewState.lastAddedCardEvent,
            contentBackdrop = contentBackdrop,
            isEditMode = isEditMode,
            onEditModeChange = { isEditMode = it },
            actions = actions,
            isTabActive = isTabActive,
            reselectCounter = reselectCounter,
            isRefreshing = bulletinPreview.isLoading || overviewState.weatherState.isRefreshing,
        )
    }
}

private fun ServiceHubTarget.toDestination(): Destination = when (this) {
    ServiceHubTarget.CampusCard -> Destination.CampusCard
    ServiceHubTarget.ElectricityCenter -> Destination.ElectricityCenter
    ServiceHubTarget.GradeCenter -> Destination.GradeCenter
    ServiceHubTarget.ExamSchedule -> Destination.ExamSchedule
    ServiceHubTarget.FreeClassroom -> Destination.FreeClassroom
    ServiceHubTarget.PocketUni -> Destination.PocketUni
    is ServiceHubTarget.SevenMa -> Destination.SevenMa(autoOpenScan = autoOpenScan)
    ServiceHubTarget.ExpressDelivery -> Destination.ExpressDelivery
    is ServiceHubTarget.CampusMap -> Destination.CampusMap(initialQuery = initialQuery)
    ServiceHubTarget.BusMap -> Destination.BusMap
    ServiceHubTarget.CampusBooking -> Destination.CampusBooking
    ServiceHubTarget.Library -> Destination.Library
    ServiceHubTarget.TodaySchedule -> Destination.TodaySchedule
    ServiceHubTarget.ServiceHome -> Destination.Service
    is ServiceHubTarget.Bulletin -> Destination.Bulletin(initialSubscribedTab = initialSubscribedTab)
}
