package com.wild0408.nanxinshiguang.core.security

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private val jvmSecureRandom = SecureRandom()

actual fun secureRandomBytes(size: Int): ByteArray =
    ByteArray(size).also { jvmSecureRandom.nextBytes(it) }

actual fun sha256(data: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(data)

actual fun md5HexUpper(data: ByteArray): String =
    MessageDigest.getInstance("MD5")
        .digest(data)
        .joinToString("") { "%02X".format(it) }

actual fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
    return cipher.doFinal(plaintext)
}

actual fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray): ByteArray {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
    return cipher.doFinal(ciphertextWithTag)
}

actual fun pbkdf2HmacSha256(
    password: String,
    salt: ByteArray,
    iterations: Int,
    keyBits: Int,
): ByteArray {
    val spec = PBEKeySpec(password.toCharArray(), salt, iterations, keyBits)
    return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
}

actual fun generateEcP256KeyPair(): EcP256KeyPair {
    val kpg = KeyPairGenerator.getInstance("EC")
    kpg.initialize(ECGenParameterSpec("secp256r1"))
    val kp = kpg.generateKeyPair()
    val pub = kp.public as ECPublicKey
    return EcP256KeyPair(
        publicX = toFixed32(pub.w.affineX.toByteArray()),
        publicY = toFixed32(pub.w.affineY.toByteArray()),
        privateKeyPkcs8Der = kp.private.encoded,
    )
}

actual fun ecdsaSha256Sign(privateKeyPkcs8Der: ByteArray, data: ByteArray): ByteArray {
    val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(privateKeyPkcs8Der))
    return Signature.getInstance("SHA256withECDSA").apply {
        initSign(key)
        update(data)
    }.sign()
}

private fun toFixed32(raw: ByteArray): ByteArray = when {
    raw.size == 32 -> raw
    raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size)
    else -> ByteArray(32 - raw.size) + raw
}
