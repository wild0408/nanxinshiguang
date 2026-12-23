package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CampusBookingScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CampusBookingViewModel = koinViewModel(),
) {
    val uiState by viewModel.controller.uiState.collectAsStateWithLifecycle()
    val isViewingVenueDetail =
        uiState.activeTab == CampusBookingTab.VENUES && uiState.selectedVenue != null

    BackHandler(enabled = isViewingVenueDetail) {
        viewModel.controller.closeVenue()
    }

    CampusBookingContent(
        uiState = uiState,
        actions = viewModel.controller.actions,
        onOpenPortalBind = { onNavigate(Destination.PortalBind) },
        onBack = onBack,
    )
}
