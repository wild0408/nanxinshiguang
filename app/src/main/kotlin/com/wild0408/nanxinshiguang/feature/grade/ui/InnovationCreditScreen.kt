package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun InnovationCreditScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: InnovationCreditViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()

    InnovationCreditContent(
        state = state,
        isTunnelConnecting = vpnState is CampusVpnGateway.State.Connecting,
        onRefresh = viewModel::refresh,
        onOpenPortalAccount = { onNavigate(Destination.PortalAccount) },
        onBack = onBack,
    )
}
