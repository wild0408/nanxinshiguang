package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.platform.DeviceProfileProvider
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * 门户多因素设备指纹工具（对齐官方 `common-header.js` 32 位大写 MD5 规则）。
 * 由 [PortalNativeBinder] 与 [AndroidPortalSession] 共用，确保绑定与日常刷会话共享同一信任设备标识。
 */
internal object PortalDeviceFingerprint {
    const val COOKIE_NAME = BFP_COOKIE_NAME
    const val BFP_INFO_URL = IDS_BFP_INFO_URL

    private val cached: String by lazy {
        val device = DeviceProfileProvider.current()
        val seed = listOf(
            "shiguang-nuist-bfp",
            device.manufacturer,
            device.brand,
            device.model,
            device.device,
            device.board,
            device.hardware,
            device.fingerprint,
        ).joinToString("|")
        val digest = MessageDigest.getInstance("MD5").digest(seed.toByteArray(StandardCharsets.UTF_8))
        digest.joinToString("") { "%02X".format(it) }
    }

    fun compute(): String = cached
}

/**
 * 金智 IDS 5.x 密码 AES-128-CBC 加密器（与 `encrypt.js` 保持一致）。
 * 明文仅在内存中即时加密，绝不记录日志或落盘。
 */
internal object IdsPasswordEncryptor {
    private const val CHARS = "ABCDEFGHJKMNPQRSTWXYZabcdefhijkmnprstwxyz2345678"
    private val random = SecureRandom()

    fun randomString(length: Int): String = buildString(length) {
        repeat(length) {
            append(CHARS[random.nextInt(CHARS.length)])
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun encrypt(password: String, salt: String): String {
        val cleanSalt = salt.trim()
        if (cleanSalt.isEmpty()) return password
        val ivStr = randomString(16)
        val plain = (randomString(64) + password).toByteArray(StandardCharsets.UTF_8)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(cleanSalt.toByteArray(StandardCharsets.UTF_8), "AES"),
            IvParameterSpec(ivStr.toByteArray(StandardCharsets.UTF_8)),
        )
        return Base64.Default.encode(cipher.doFinal(plain))
    }
}

/**
 * 极简 CBOR 编码器（用于生成 WebAuthn COSE ES256 公钥与 attestationObject）。
 */
internal object MinimalCborEncoder {
    private fun head(majorType: Int, length: Int): ByteArray =
        if (length < 24) byteArrayOf(((majorType shl 5) or length).toByte())
        else byteArrayOf(((majorType shl 5) or 24).toByte(), (length and 0xFF).toByte())

    fun encodeInt(value: Int): ByteArray =
        if (value >= 0) head(0, value) else head(1, -1 - value)

    fun encodeBytes(bytes: ByteArray): ByteArray = head(2, bytes.size) + bytes

    fun encodeText(text: String): ByteArray {
        val b = text.toByteArray(StandardCharsets.UTF_8)
        return head(3, b.size) + b
    }

    fun encodeMap(entries: List<Pair<ByteArray, ByteArray>>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(head(5, entries.size))
        entries.forEach { (k, v) ->
            out.write(k)
            out.write(v)
        }
        return out.toByteArray()
    }
}

/** 原生 WebAuthn Passkey 注册生成的密钥与 Attestation 载荷。 */
internal data class WebAuthnAttestationMaterial(
    val credentialIdB64Url: String,
    val privateKeyPkcs8Pem: String,
    val attestationObjectB64Url: String,
    val clientDataJsonB64Url: String,
)

/**
 * WebAuthn ES256 (P-256) 密钥生成、COSE/CBOR Attestation 构造与编码工具。
 */
internal object PortalWebAuthnCrypto {
    fun createRegistrationAttestation(
        rpId: String,
        challengeRaw: String,
    ): WebAuthnAttestationMaterial {
        val challengeBytes = base64UrlDecode(challengeRaw)
        val challengeB64Url = base64UrlEncode(challengeBytes)

        // 生成 P-256 密钥对
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        val kp = kpg.generateKeyPair()
        val pub = kp.public as ECPublicKey
        val x = toFixed32(pub.w.affineX.toByteArray())
        val y = toFixed32(pub.w.affineY.toByteArray())
        val privPem = buildPem("PRIVATE KEY", kp.private.encoded)

        val credId = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val credIdB64Url = base64UrlEncode(credId)

        val coseKey = MinimalCborEncoder.encodeMap(
            listOf(
                MinimalCborEncoder.encodeInt(1) to MinimalCborEncoder.encodeInt(2),
                MinimalCborEncoder.encodeInt(3) to MinimalCborEncoder.encodeInt(-7),
                MinimalCborEncoder.encodeInt(-1) to MinimalCborEncoder.encodeInt(1),
                MinimalCborEncoder.encodeInt(-2) to MinimalCborEncoder.encodeBytes(x),
                MinimalCborEncoder.encodeInt(-3) to MinimalCborEncoder.encodeBytes(y),
            ),
        )
        val rpIdHash = MessageDigest.getInstance("SHA-256").digest(rpId.toByteArray(StandardCharsets.UTF_8))
        val authData = ByteArrayOutputStream().apply {
            write(rpIdHash)
            write(byteArrayOf(0x41)) // UP + AT
            write(ByteArray(4)) // signCount
            write(ByteArray(16)) // AAGUID
            write(byteArrayOf(((credId.size ushr 8) and 0xFF).toByte(), (credId.size and 0xFF).toByte()))
            write(credId)
            write(coseKey)
        }.toByteArray()

        val attestationObject = MinimalCborEncoder.encodeMap(
            listOf(
                MinimalCborEncoder.encodeText("fmt") to MinimalCborEncoder.encodeText("none"),
                MinimalCborEncoder.encodeText("attStmt") to MinimalCborEncoder.encodeMap(emptyList()),
                MinimalCborEncoder.encodeText("authData") to MinimalCborEncoder.encodeBytes(authData),
            ),
        )
        val clientDataJson =
            """{"type":"webauthn.create","challenge":"$challengeB64Url","origin":"https://$rpId","crossOrigin":false}"""
                .toByteArray(StandardCharsets.UTF_8)

        return WebAuthnAttestationMaterial(
            credentialIdB64Url = credIdB64Url,
            privateKeyPkcs8Pem = privPem,
            attestationObjectB64Url = base64UrlEncode(attestationObject),
            clientDataJsonB64Url = base64UrlEncode(clientDataJson),
        )
    }

    fun randomNonce(): String = SecureRandom().nextDouble().toString()

    fun toFixed32(raw: ByteArray): ByteArray = when {
        raw.size == 32 -> raw
        raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size)
        else -> ByteArray(32 - raw.size) + raw
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun base64UrlEncode(bytes: ByteArray): String =
        Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)

    @OptIn(ExperimentalEncodingApi::class)
    fun base64UrlDecode(str: String): ByteArray =
        Base64.UrlSafe.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(str.trim())

    @OptIn(ExperimentalEncodingApi::class)
    fun buildPem(label: String, der: ByteArray): String {
        val b64 = Base64.Default.encode(der)
        val lines = b64.chunked(64).joinToString("\n")
        return "-----BEGIN $label-----\n$lines\n-----END $label-----"
    }
}
