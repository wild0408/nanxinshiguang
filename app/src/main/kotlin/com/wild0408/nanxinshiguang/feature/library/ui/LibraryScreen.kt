package com.wild0408.nanxinshiguang.feature.library.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun LibraryScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    LibraryContent(
        uiState = uiState,
        isTunnelConnecting = vpnState is CampusVpnGateway.State.Connecting,
        onSelectTab = viewModel::selectTab,
        onUpdateQuery = viewModel::updateQuery,
        onSelectField = viewModel::selectField,
        onSubmitSearch = viewModel::submitSearch,
        onLoadMoreSearch = viewModel::loadMoreSearch,
        onRefreshLoans = viewModel::refreshLoans,
        onLoadMoreLoans = viewModel::loadMoreLoans,
        onOpenBookDetail = viewModel::openBookDetail,
        onDismissBookDetail = viewModel::dismissBookDetail,
        onOpenPortalBind = { onNavigate(Destination.PortalBind) },
        onBack = onBack,
    )
}
