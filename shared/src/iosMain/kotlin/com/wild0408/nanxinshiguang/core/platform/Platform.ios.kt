package com.wild0408.nanxinshiguang.core.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIDevice

actual fun currentPlatformKind(): PlatformKind = PlatformKind.IOS

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual val platformIoDispatcher: CoroutineDispatcher = Dispatchers.Default

actual fun defaultPlatformDeviceProfile(): DeviceProfile {
    val dev = UIDevice.currentDevice
    return DeviceProfile(
        manufacturer = "Apple",
        brand = "Apple",
        model = dev.model,
        device = dev.name,
        board = "",
        hardware = "arm64",
        fingerprint = "",
        osVersion = dev.systemVersion,
    )
}
