package com.wild0408.nanxinshiguang.core.ui.platform

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.CName

/**
 * 鸿蒙持续定位桥接协调器（ArkUI 主线程调用）：
 * - `PlatformUiHost.startLocationUpdates` / `stopLocationUpdates` 委托到此对象；
 * - ArkTS `geoLocationManager` 通过 N-API `deliverLocationUpdate` / `deliverLocationError`
 *   回调 `@CName("nanxin_location_update")` / `@CName("nanxin_location_error")`。
 */
internal object OhosLocationBridge {
    private var onLocationCallback: ((Double, Double, Int?) -> Unit)? = null
    private var onErrorCallback: ((String) -> Unit)? = null

    fun start(
        onLocation: (lng: Double, lat: Double, accuracyMeters: Int?) -> Unit,
        onError: (String) -> Unit,
    ): Boolean {
        onLocationCallback = onLocation
        onErrorCallback = onError
        val started = OhosNativeBridge.startLocation()
        if (!started) {
            onLocationCallback = null
            onErrorCallback = null
        }
        return started
    }

    fun stop() {
        onLocationCallback = null
        onErrorCallback = null
        OhosNativeBridge.stopLocation()
    }

    fun deliverLocation(lng: Double, lat: Double, accuracyMeters: Int) {
        val acc = if (accuracyMeters >= 0) accuracyMeters else null
        onLocationCallback?.invoke(lng, lat, acc)
    }

    fun deliverError(message: String) {
        onErrorCallback?.invoke(message)
    }
}

@OptIn(ExperimentalNativeApi::class)
@CName("nanxin_location_update")
fun nanxinLocationUpdate(lng: Double, lat: Double, accuracyMeters: Int) {
    OhosLocationBridge.deliverLocation(lng, lat, accuracyMeters)
}

@OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)
@CName("nanxin_location_error")
fun nanxinLocationError(message: CPointer<ByteVar>?) {
    OhosLocationBridge.deliverError(message?.toKString()?.ifBlank { null } ?: "定位失败")
}
