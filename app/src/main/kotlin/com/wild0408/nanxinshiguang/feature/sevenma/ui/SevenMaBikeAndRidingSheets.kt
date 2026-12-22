package com.wild0408.nanxinshiguang.feature.sevenma.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import com.alipay.sdk.app.PayTask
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
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCarDetail
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaMapProjection
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSigner
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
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

private const val ALIPAY_LOG_TAG = "SevenMaAlipay"

sealed interface SevenMaAlipayOutcome {
    val shouldRefreshOverview: Boolean

    data object Success : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = true
    }

    data object PendingConfirmation : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = true
    }

    data object Cancelled : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = false
    }

    data object ExternalLaunched : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = false
    }

    data class Failed(
        val resultStatus: String = "",
        val memo: String = "",
    ) : SevenMaAlipayOutcome {
        override val shouldRefreshOverview: Boolean = false
    }
}

internal fun classifyAlipayPayV2Result(resultStatus: String?, memo: String?): SevenMaAlipayOutcome {
    val code = resultStatus.orEmpty().trim()
    val cleanMemo = memo.orEmpty().trim()
    return when (code) {
        "9000" -> SevenMaAlipayOutcome.Success
        "8000", "6004" -> SevenMaAlipayOutcome.PendingConfirmation
        "6001" -> SevenMaAlipayOutcome.Cancelled
        else -> SevenMaAlipayOutcome.Failed(resultStatus = code, memo = cleanMemo)
    }
}

internal fun isDirectAlipayRedirectUri(orderInfo: String): Boolean {
    val trimmed = orderInfo.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("alipays://", ignoreCase = true)
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * 使用支付宝官方 Android SDK（[PayTask.payV2]）发起 7MA App 支付；
 * 若服务端下发的是直跳 URL（`https://` / `alipays://`），则直接通过系统 Intent 打开。
 */
suspend fun launchAlipayOrder(context: Context, orderInfo: String): SevenMaAlipayOutcome {
    val trimmed = orderInfo.trim()
    if (trimmed.isEmpty()) {
        ToastManager.show(context.getString(R.string.sevenma_alipay_launch_failed))
        return SevenMaAlipayOutcome.Failed()
    }

    if (isDirectAlipayRedirectUri(trimmed)) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            SevenMaAlipayOutcome.ExternalLaunched
        } catch (_: ActivityNotFoundException) {
            ToastManager.show(context.getString(R.string.sevenma_alipay_not_installed))
            SevenMaAlipayOutcome.Failed(resultStatus = "NOT_INSTALLED")
        } catch (_: Exception) {
            ToastManager.show(context.getString(R.string.sevenma_alipay_launch_failed))
            SevenMaAlipayOutcome.Failed()
        }
    }

    val activity = context.findHostActivity()
    if (activity == null || activity.isFinishing || activity.isDestroyed) {
        AppLog.w(ALIPAY_LOG_TAG, "Host Activity unavailable for PayTask")
        ToastManager.show(context.getString(R.string.sevenma_alipay_launch_failed))
        return SevenMaAlipayOutcome.Failed(resultStatus = "NO_ACTIVITY")
    }

    val payResult = runCatching {
        withContext(Dispatchers.IO) {
            PayTask(activity).payV2(trimmed, true)
        }
    }.getOrElse { err ->
        AppLog.w(ALIPAY_LOG_TAG, "PayTask.payV2 threw: ${err.javaClass.simpleName}", err)
        ToastManager.show(context.getString(R.string.sevenma_alipay_launch_failed))
        return SevenMaAlipayOutcome.Failed(memo = err.message.orEmpty())
    }

    val resultStatus = payResult["resultStatus"].orEmpty().trim()
    val memo = payResult["memo"].orEmpty().trim()
    AppLog.d(ALIPAY_LOG_TAG, "PayTask resultStatus=$resultStatus memo=$memo")

    return when (val outcome = classifyAlipayPayV2Result(resultStatus, memo)) {
        SevenMaAlipayOutcome.Success -> {
            ToastManager.show(context.getString(R.string.sevenma_alipay_success))
            outcome
        }
        SevenMaAlipayOutcome.PendingConfirmation -> {
            ToastManager.show(context.getString(R.string.sevenma_alipay_pending))
            outcome
        }
        SevenMaAlipayOutcome.Cancelled -> {
            ToastManager.show(context.getString(R.string.sevenma_alipay_cancelled))
            outcome
        }
        SevenMaAlipayOutcome.ExternalLaunched -> outcome
        is SevenMaAlipayOutcome.Failed -> {
            val message = when {
                outcome.memo.isNotBlank() -> outcome.memo
                outcome.resultStatus.isNotBlank() -> context.getString(
                    R.string.sevenma_alipay_failed_with_code,
                    outcome.resultStatus,
                )
                else -> context.getString(R.string.sevenma_alipay_launch_failed)
            }
            ToastManager.show(message)
            outcome
        }
    }
}

fun hasLocationPermission(context: Context): Boolean {
    val fineGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarseGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fineGranted || coarseGranted
}

/**
 * 主动请求一次实时定位并转换为 GCJ-02（并发监听 GPS + 网络定位取最快有效点，与校园高清地图保持一致）；
 * 超时或不可用时回退到 [resolveGcj02Location]。
 */
@SuppressLint("MissingPermission")
suspend fun resolveFreshGcj02Location(context: Context): Pair<Double, Double> {
    if (!hasLocationPermission(context)) {
        return NUIST_CENTER_GCJ_LNG to NUIST_CENTER_GCJ_LAT
    }
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    if (lm != null) {
        val providers = buildList {
            if (runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }
        if (providers.isNotEmpty()) {
            val fresh = withTimeoutOrNull(2_500L) {
                coroutineScope {
                    val winner = CompletableDeferred<Location?>()
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            if ((location.latitude != 0.0 || location.longitude != 0.0) && !winner.isCompleted) {
                                winner.complete(location)
                            }
                        }
                    }
                    try {
                        providers.forEach { provider ->
                            runCatching {
                                lm.requestLocationUpdates(
                                    provider,
                                    0L,
                                    0f,
                                    listener,
                                    Looper.getMainLooper(),
                                )
                            }
                        }
                        winner.await()
                    } finally {
                        runCatching { lm.removeUpdates(listener) }
                    }
                }
            }
            if (fresh != null) {
                return locationToGcj02(fresh)
            }
        }
    }
    return resolveGcj02Location(context)
}

/**
 * 获取当前设备缓存坐标并转换为 GCJ-02；若无定位权限或无缓存定位，则回退到南信大校园中心点。
 *
 * 注意：Android 系统 [LocationManager] 契约统一返回 WGS-84（含小米 `amap=1` 网络定位，
 * 系统已反算回 WGS-84，与校园高清地图 `langlat2xy` 一致），因此此处统一执行 WGS-84 -> GCJ-02。
 */
@SuppressLint("MissingPermission")
fun resolveGcj02Location(context: Context): Pair<Double, Double> {
    if (!hasLocationPermission(context)) {
        return NUIST_CENTER_GCJ_LNG to NUIST_CENTER_GCJ_LAT
    }
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return NUIST_CENTER_GCJ_LNG to NUIST_CENTER_GCJ_LAT
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    var best: Location? = null
    for (provider in providers) {
        val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
        if (loc.latitude == 0.0 && loc.longitude == 0.0) continue
        if (best == null || loc.elapsedRealtimeNanos > best.elapsedRealtimeNanos) {
            best = loc
        }
    }
    val target = best ?: return NUIST_CENTER_GCJ_LNG to NUIST_CENTER_GCJ_LAT
    return locationToGcj02(target)
}

internal fun locationToGcj02(location: Location): Pair<Double, Double> =
    SevenMaSigner.wgs84ToGcj02(location.longitude, location.latitude)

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
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = car != null,
        title = stringResource(R.string.sevenma_car_detail_title),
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
                    contentDescription = stringResource(R.string.action_close),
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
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
                                currentCar.carmodelName.ifBlank { stringResource(R.string.sevenma_vehicle_ebike) }
                            } else {
                                currentCar.carmodelName.ifBlank { stringResource(R.string.sevenma_vehicle_bicycle) }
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
                                label = stringResource(R.string.sevenma_car_battery_label),
                                value = batteryDisplay,
                                accent = if (isLowPower || isLowPowerBlocked) SevenMaRed else SevenMaGreen,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (isEbike && currentCar.mileage.isNotBlank()) {
                            SevenMaMetricChip(
                                label = stringResource(R.string.sevenma_car_mileage_label),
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
                                text = stringResource(R.string.sevenma_car_lock_open_warning),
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
                                    R.string.sevenma_car_low_power_blocked,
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
                                text = stringResource(R.string.sevenma_car_low_power_warning, currentCar.lowPowerThreshold),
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
                        label = stringResource(R.string.sevenma_car_pricing_label),
                        value = stringResource(
                            R.string.sevenma_car_pricing_format,
                            currentCar.firstTime,
                            String.format(Locale.US, "%.1f", currentCar.firstPrice),
                            currentCar.continuedTime,
                            String.format(Locale.US, "%.1f", currentCar.continuedPrice),
                        ),
                    )
                    SevenMaKeyValueRow(
                        label = stringResource(R.string.sevenma_car_return_mode_label),
                        value = if (currentCar.backCarMode == 2) {
                            stringResource(R.string.sevenma_car_return_mode_manual)
                        } else {
                            stringResource(R.string.sevenma_car_return_mode_network)
                        },
                    )
                    if (currentCar.showOpenCloseHelmetBtn) {
                        SevenMaKeyValueRow(
                            label = stringResource(R.string.sevenma_car_helmet_label),
                            value = stringResource(R.string.sevenma_car_helmet_supported),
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

            NexioTextButton(
                text = when {
                    isLowPowerBlocked -> stringResource(R.string.sevenma_action_low_power_blocked)
                    isActionLoading -> stringResource(R.string.sevenma_action_processing)
                    else -> stringResource(R.string.sevenma_action_order_and_unlock)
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
            stringResource(R.string.sevenma_unlock_confirm_manual_lock_warning, car.number)
        } else {
            stringResource(R.string.sevenma_unlock_confirm_summary, car.number)
        }
        NexioConfirmDialog(
            show = showUnlockConfirm,
            title = stringResource(R.string.sevenma_unlock_confirm_title),
            summary = confirmSummary,
            confirmText = stringResource(R.string.sevenma_action_confirm_unlock),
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
    peekTileBitmap: (TileCoord) -> Bitmap?,
    onRequestTiles: (List<TileCoord>) -> Unit,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSearchArea: (Double, Double) -> Unit,
    onSelectCar: (String) -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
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
    var filterIndex by remember(show) { mutableIntStateOf(0) } // 0=全部, 1=助力车, 2=单车
    var hideLowBattery by remember(show) { mutableStateOf(false) }

    // 每次打开或搜索中心变更时平滑对准搜索中心
    LaunchedEffect(show, originLng, originLat) {
        if (show) {
            camera.moveToGcj02(originLng, originLat)
            selectedCarId = null
        }
    }

    BlurBottomSheet(
        show = show,
        title = stringResource(R.string.sevenma_nearby_title),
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
                    contentDescription = stringResource(R.string.action_close),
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
                .overScrollVertical()
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))

            // 1. 复用南信大官方 2.5D 高清校园地图（z=1..5 瓦片 + 用户蓝点 + 车辆坐标标记）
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
                peekTileBitmap = peekTileBitmap,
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

            // 2. 点击地图车辆标点后浮现的选中车辆快捷卡片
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

            // 3. 车型分段滑块筛选 + 低电量过滤开关（联动地图标点与下方列表）
            if (sortedAll.isNotEmpty()) {
                NexioSegmentedControl(
                    options = listOf(
                        NexioSegmentedOption(
                            label = stringResource(R.string.sevenma_nearby_filter_all),
                            badge = batteryFilteredAll.size.toString(),
                        ),
                        NexioSegmentedOption(
                            label = stringResource(R.string.sevenma_vehicle_ebike),
                            badge = ebikeAllCount.toString(),
                            badgeAccent = if (ebikeAllCount > 0) SevenMaBlue else null,
                        ),
                        NexioSegmentedOption(
                            label = stringResource(R.string.sevenma_vehicle_bicycle),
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

            // 4. 附近车辆列表 / 空状态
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
                        text = stringResource(R.string.sevenma_nearby_empty),
                        style = NexioTheme.textStyles.body2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioTextButton(
                        text = stringResource(R.string.sevenma_action_refresh),
                        onClick = onRefresh,
                        primary = false,
                    )
                }
            } else {
                NexioText(
                    text = stringResource(R.string.sevenma_nearby_count_hint, filteredPairs.size),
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
                                            imageVector = ImageVector.vectorResource(R.drawable.pedal_bike_24px),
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
                                                imageVector = ImageVector.vectorResource(R.drawable.location_on_24px),
                                                contentDescription = stringResource(R.string.sevenma_nearby_locate_on_map_a11y),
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
                            if (isEbike) R.string.sevenma_vehicle_ebike
                            else R.string.sevenma_vehicle_bicycle,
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
                        text = stringResource(R.string.sevenma_nearby_view_detail),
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
        if (isEbike) R.string.sevenma_vehicle_ebike else R.string.sevenma_vehicle_bicycle,
    )
    val base = if (meters != null) {
        stringResource(R.string.sevenma_nearby_distance_format, vehicleLabel, meters)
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
        batteryText?.let { add(stringResource(R.string.sevenma_riding_battery_compact, it)) }
        mileageText?.let { add(stringResource(R.string.sevenma_riding_mileage_compact, it)) }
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

internal fun isSevenMaEbike(carmodelId: Int, carmodelName: String): Boolean {
    if (carmodelName.contains("助力") || carmodelName.contains("电")) return true
    if (carmodelName.contains("单车") || carmodelName.contains("自行")) return false
    return carmodelId >= 2
}

internal fun haversineMetersOrNull(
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
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    return (2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))).roundToInt()
}
