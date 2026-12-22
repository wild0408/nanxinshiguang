package com.wild0408.nanxinshiguang.core.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

actual fun currentPlatformKind(): PlatformKind =
    if (System.getProperty("java.vm.name")?.contains("Dalvik", ignoreCase = true) == true) {
        PlatformKind.ANDROID
    } else {
        PlatformKind.JVM
    }

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual val platformIoDispatcher: CoroutineDispatcher = Dispatchers.IO

actual fun aes128CbcEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray {
    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
    return cipher.doFinal(plaintext)
}

actual fun aes128CbcDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray {
    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
    return cipher.doFinal(ciphertext)
}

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
