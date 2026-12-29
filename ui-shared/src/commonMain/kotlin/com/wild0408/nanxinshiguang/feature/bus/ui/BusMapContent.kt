package com.wild0408.nanxinshiguang.feature.bus.ui

import com.wild0408.nanxinshiguang.uishared.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.wild0408.nanxinshiguang.uishared.resources.a11y_back
import com.wild0408.nanxinshiguang.uishared.resources.action_close
import com.wild0408.nanxinshiguang.uishared.resources.bus_connecting
import com.wild0408.nanxinshiguang.uishared.resources.bus_refresh
import com.wild0408.nanxinshiguang.uishared.resources.bus_reset_view
import com.wild0408.nanxinshiguang.uishared.resources.bus_unknown
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_heading
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_heading_value
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_last_report
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_offline
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_online
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_speed
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_speed_value
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_status
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle_title
import com.wild0408.nanxinshiguang.uishared.resources.bus_zoom_in
import com.wild0408.nanxinshiguang.uishared.resources.bus_zoom_out
import com.wild0408.nanxinshiguang.uishared.resources.title_bus_map
import org.jetbrains.compose.resources.vectorResource
import com.wild0408.nanxinshiguang.uishared.resources.add_24px
import com.wild0408.nanxinshiguang.uishared.resources.fit_screen_24px
import com.wild0408.nanxinshiguang.uishared.resources.remove_24px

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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.bus.data.BusVehicle
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.rememberAdaptiveWindowMetrics
import kotlin.math.roundToInt
import com.haooz.softglass.shape.ContinuousCapsule

@Composable
fun BusMapContent(
    mapState: BusMapUiState,
    tileRevision: Int,
    peekTileImage: (TileCoord) -> ImageBitmap?,
    onRequestTiles: (List<TileCoord>) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val viewportState = rememberBusMapViewportState()
    var selectedVehicle by remember { mutableStateOf<BusVehicle?>(null) }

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

    val haptic = LocalHapticFeedback.current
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

    val windowMetrics = rememberAdaptiveWindowMetrics()
    val mapIsDark = NexioTheme.isDark
    val mapSurfaceColor = NexioTheme.colorScheme.surface
    val mapBackdropRecordKey = remember(mapIsDark, mapSurfaceColor, windowMetrics.widthDp, windowMetrics.heightDp) {
        listOf(mapIsDark, mapSurfaceColor, windowMetrics.widthDp, windowMetrics.heightDp)
    }

    GlassMeltGroup(
        modifier = Modifier.fillMaxSize(),
        config = GlassMeltConfig(enabled = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(mapSurfaceColor),
        ) {
        // 全屏沉浸式校园地图层（供所有悬浮玻璃按钮实时采样）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (NexioMaterial.isNone()) Modifier
                    else Modifier.layerBackdrop(
                        backdrop = mapBackdrop,
                        recordKey = mapBackdropRecordKey,
                        mustRecord = mapRecordPredicate,
                    ),
                )
                .background(mapSurfaceColor),
        ) {
            BusMapViewport(
                state = viewportState,
                vehicles = mapState.snapshot?.vehicles.orEmpty(),
                palette = palette,
                labelTextStyle = NexioTheme.textStyles.footnote1,
                tileRevision = tileRevision,
                peekTileImage = peekTileImage,
                onRequestTiles = onRequestTiles,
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
                contentDescription = stringResource(Res.string.a11y_back),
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
                    text = stringResource(Res.string.title_bus_map),
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRefresh()
                },
                backdrop = mapBackdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(Res.string.bus_refresh),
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
            mapState.error != null -> mapState.error
            mapState.loading && mapState.snapshot == null -> stringResource(Res.string.bus_connecting)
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
                    .clip(ContinuousCapsule)
                    .background(dotColor),
            )
            NexioText(
                text = statusText,
                modifier = Modifier.widthIn(max = 220.dp),
                fontSize = 12.sp,
                color = if (mapState.error != null) NexioTheme.colorScheme.error else NexioTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
                icon = vectorResource(Res.drawable.add_24px),
                contentDescription = stringResource(Res.string.bus_zoom_in),
                enabled = viewportState.canZoomIn,
                backdropAlpha = 1f,
                shadowAlpha = 1f,
            )
            IconButton(
                onClick = { viewportState.zoomOut() },
                backdrop = mapBackdrop,
                icon = vectorResource(Res.drawable.remove_24px),
                contentDescription = stringResource(Res.string.bus_zoom_out),
                enabled = viewportState.canZoomOut,
                backdropAlpha = 1f,
                shadowAlpha = 1f,
            )
            IconButton(
                onClick = { viewportState.reset() },
                backdrop = mapBackdrop,
                icon = vectorResource(Res.drawable.fit_screen_24px),
                contentDescription = stringResource(Res.string.bus_reset_view),
                enabled = viewportState.canReset,
                backdropAlpha = 1f,
                shadowAlpha = 1f,
            )
        }
        }
    }

    // 车辆详情弹窗
    val v = selectedVehicle
    OverlayDialog(
        show = v != null,
        title = v?.let { stringResource(Res.string.bus_vehicle_title, it.id) } ?: stringResource(Res.string.title_bus_map),
        onDismissRequest = { selectedVehicle = null },
    ) {
        if (v != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BusDetailRow(
                    label = stringResource(Res.string.bus_vehicle_status),
                    value = stringResource(
                        if (v.online) Res.string.bus_vehicle_online else Res.string.bus_vehicle_offline,
                    ),
                    valueColor = if (v.online) Color(0xFF2E9E5B) else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                BusDetailRow(
                    label = stringResource(Res.string.bus_vehicle_last_report),
                    value = v.gpsTime ?: stringResource(Res.string.bus_unknown),
                )
                BusDetailRow(
                    label = stringResource(Res.string.bus_vehicle_speed),
                    value = v.speed?.let { stringResource(Res.string.bus_vehicle_speed_value, formatBusNumber(it)) }
                        ?: stringResource(Res.string.bus_unknown),
                )
                BusDetailRow(
                    label = stringResource(Res.string.bus_vehicle_heading),
                    value = "${stringResource(Res.string.bus_vehicle_heading_value, v.heading.roundToInt())} · ${formatBusHeadingDirection(v.heading)}",
                )
                BusDetailRow(
                    label = "坐标",
                    value = "${formatDecimal(v.latitude, 5)}, ${formatDecimal(v.longitude, 5)}",
                )
                NexioTextButton(
                    text = stringResource(Res.string.action_close),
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
