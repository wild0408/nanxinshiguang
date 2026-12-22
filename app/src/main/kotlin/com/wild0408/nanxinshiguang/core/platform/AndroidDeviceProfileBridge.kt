package com.wild0408.nanxinshiguang.core.platform

import android.os.Build

/**
 * Android 宿主设备信息桥接器：在 `MyApplication.onCreate()` 挂载至 `:shared` 的 [DeviceProfileProvider]。
 */
object AndroidDeviceProfileBridge {
    fun install() {
        DeviceProfileProvider.install {
            DeviceProfile(
                manufacturer = Build.MANUFACTURER.orEmpty(),
                brand = Build.BRAND.orEmpty(),
                model = Build.MODEL.orEmpty(),
                device = Build.DEVICE.orEmpty(),
                board = Build.BOARD.orEmpty(),
                hardware = Build.HARDWARE.orEmpty(),
                fingerprint = Build.FINGERPRINT.orEmpty(),
                osVersion = Build.VERSION.RELEASE.orEmpty(),
            )
        }
    }
}
