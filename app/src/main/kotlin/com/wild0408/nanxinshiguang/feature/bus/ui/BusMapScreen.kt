package com.wild0408.nanxinshiguang.feature.bus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun BusMapScreen(
    onBack: () -> Unit,
    viewModel: BusMapViewModel = koinViewModel(),
) {
    val mapState by viewModel.uiState.collectAsStateWithLifecycle()
    val tileRevision by viewModel.tileRevision.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.startPolling()
        onPauseOrDispose { viewModel.stopPolling() }
    }

    BusMapContent(
        mapState = mapState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> viewModel.peekTileBitmap(coord)?.asImageBitmap() },
        onRequestTiles = viewModel::requestTiles,
        onRefresh = viewModel::refresh,
        onBack = onBack,
    )
}
