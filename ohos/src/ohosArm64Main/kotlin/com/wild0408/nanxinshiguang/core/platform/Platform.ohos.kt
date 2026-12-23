package com.wild0408.nanxinshiguang.core.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlin.time.Clock

/**
 * 鸿蒙原生（ohosArm64）平台运行时桥接骨架：
 * 与 `:shared` 中 `Platform.kt` 的 `expect` 声明 1:1 对齐。
 */
object OhosCryptoBridge {
    /** 由 ArkTS / HUKS / OpenSSL N-API 层注入的 AES-128-CBC 加解密实现。 */
    var encryptDelegate: ((key: ByteArray, iv: ByteArray, plaintext: ByteArray) -> ByteArray)? = null
    var decryptDelegate: ((key: ByteArray, iv: ByteArray, ciphertext: ByteArray) -> ByteArray)? = null
}

actual fun currentPlatformKind(): PlatformKind = PlatformKind.HARMONY

actual fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()

actual val platformIoDispatcher: CoroutineDispatcher = Dispatchers.Default

actual fun aes128CbcEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray {
    val delegate = OhosCryptoBridge.encryptDelegate
        ?: error("OhosCryptoBridge.encryptDelegate is not installed by ArkTS/HUKS layer")
    return delegate(key, iv, plaintext)
}

actual fun aes128CbcDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray {
    val delegate = OhosCryptoBridge.decryptDelegate
        ?: error("OhosCryptoBridge.decryptDelegate is not installed by ArkTS/HUKS layer")
    return delegate(key, iv, ciphertext)
}

actual fun defaultPlatformDeviceProfile(): DeviceProfile = DeviceProfile(
    manufacturer = "HUAWEI",
    brand = "HUAWEI",
    model = "HarmonyOS NEXT",
    device = "ohosArm64",
    board = "",
    hardware = "ohos",
    fingerprint = "",
    osVersion = "HarmonyOS 5",
)
