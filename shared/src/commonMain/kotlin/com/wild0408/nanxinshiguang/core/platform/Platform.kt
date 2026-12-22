package com.wild0408.nanxinshiguang.core.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlin.concurrent.Volatile
import kotlin.random.Random

/**
 * 共享域层唯一平台能力分叉口（Android / JVM / iOS / HarmonyOS）。
 *
 * 新增跨平台基础能力时优先在此处声明 `expect` 或采用 Bridge 装配点，
 * 避免在业务域代码中散落 `if (isAndroid)` 判断。
 */
enum class PlatformKind {
    ANDROID,
    JVM,
    IOS,
    HARMONY,
}

expect fun currentPlatformKind(): PlatformKind

/** 当前 UTC 毫秒时间戳（避免在 commonMain 直接调用 JVM `System.currentTimeMillis`）。 */
expect fun currentTimeMillis(): Long

/** 跨平台 IO 协程调度器（JVM/Android 为 Dispatchers.IO，Native 为 Dispatchers.Default）。 */
expect val platformIoDispatcher: CoroutineDispatcher

/** 跨平台 AES-128-CBC + PKCS7 填充加解密（JVM/Android 走 JCA，iOS 走 CommonCrypto）。 */
expect fun aes128CbcEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray
expect fun aes128CbcDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray

/** 生成平台无关的 RFC 4122 UUID v4（无需 `java.util.UUID`）。 */
fun randomUuidV4(): String {
    val bytes = Random.nextBytes(16)
    bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x40).toByte()
    bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
    val hex = CharArray(36)
    val digits = "0123456789abcdef"
    var out = 0
    for (i in 0 until 16) {
        if (i == 4 || i == 6 || i == 8 || i == 10) {
            hex[out++] = '-'
        }
        val v = bytes[i].toInt() and 0xFF
        hex[out++] = digits[v ushr 4]
        hex[out++] = digits[v and 0x0F]
    }
    return hex.concatToString()
}

/**
 * 平台无关设备描述快照，供业务数据层读取设备信息，
 * 避免直接耦合 `android.os.Build` / `UIDevice` / 鸿蒙 `deviceInfo`。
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

expect fun defaultPlatformDeviceProfile(): DeviceProfile

/**
 * 设备描述桥接入口：默认回落到当前平台的 [defaultPlatformDeviceProfile]，
 * 宿主（如 Android `MyApplication`）可在启动期注册更精确的原生实现。
 */
object DeviceProfileProvider {
    @Volatile
    private var overrideProvider: (() -> DeviceProfile)? = null

    fun install(provider: () -> DeviceProfile) {
        overrideProvider = provider
    }

    fun reset() {
        overrideProvider = null
    }

    fun current(): DeviceProfile = overrideProvider?.invoke() ?: defaultPlatformDeviceProfile()
}
