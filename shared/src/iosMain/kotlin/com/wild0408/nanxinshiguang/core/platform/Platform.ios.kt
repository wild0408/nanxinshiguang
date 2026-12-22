package com.wild0408.nanxinshiguang.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import platform.CoreCrypto.CCCrypt
import platform.CoreCrypto.kCCAlgorithmAES
import platform.CoreCrypto.kCCBlockSizeAES128
import platform.CoreCrypto.kCCDecrypt
import platform.CoreCrypto.kCCEncrypt
import platform.CoreCrypto.kCCOptionPKCS7Padding
import platform.CoreCrypto.kCCSuccess
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIDevice
import platform.posix.size_tVar

actual fun currentPlatformKind(): PlatformKind = PlatformKind.IOS

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual val platformIoDispatcher: CoroutineDispatcher = Dispatchers.Default

@OptIn(ExperimentalForeignApi::class)
actual fun aes128CbcEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray =
    runAesCbc(kCCEncrypt, key, iv, plaintext)

@OptIn(ExperimentalForeignApi::class)
actual fun aes128CbcDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray =
    runAesCbc(kCCDecrypt, key, iv, ciphertext)

@OptIn(ExperimentalForeignApi::class)
private fun runAesCbc(
    operation: UInt,
    key: ByteArray,
    iv: ByteArray,
    input: ByteArray,
): ByteArray = memScoped {
    val outBuffer = ByteArray(input.size + kCCBlockSizeAES128.toInt())
    val outMoved = alloc<size_tVar>()
    val status = key.usePinned { keyPin ->
        iv.usePinned { ivPin ->
            input.usePinned { inPin ->
                outBuffer.usePinned { outPin ->
                    CCCrypt(
                        op = operation,
                        alg = kCCAlgorithmAES,
                        options = kCCOptionPKCS7Padding,
                        key = keyPin.addressOf(0),
                        keyLength = key.size.toULong(),
                        iv = ivPin.addressOf(0),
                        dataIn = if (input.isEmpty()) null else inPin.addressOf(0),
                        dataInLength = input.size.toULong(),
                        dataOut = outPin.addressOf(0),
                        dataOutAvailable = outBuffer.size.toULong(),
                        dataOutMoved = outMoved.ptr,
                    )
                }
            }
        }
    }
    check(status == kCCSuccess) { "CommonCrypto AES-128-CBC failed with status=$status" }
    outBuffer.copyOf(outMoved.value.toInt())
}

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
