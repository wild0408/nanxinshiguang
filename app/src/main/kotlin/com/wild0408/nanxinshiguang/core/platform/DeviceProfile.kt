package com.wild0408.nanxinshiguang.core.platform

import android.os.Build

/**
 * 平台无关设备描述快照，供 `feature/<name>/data/` 读取设备信息，
 * 避免业务数据层直接耦合 `android.os.Build`（面向 Android / iOS / 鸿蒙三端平滑迁移）。
 */
data class DeviceProfile(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val board: String,
    val hardware: String,
    val fingerprint: String,
    val osVersion: String,
)

object DeviceProfileProvider {
    fun current(): DeviceProfile = DeviceProfile(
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
