package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CampusBookingScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CampusBookingViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isViewingVenueDetail =
        uiState.activeTab == CampusBookingTab.VENUES && uiState.selectedVenue != null

    BackHandler(enabled = isViewingVenueDetail) {
        viewModel.closeVenue()
    }

    val actions = remember(viewModel) {
        CampusBookingActions(
            onSyncBindingState = viewModel::syncBindingState,
            onCloseVenue = viewModel::closeVenue,
            onRefreshCurrentView = viewModel::refreshCurrentView,
            onSelectTab = viewModel::selectTab,
            onSelectDate = viewModel::selectDate,
            onSelectViewMode = viewModel::selectViewMode,
            onSelectPeriod = viewModel::selectPeriod,
            onToggleShowUnavailableSlots = viewModel::toggleShowUnavailableSlots,
            onOpenRulesSheet = viewModel::openRulesSheet,
            onDismissRulesSheet = viewModel::dismissRulesSheet,
            onOpenConfirmSheet = viewModel::openConfirmSheet,
            onDismissConfirmSheet = viewModel::dismissConfirmSheet,
            onSubmitBooking = viewModel::submitBooking,
            onOpenVenue = viewModel::openVenue,
            onOpenMineDetail = viewModel::openMineDetail,
            onDismissMineDetail = viewModel::dismissMineDetail,
            onRequestCancelBooking = viewModel::requestCancelBooking,
            onToggleSecondaryCampus = viewModel::toggleSecondaryCampus,
            onSelectMyBookingFilter = viewModel::selectMyBookingFilter,
            onReloadMyBookings = { viewModel.loadMyBookings() },
        )
    }

    CampusBookingContent(
        uiState = uiState,
        actions = actions,
        onOpenPortalBind = { onNavigate(Destination.PortalBind) },
        onBack = onBack,
    )
}
