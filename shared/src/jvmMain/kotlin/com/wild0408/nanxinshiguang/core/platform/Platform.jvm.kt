package com.wild0408.nanxinshiguang.core.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

actual fun currentPlatformKind(): PlatformKind =
    if (System.getProperty("java.vm.name")?.contains("Dalvik", ignoreCase = true) == true) {
        PlatformKind.ANDROID
    } else {
        PlatformKind.JVM
    }

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual val platformIoDispatcher: CoroutineDispatcher = Dispatchers.IO

actual fun defaultPlatformDeviceProfile(): DeviceProfile = DeviceProfile(
    manufacturer = "",
    brand = "",
    model = System.getProperty("os.name").orEmpty().ifBlank { "JVM" },
    device = "",
    board = "",
    hardware = System.getProperty("os.arch").orEmpty(),
    fingerprint = "",
    osVersion = System.getProperty("os.version").orEmpty(),
)
