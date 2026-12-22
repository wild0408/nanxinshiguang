package com.wild0408.nanxinshiguang.feature.bus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.bus.data.BusVehicle
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

@Composable
fun BusMapScreen(
    onBack: () -> Unit,
    viewModel: BusMapViewModel = koinViewModel(),
) {
    val mapState by viewModel.uiState.collectAsStateWithLifecycle()
    val tileRevision by viewModel.tileRevision.collectAsStateWithLifecycle()
    val viewportState = rememberBusMapViewportState()
    var selectedVehicle by remember { mutableStateOf<BusVehicle?>(null) }

    LifecycleResumeEffect(viewModel) {
        viewModel.startPolling()
        onPauseOrDispose { viewModel.stopPolling() }
    }

    val mapBackdrop = rememberLayerBackdrop()
    val latestSnapshot = rememberUpdatedState(mapState.snapshot)
    val mapRecordPredicate = remember(viewportState) {
        var lastCenterX = Float.NaN
        var lastCenterY = Float.NaN
        var lastPpp = Float.NaN
        var lastRev = -1
        var lastSnap: Any? = null
        {
            val cx = viewportState.centerX
            val cy = viewportState.centerY
            val p = viewportState.ppp
            val snap = latestSnapshot.value
            val changed = cx != lastCenterX || cy != lastCenterY || p != lastPpp || tileRevision != lastRev || snap !== lastSnap
            lastCenterX = cx
            lastCenterY = cy
            lastPpp = p
            lastRev = tileRevision
            lastSnap = snap
            changed
        }
    }

    val palette = BusMapPalette(
        mapBackground = NexioTheme.colorScheme.surface,
        stationBackground = NexioTheme.colorScheme.surfaceContainerHigh,
        stationTint = NexioTheme.colorScheme.onSurfaceVariantSummary,
        vehicleOnlineBackground = NexioTheme.colorScheme.primary,
        vehicleOnlineTint = NexioTheme.colorScheme.onPrimary,
        vehicleOfflineBackground = NexioTheme.colorScheme.surfaceContainerHighest,
        vehicleOfflineTint = NexioTheme.colorScheme.onSurfaceVariantSummary,
        labelBackground = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        labelText = NexioTheme.colorScheme.onSurface,
    )

    val pillShape = remember { ContinuousRoundedRectangle(18.dp) }
    val pillBackground = NexioTheme.colorScheme.surfaceContainer.copy(
        alpha = if (NexioTheme.isDark) 0.86f else 0.90f,
    )
    val pillBorder = NexioTheme.colorScheme.outline.copy(alpha = 0.16f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexioTheme.colorScheme.surface),
    ) {
        // 全屏沉浸式校园地图层（供所有悬浮玻璃按钮实时采样）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (NexioMaterial.isNone()) Modifier
                    else Modifier.layerBackdrop(
                        backdrop = mapBackdrop,
                        mustRecord = mapRecordPredicate,
                    ),
                )
                .background(NexioTheme.colorScheme.surface),
        ) {
            BusMapViewport(
                state = viewportState,
                vehicles = mapState.snapshot?.vehicles.orEmpty(),
                palette = palette,
                labelTextStyle = NexioTheme.textStyles.footnote1,
                tileRevision = tileRevision,
                peekTileBitmap = viewModel::peekTileBitmap,
                onRequestTiles = viewModel::requestTiles,
                onVehicleClick = { selectedVehicle = it },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 顶部悬浮控制栏：返回按钮 + 标题胶囊 + 刷新按钮
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            IconButton(
                onClick = onBack,
                backdrop = mapBackdrop,
                icon = NexioIcons.ChevronBackward,
                contentDescription = stringResource(R.string.a11y_back),
                backdropAlpha = 1f,
                shadowAlpha = 1f,
                modifier = Modifier.align(Alignment.CenterStart),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(pillShape)
                    .background(pillBackground)
                    .border(0.5.dp, pillBorder, pillShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                NexioText(
                    text = stringResource(R.string.title_bus_map),
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            IconButton(
                onClick = { viewModel.refresh() },
                backdrop = mapBackdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(R.string.bus_refresh),
                enabled = !mapState.loading,
                backdropAlpha = 1f,
                shadowAlpha = 1f,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }

        // 右上角悬浮在线状态胶囊
        val vehicles = mapState.snapshot?.vehicles.orEmpty()
        val onlineCount = vehicles.count { it.online }
        val statusText = when {
            mapState.error != null -> mapState.error!!
            mapState.loading && mapState.snapshot == null -> stringResource(R.string.bus_connecting)
            else -> {
                val updated = mapState.lastUpdatedMillis?.let { formatBusTime(it) }
                if (updated != null) "在线 $onlineCount 辆 · $updated" else "在线 $onlineCount 辆"
            }
        }
        val dotColor = when {
            mapState.error != null -> NexioTheme.colorScheme.error
            onlineCount > 0 -> Color(0xFF2E9E5B)
            else -> NexioTheme.colorScheme.onSurfaceVariantSummary
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 64.dp, end = 14.dp)
                .clip(pillShape)
                .background(pillBackground)
                .border(0.5.dp, pillBorder, pillShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            NexioText(
                text = statusText,
                fontSize = 12.sp,
                color = if (mapState.error != null) NexioTheme.colorScheme.error else NexioTheme.colorScheme.onSurface,
            )
        }

        // 右下角悬浮缩放与重置视角按钮组（使用专用 + / - / 适配屏幕矢量图标）
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconButton(
                onClick = { viewportState.zoomIn() },
                backdrop = mapBackdrop,
                icon = ImageVector.vectorResource(R.drawable.add_24px),
                contentDescription = stringResource(R.string.bus_zoom_in),
                enabled = viewportState.canZoomIn,
                backdropAlpha = 1f,
                shadowAlpha = 1f,
            )
            IconButton(
                onClick = { viewportState.zoomOut() },
                backdrop = mapBackdrop,
                icon = ImageVector.vectorResource(R.drawable.remove_24px),
                contentDescription = stringResource(R.string.bus_zoom_out),
                enabled = viewportState.canZoomOut,
                backdropAlpha = 1f,
                shadowAlpha = 1f,
            )
            IconButton(
                onClick = { viewportState.reset() },
                backdrop = mapBackdrop,
                icon = ImageVector.vectorResource(R.drawable.fit_screen_24px),
                contentDescription = stringResource(R.string.bus_reset_view),
                enabled = viewportState.canReset,
                backdropAlpha = 1f,
                shadowAlpha = 1f,
            )
        }
    }

    // 车辆详情弹窗
    val v = selectedVehicle
    OverlayDialog(
        show = v != null,
        title = v?.let { stringResource(R.string.bus_vehicle_title, it.id) } ?: stringResource(R.string.title_bus_map),
        onDismissRequest = { selectedVehicle = null },
    ) {
        if (v != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BusDetailRow(
                    label = stringResource(R.string.bus_vehicle_status),
                    value = stringResource(
                        if (v.online) R.string.bus_vehicle_online else R.string.bus_vehicle_offline,
                    ),
                    valueColor = if (v.online) Color(0xFF2E9E5B) else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                BusDetailRow(
                    label = stringResource(R.string.bus_vehicle_last_report),
                    value = v.gpsTime ?: stringResource(R.string.bus_unknown),
                )
                BusDetailRow(
                    label = stringResource(R.string.bus_vehicle_speed),
                    value = v.speed?.let { stringResource(R.string.bus_vehicle_speed_value, formatBusNumber(it)) }
                        ?: stringResource(R.string.bus_unknown),
                )
                BusDetailRow(
                    label = stringResource(R.string.bus_vehicle_heading),
                    value = stringResource(R.string.bus_vehicle_heading_value, v.heading.roundToInt()),
                )
                BusDetailRow(
                    label = "坐标",
                    value = "${String.format("%.5f", v.latitude)}, ${String.format("%.5f", v.longitude)}",
                )
                NexioTextButton(
                    text = stringResource(R.string.action_close),
                    onClick = { selectedVehicle = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun BusDetailRow(
    label: String,
    value: String,
    valueColor: Color = NexioTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = valueColor,
        )
    }
}
