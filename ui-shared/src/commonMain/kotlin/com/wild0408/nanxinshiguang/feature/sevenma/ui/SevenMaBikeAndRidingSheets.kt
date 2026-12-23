package com.wild0408.nanxinshiguang.feature.sevenma.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCarDetail
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaMapProjection
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSigner
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_close
import com.wild0408.nanxinshiguang.uishared.resources.location_on_24px
import com.wild0408.nanxinshiguang.uishared.resources.pedal_bike_24px
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_confirm_unlock
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_low_power_blocked
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_order_and_unlock
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_processing
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_refresh
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_battery_label
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_detail_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_helmet_label
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_helmet_supported
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_lock_open_warning
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_low_power_blocked
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_low_power_warning
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_mileage_label
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_pricing_format
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_pricing_label
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_return_mode_label
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_return_mode_manual
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_return_mode_network
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_nearby_count_hint
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_nearby_distance_format
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_nearby_empty
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_nearby_filter_all
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_nearby_locate_on_map_a11y
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_nearby_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_nearby_view_detail
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_riding_battery_compact
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_riding_mileage_compact
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_unlock_confirm_manual_lock_warning
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_unlock_confirm_summary
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_unlock_confirm_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_vehicle_bicycle
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_vehicle_ebike
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal val SevenMaGreen = Color(0xFF2E9E5B)
internal val SevenMaAmber = Color(0xFFD9822B)
internal val SevenMaRed = Color(0xFFD93F3C)
internal val SevenMaBlue = Color(0xFF2B8AE2)

@Composable
fun SevenMaCarDetailSheet(
    car: SevenMaCarDetail?,
    isActionLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirmUnlock: (SevenMaCarDetail) -> Unit,
) {
    var displayedCar by remember { mutableStateOf(car) }
    if (car != null) {
        displayedCar = car
    }

    var showUnlockConfirm by remember(car?.number) { mutableStateOf(false) }
    val statusBarTop = rememberPlatformTopSystemBarInset()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = car != null,
        title = stringResource(Res.string.sevenma_car_detail_title),
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val currentCar = displayedCar ?: return@BlurBottomSheet

        val isEbike = isSevenMaEbike(currentCar.carmodelId, currentCar.carmodelName)
        val isLowPowerBlocked = currentCar.isLowPowerBlocked
        val batteryPercent = currentCar.electricityPercent
        val isLowPower = batteryPercent != null &&
            currentCar.lowPowerThreshold > 0 &&
            batteryPercent <= currentCar.lowPowerThreshold
        val batteryDisplay = currentCar.electricity.trim().let {
            if (it.isBlank()) "--" else if (it.endsWith("%")) it else "$it%"
        }
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .desktopWheelScrollAndBounce()
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            NexioText(
                                text = currentCar.number,
                                style = NexioTheme.textStyles.title2.copy(
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            if (currentCar.lockTitle.isNotBlank()) {
                                NexioText(
                                    text = currentCar.lockTitle,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        SevenMaBadgePill(
                            text = if (isEbike) {
                                currentCar.carmodelName.ifBlank { stringResource(Res.string.sevenma_vehicle_ebike) }
                            } else {
                                currentCar.carmodelName.ifBlank { stringResource(Res.string.sevenma_vehicle_bicycle) }
                            },
                            color = if (isEbike) SevenMaBlue else SevenMaGreen,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (currentCar.electricity.isNotBlank()) {
                            SevenMaMetricChip(
                                label = stringResource(Res.string.sevenma_car_battery_label),
                                value = batteryDisplay,
                                accent = if (isLowPower || isLowPowerBlocked) SevenMaRed else SevenMaGreen,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (isEbike && currentCar.mileage.isNotBlank()) {
                            SevenMaMetricChip(
                                label = stringResource(Res.string.sevenma_car_mileage_label),
                                value = currentCar.mileage,
                                accent = SevenMaBlue,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (currentCar.isLockOpenOrInUse) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedRectangle(10.dp))
                                .background(SevenMaAmber.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            NexioText(
                                text = stringResource(Res.string.sevenma_car_lock_open_warning),
                                style = NexioTheme.textStyles.footnote1,
                                fontWeight = FontWeight.Medium,
                                color = SevenMaAmber,
                            )
                        }
                    }

                    if (isLowPowerBlocked) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedRectangle(10.dp))
                                .background(SevenMaRed.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            NexioText(
                                text = stringResource(
                                    Res.string.sevenma_car_low_power_blocked,
                                    batteryDisplay,
                                    currentCar.lowPowerThreshold,
                                ),
                                style = NexioTheme.textStyles.footnote1,
                                fontWeight = FontWeight.Medium,
                                color = SevenMaRed,
                            )
                        }
                    } else if (isLowPower) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedRectangle(10.dp))
                                .background(SevenMaRed.copy(alpha = 0.12f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            NexioText(
                                text = stringResource(Res.string.sevenma_car_low_power_warning, currentCar.lowPowerThreshold),
                                style = NexioTheme.textStyles.footnote1,
                                color = SevenMaRed,
                            )
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SevenMaKeyValueRow(
                        label = stringResource(Res.string.sevenma_car_pricing_label),
                        value = stringResource(
                            Res.string.sevenma_car_pricing_format,
                            currentCar.firstTime,
                            formatDecimal(currentCar.firstPrice, 1),
                            currentCar.continuedTime,
                            formatDecimal(currentCar.continuedPrice, 1),
                        ),
                    )
                    SevenMaKeyValueRow(
                        label = stringResource(Res.string.sevenma_car_return_mode_label),
                        value = if (currentCar.backCarMode == 2) {
                            stringResource(Res.string.sevenma_car_return_mode_manual)
                        } else {
                            stringResource(Res.string.sevenma_car_return_mode_network)
                        },
                    )
                    if (currentCar.showOpenCloseHelmetBtn) {
                        SevenMaKeyValueRow(
                            label = stringResource(Res.string.sevenma_car_helmet_label),
                            value = stringResource(Res.string.sevenma_car_helmet_supported),
                        )
                    }
                    if (currentCar.remark.isNotBlank()) {
                        NexioText(
                            text = currentCar.remark,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            if (LocalSevenMaReadOnly.current) {
                NexioText(text = "请在 7MA 手机端扫码开锁", style = NexioTheme.textStyles.footnote1)
                return@Column
            }
            NexioTextButton(
                text = when {
                    isLowPowerBlocked -> stringResource(Res.string.sevenma_action_low_power_blocked)
                    isActionLoading -> stringResource(Res.string.sevenma_action_processing)
                    else -> stringResource(Res.string.sevenma_action_order_and_unlock)
                },
                onClick = { showUnlockConfirm = true },
                enabled = !isActionLoading && !isLowPowerBlocked,
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (car != null && !car.isLowPowerBlocked) {
        val confirmSummary = if (car.backCarMode == 2) {
            stringResource(Res.string.sevenma_unlock_confirm_manual_lock_warning, car.number)
        } else {
            stringResource(Res.string.sevenma_unlock_confirm_summary, car.number)
        }
        NexioConfirmDialog(
            show = showUnlockConfirm,
            title = stringResource(Res.string.sevenma_unlock_confirm_title),
            summary = confirmSummary,
            confirmText = stringResource(Res.string.sevenma_action_confirm_unlock),
            onConfirm = { onConfirmUnlock(car) },
            onDismiss = { showUnlockConfirm = false },
        )
    }
}

@Composable
fun SevenMaSurroundingCarsSheet(
    show: Boolean,
    cars: List<SevenMaSurroundingCar>,
    isLoading: Boolean,
    originLng: Double,
    originLat: Double,
    userLng: Double,
    userLat: Double,
    tileRevision: Int,
    peekTileImage: (TileCoord) -> ImageBitmap?,
    onRequestTiles: (List<TileCoord>) -> Unit,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSearchArea: (Double, Double) -> Unit,
    onSelectCar: (String) -> Unit,
) {
    val statusBarTop = rememberPlatformTopSystemBarInset()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    val camera = remember {
        val initialPt = SevenMaMapProjection.gcj02ToCampusMap(originLng, originLat)
        SevenMaNearbyMapCamera(
            initialX = initialPt?.x ?: CampusMapProjection.DEFAULT_CENTER_X,
            initialY = initialPt?.y ?: CampusMapProjection.DEFAULT_CENTER_Y,
        )
    }
    var selectedCarId by remember(show) { mutableStateOf<Long?>(null) }
    var filterIndex by remember(show) { mutableIntStateOf(0) }
    var hideLowBattery by remember(show) { mutableStateOf(false) }

    LaunchedEffect(show, originLng, originLat) {
        if (show) {
            camera.moveToGcj02(originLng, originLat)
            selectedCarId = null
        }
    }

    BlurBottomSheet(
        show = show,
        title = stringResource(Res.string.sevenma_nearby_title),
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val sortedAll = remember(cars, originLng, originLat) {
            cars.map { car ->
                car to haversineMetersOrNull(originLat, originLng, car.latitude, car.longitude)
            }.sortedBy { it.second ?: Int.MAX_VALUE }
        }
        val lowBatteryHiddenCount = remember(sortedAll) {
            sortedAll.count { it.first.isLowBatteryEbike() }
        }
        val batteryFilteredAll = remember(sortedAll, hideLowBattery) {
            if (hideLowBattery) sortedAll.filterNot { it.first.isLowBatteryEbike() } else sortedAll
        }
        val ebikeAllCount = remember(batteryFilteredAll) {
            batteryFilteredAll.count { isSevenMaEbike(it.first.carmodelId, "") }
        }
        val bikeAllCount = batteryFilteredAll.size - ebikeAllCount
        val filteredPairs = remember(batteryFilteredAll, filterIndex) {
            when (filterIndex) {
                1 -> batteryFilteredAll.filter { isSevenMaEbike(it.first.carmodelId, "") }
                2 -> batteryFilteredAll.filter { !isSevenMaEbike(it.first.carmodelId, "") }
                else -> batteryFilteredAll
            }
        }
        val mapCars = remember(filteredPairs) { filteredPairs.map { it.first } }
        val selectedPair = remember(filteredPairs, selectedCarId) {
            selectedCarId?.let { id -> filteredPairs.firstOrNull { it.first.id == id } }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .desktopWheelScrollAndBounce()
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))

            SevenMaNearbyMapSection(
                cars = mapCars,
                selectedCarId = selectedCarId,
                userLng = userLng,
                userLat = userLat,
                searchOriginLng = originLng,
                searchOriginLat = originLat,
                isLoading = isLoading,
                tileRevision = tileRevision,
                camera = camera,
                peekTileImage = peekTileImage,
                onRequestTiles = onRequestTiles,
                onSelectCarPin = { tapped ->
                    selectedCarId = tapped?.id
                    if (tapped != null && SevenMaMapProjection.isValidCoordinate(tapped.longitude, tapped.latitude)) {
                        camera.moveToGcj02(tapped.longitude, tapped.latitude)
                    }
                },
                onSearchArea = onSearchArea,
                onRecenterUser = {
                    camera.resetToGcj02(userLng, userLat)
                    onRefresh()
                },
            )

            AnimatedVisibility(
                visible = selectedPair != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                selectedPair?.let { (car, meters) ->
                    SelectedMapCarPreviewCard(
                        car = car,
                        meters = meters,
                        onOpenDetail = { onSelectCar(car.number) },
                    )
                }
            }

            if (sortedAll.isNotEmpty()) {
                NexioSegmentedControl(
                    options = listOf(
                        NexioSegmentedOption(
                            label = stringResource(Res.string.sevenma_nearby_filter_all),
                            badge = batteryFilteredAll.size.toString(),
                        ),
                        NexioSegmentedOption(
                            label = stringResource(Res.string.sevenma_vehicle_ebike),
                            badge = ebikeAllCount.toString(),
                            badgeAccent = if (ebikeAllCount > 0) SevenMaBlue else null,
                        ),
                        NexioSegmentedOption(
                            label = stringResource(Res.string.sevenma_vehicle_bicycle),
                            badge = bikeAllCount.toString(),
                            badgeAccent = if (bikeAllCount > 0) SevenMaGreen else null,
                        ),
                    ),
                    selectedIndex = filterIndex,
                    onSelect = { idx ->
                        filterIndex = idx
                        selectedCarId = null
                    },
                    style = NexioSegmentedStyle.COMPACT,
                )
                SevenMaLowBatteryFilterRow(
                    enabled = hideLowBattery,
                    lowBatteryCount = lowBatteryHiddenCount,
                    onToggle = {
                        hideLowBattery = !hideLowBattery
                        selectedCarId = null
                    },
                )
            }

            if (isLoading && sortedAll.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        size = 28.dp,
                        strokeWidth = 3.dp,
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = NexioTheme.colorScheme.primary,
                            backgroundColor = NexioTheme.colorScheme.primary.copy(alpha = 0.16f),
                        ),
                    )
                }
            } else if (filteredPairs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.sevenma_nearby_empty),
                        style = NexioTheme.textStyles.body2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioTextButton(
                        text = stringResource(Res.string.sevenma_action_refresh),
                        onClick = onRefresh,
                        primary = false,
                    )
                }
            } else {
                NexioText(
                    text = stringResource(Res.string.sevenma_nearby_count_hint, filteredPairs.size),
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filteredPairs.forEach { (car, meters) ->
                        val isEbike = isSevenMaEbike(car.carmodelId, "")
                        val displayNumber = car.number.ifBlank { "#${car.id}" }
                        val canLookup = SevenMaSigner.extractCarNumber(car.number) != null
                        val hasCoord = SevenMaMapProjection.isValidCoordinate(car.longitude, car.latitude)
                        val isSelectedOnMap = selectedCarId == car.id
                        val subtitleText = buildNearbyCarSubtitle(car = car, isEbike = isEbike, meters = meters)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canLookup) { onSelectCar(car.number) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelectedOnMap) {
                                            (if (isEbike) SevenMaBlue else SevenMaGreen).copy(alpha = 0.08f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(ContinuousRoundedRectangle(10.dp))
                                            .background(
                                                (if (isEbike) SevenMaBlue else SevenMaGreen).copy(alpha = 0.12f),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioIcon(
                                            imageVector = vectorResource(Res.drawable.pedal_bike_24px),
                                            contentDescription = null,
                                            tint = if (isEbike) SevenMaBlue else SevenMaGreen,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        NexioText(
                                            text = displayNumber,
                                            style = NexioTheme.textStyles.body1.copy(
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                        NexioText(
                                            text = subtitleText,
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (hasCoord) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    (if (isEbike) SevenMaBlue else SevenMaGreen).copy(alpha = 0.12f),
                                                )
                                                .clickable {
                                                    selectedCarId = car.id
                                                    camera.focusCarGcj02(car.longitude, car.latitude)
                                                    scope.launch { scrollState.animateScrollTo(0) }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            NexioIcon(
                                                imageVector = vectorResource(Res.drawable.location_on_24px),
                                                contentDescription = stringResource(Res.string.sevenma_nearby_locate_on_map_a11y),
                                                tint = if (isEbike) SevenMaBlue else SevenMaGreen,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    if (canLookup) {
                                        NexioIcon(
                                            imageVector = NexioIcons.ChevronForward,
                                            contentDescription = null,
                                            tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedMapCarPreviewCard(
    car: SevenMaSurroundingCar,
    meters: Int?,
    onOpenDetail: () -> Unit,
) {
    val isEbike = isSevenMaEbike(car.carmodelId, "")
    val accent = if (isEbike) SevenMaBlue else SevenMaGreen
    val displayNumber = car.number.ifBlank { "#${car.id}" }
    val canLookup = SevenMaSigner.extractCarNumber(car.number) != null
    val subtitle = buildNearbyCarSubtitle(car = car, isEbike = isEbike, meters = meters)

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(accent.copy(alpha = 0.08f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NexioText(
                        text = displayNumber,
                        style = NexioTheme.textStyles.title4.copy(
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    SevenMaBadgePill(
                        text = stringResource(
                            if (isEbike) Res.string.sevenma_vehicle_ebike
                            else Res.string.sevenma_vehicle_bicycle,
                        ),
                        color = accent,
                    )
                }
                NexioText(
                    text = subtitle,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (canLookup) {
                Box(
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                        .clickable(onClick = onOpenDetail)
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.sevenma_nearby_view_detail),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun buildNearbyCarSubtitle(
    car: SevenMaSurroundingCar,
    isEbike: Boolean,
    meters: Int?,
): String {
    val vehicleLabel = stringResource(
        if (isEbike) Res.string.sevenma_vehicle_ebike else Res.string.sevenma_vehicle_bicycle,
    )
    val base = if (meters != null) {
        stringResource(Res.string.sevenma_nearby_distance_format, vehicleLabel, meters)
    } else {
        vehicleLabel
    }
    val batteryText = car.electricity.trim().takeIf { it.isNotBlank() }?.let {
        if (it.endsWith("%")) it else "$it%"
    }
    val mileageText = car.mileage.trim().takeIf { it.isNotBlank() }?.let {
        if (it.endsWith("km", ignoreCase = true)) it else "${it}km"
    }
    return buildList {
        add(base)
        batteryText?.let { add(stringResource(Res.string.sevenma_riding_battery_compact, it)) }
        mileageText?.let { add(stringResource(Res.string.sevenma_riding_mileage_compact, it)) }
    }.joinToString(" · ")
}

@Composable
internal fun SevenMaBadgePill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        NexioText(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
private fun SevenMaMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.title4.copy(
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }
}

@Composable
internal fun SevenMaKeyValueRow(
    label: String,
    value: String,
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
            style = NexioTheme.textStyles.body2.copy(
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}

fun isSevenMaEbike(carmodelId: Int, carmodelName: String): Boolean {
    if (carmodelName.contains("助力") || carmodelName.contains("电")) return true
    if (carmodelName.contains("单车") || carmodelName.contains("自行")) return false
    return carmodelId >= 2
}

fun haversineMetersOrNull(
    lat1: Double,
    lng1: Double,
    lat2: Double,
    lng2: Double,
): Int? {
    if (!SevenMaMapProjection.isValidCoordinate(lng1, lat1) ||
        !SevenMaMapProjection.isValidCoordinate(lng2, lat2)
    ) {
        return null
    }
    val r = 6_371_000.0
    val degToRad = PI / 180.0
    val dLat = (lat2 - lat1) * degToRad
    val dLng = (lng2 - lng1) * degToRad
    val a = sin(dLat / 2).pow(2) +
        cos(lat1 * degToRad) * cos(lat2 * degToRad) * sin(dLng / 2).pow(2)
    return (2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))).roundToInt()
}
