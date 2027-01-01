package com.wild0408.nanxinshiguang.feature.campusmap.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.widget.Toast
import com.wild0408.nanxinshiguang.core.ui.components.PlatformBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.navigation.Destination
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

/**
 * Android 校园地图宿主壳层：负责 GPS/网络实时定位、罗盘传感器朝向、系统返回拦截与外部导航 Intent，
 * 全部 2.5D 高清瓦片画布、搜索胶囊、多图层与非模态底部面板均复用 `:ui-shared` 的 [CampusMapContent]。
 */
@Composable
fun CampusMapScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    initialQuery: String? = null,
    viewModel: CampusMapViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tileRevision by viewModel.tileRevision.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val controller = remember { CampusMapUiController() }
    val camera = controller.camera
    val latestUiState by rememberUpdatedState(uiState)

    val activeSheetVisible = uiState.selectedPoi != null || controller.toolsSheetVisible
    PlatformBackHandler(enabled = controller.searchExpanded || activeSheetVisible) {
        when {
            controller.searchExpanded -> {
                keyboardController?.hide()
                viewModel.clearSearch()
                controller.searchExpanded = false
            }
            uiState.selectedPoi != null -> controller.closePoiDetail { viewModel.selectPoi(null) }
            controller.toolsSheetVisible -> {
                if (controller.sheetExpanded) {
                    controller.sheetExpanded = false
                } else {
                    controller.toolsSheetVisible = false
                }
            }
        }
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensorManager == null || rotationSensor == null) {
            onDispose {}
        } else {
            val rotationMatrix = FloatArray(9)
            val remappedMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            var smoothedAzimuth: Float? = null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientation)
                    val pitchDeg = Math.toDegrees(orientation[1].toDouble())
                    val activeMatrix = if (kotlin.math.abs(pitchDeg) > 62.0) {
                        SensorManager.remapCoordinateSystem(
                            rotationMatrix,
                            SensorManager.AXIS_X,
                            SensorManager.AXIS_Z,
                            remappedMatrix,
                        )
                        remappedMatrix
                    } else {
                        rotationMatrix
                    }
                    SensorManager.getOrientation(activeMatrix, orientation)
                    val rawDeg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                    val prev = smoothedAzimuth
                    val next = if (prev == null) {
                        rawDeg
                    } else {
                        var delta = rawDeg - prev
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        (prev + delta * 0.18f + 360f) % 360f
                    }
                    smoothedAzimuth = next
                    camera.headingDeg = next
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (!hasLocationPermission) return@LaunchedEffect

        readBestLastKnownLocation(context)?.let { cached ->
            val acc = if (cached.hasAccuracy()) cached.accuracy.roundToInt() else null
            viewModel.updateMyGpsLocation(
                lng = cached.longitude,
                lat = cached.latitude,
                accuracyMeters = acc,
                silent = true,
            ) { pt ->
                if (latestUiState.isFollowingLocation) {
                    controller.flyTo(scope, pt.x, pt.y, camera.ppp.coerceAtMost(2.8f))
                }
            }
        }

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@LaunchedEffect
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val acc = if (location.hasAccuracy()) location.accuracy.roundToInt() else null
                viewModel.updateMyGpsLocation(
                    lng = location.longitude,
                    lat = location.latitude,
                    accuracyMeters = acc,
                    silent = true,
                ) { pt ->
                    if (latestUiState.isFollowingLocation) {
                        controller.flyTo(scope, pt.x, pt.y, camera.ppp.coerceAtMost(2.8f))
                    }
                }
            }
        }
        try {
            if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                runCatching {
                    manager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        2_000L,
                        2f,
                        listener,
                        Looper.getMainLooper(),
                    )
                }
            }
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                runCatching {
                    manager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        3_000L,
                        2f,
                        listener,
                        Looper.getMainLooper(),
                    )
                }
            }
            awaitCancellation()
        } finally {
            runCatching { manager.removeUpdates(listener) }
        }
    }

    fun recenterAndFollow() {
        viewModel.setFollowingLocation(true)
        val existing = latestUiState.myLocation
        if (existing != null) {
            controller.flyTo(scope, existing.x, existing.y, camera.ppp.coerceAtMost(2.6f))
            return
        }
        scope.launch {
            val cached = readBestLastKnownLocation(context)
            if (cached != null) {
                val acc = if (cached.hasAccuracy()) cached.accuracy.roundToInt() else null
                viewModel.updateMyGpsLocation(cached.longitude, cached.latitude, acc) { pt ->
                    controller.flyTo(scope, pt.x, pt.y, 2.6f)
                }
            } else {
                viewModel.setLocating(true)
                val fresh = requestFreshLocation(context)
                if (fresh != null) {
                    val acc = if (fresh.hasAccuracy()) fresh.accuracy.roundToInt() else null
                    viewModel.updateMyGpsLocation(fresh.longitude, fresh.latitude, acc) { pt ->
                        controller.flyTo(scope, pt.x, pt.y, 2.6f)
                    }
                } else {
                    viewModel.setLocating(false)
                    viewModel.showToast("暂未获取到系统定位，请在室外或开启位置服务后重试")
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results.values.any { it }
        if (granted) {
            hasLocationPermission = true
            recenterAndFollow()
        } else {
            viewModel.showToast("未授予定位权限")
        }
    }

    fun triggerLocateMe() {
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
            return
        }
        recenterAndFollow()
    }

    val actions = remember(viewModel, context, onNavigate) {
        CampusMapActions(
            onRequestTiles = viewModel::requestTiles,
            onSelectPoi = viewModel::selectPoi,
            onUpdateSearchQuery = viewModel::updateSearchQuery,
            onClearSearch = viewModel::clearSearch,
            onSelectGroup = viewModel::selectGroup,
            onSetFollowingLocation = viewModel::setFollowingLocation,
            onSetShowPoiMarkers = viewModel::setShowPoiMarkers,
            onToggleSevenMaLayer = viewModel::toggleSevenMaLayer,
            onToggleBusLayer = viewModel::toggleBusLayer,
            onToggleExpressLayer = viewModel::toggleExpressLayer,
            onStopBusOverlayPolling = viewModel::stopBusOverlayPolling,
            onPlanWalkRouteTo = viewModel::planWalkRouteTo,
            onPlanWalkRouteToMapPoint = viewModel::planWalkRouteToMapPoint,
            onSetRouteStart = viewModel::setRouteStart,
            onStartNavigation = viewModel::startNavigation,
            onStopNavigation = viewModel::stopNavigation,
            onClearRoute = viewModel::clearRoute,
            onLocateMe = { triggerLocateMe() },
            onConsumeToast = viewModel::consumeToast,
            onOpenBusMap = { onNavigate(Destination.BusMap) },
            onOpenFreeClassroom = { onNavigate(Destination.FreeClassroom) },
            onOpenSevenMa = { onNavigate(Destination.SevenMa()) },
            onOpenExternalNav = { poi -> openExternalMapSearch(context, poi.title) },
            onOpenPano = { url ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
        )
    }

    CampusMapContent(
        uiState = uiState,
        tileRevision = tileRevision,
        peekTileImage = viewModel::peekTileImage,
        actions = actions,
        onBack = onBack,
        initialQuery = initialQuery,
        controller = controller,
    )
}

private fun openExternalMapSearch(context: Context, title: String) {
    val uri = Uri.parse("geo:32.2063,118.7176?q=${Uri.encode("南京信息工程大学 $title")}")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }.onFailure {
        Toast.makeText(context, "未找到可用的地图导航应用", Toast.LENGTH_SHORT).show()
    }
}

@SuppressLint("MissingPermission")
private fun readBestLastKnownLocation(context: Context): Location? {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    return providers
        .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
        .maxByOrNull { it.elapsedRealtimeNanos }
}

@SuppressLint("MissingPermission")
private suspend fun requestFreshLocation(context: Context): Location? {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = buildList {
        if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            add(LocationManager.GPS_PROVIDER)
        }
        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            add(LocationManager.NETWORK_PROVIDER)
        }
    }
    if (providers.isEmpty()) return null

    return withTimeoutOrNull(5_000L) {
        coroutineScope {
            val winner = CompletableDeferred<Location?>()
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    AppLog.d(
                        "CampusMapLoc",
                        "update provider=${location.provider} lat=${location.latitude} lng=${location.longitude} acc=${location.accuracy} amap=${location.extras?.getInt("amap", 0)}",
                    )
                    if (!winner.isCompleted) {
                        winner.complete(location)
                    }
                }
            }
            try {
                providers.forEach { provider ->
                    runCatching {
                        manager.requestLocationUpdates(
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
                runCatching { manager.removeUpdates(listener) }
            }
        }
    }
}
