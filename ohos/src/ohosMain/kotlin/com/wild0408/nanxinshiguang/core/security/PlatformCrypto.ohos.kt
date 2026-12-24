package com.wild0408.nanxinshiguang.core.security

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CValuesRef
import kotlinx.cinterop.invoke
import cnames.structs.OH_CryptoAsymKeyGenerator
import cnames.structs.OH_CryptoDigest
import cnames.structs.OH_CryptoKdf
import cnames.structs.OH_CryptoKdfParams
import cnames.structs.OH_CryptoKeyPair
import cnames.structs.OH_CryptoPrivKey
import cnames.structs.OH_CryptoSign
import cnames.structs.OH_CryptoSymCipher
import cnames.structs.OH_CryptoSymCipherParams
import cnames.structs.OH_CryptoSymKey
import cnames.structs.OH_CryptoSymKeyGenerator
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.cstr
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.value
import platform.ohcrypto.CRYPTO_DER
import platform.ohcrypto.CRYPTO_ECC_PK_X_DATABLOB
import platform.ohcrypto.CRYPTO_ECC_PK_Y_DATABLOB
import platform.ohcrypto.CRYPTO_ENCRYPT_MODE
import platform.ohcrypto.CRYPTO_DECRYPT_MODE
import platform.ohcrypto.CRYPTO_IV_DATABLOB
import platform.ohcrypto.CRYPTO_KDF_ITER_COUNT_INT
import platform.ohcrypto.CRYPTO_KDF_KEY_DATABLOB
import platform.ohcrypto.CRYPTO_KDF_SALT_DATABLOB
import platform.ohcrypto.CRYPTO_SUCCESS
import platform.ohcrypto.CRYPTO_TAG_DATABLOB
import platform.ohcrypto.Crypto_DataBlob
import platform.ohcrypto.OH_CryptoAsymKeyGenerator_Convert
import platform.ohcrypto.OH_CryptoAsymKeyGenerator_Create
import platform.ohcrypto.OH_CryptoAsymKeyGenerator_Destroy
import platform.ohcrypto.OH_CryptoAsymKeyGenerator_Generate
import platform.ohcrypto.OH_CryptoDigest_Create
import platform.ohcrypto.OH_CryptoDigest_Final
import platform.ohcrypto.OH_CryptoDigest_Update
import platform.ohcrypto.OH_Crypto_FreeDataBlob
import platform.ohcrypto.OH_CryptoKeyPair_Destroy
import platform.ohcrypto.OH_CryptoKeyPair_GetPubKey
import platform.ohcrypto.OH_CryptoPubKey_GetParam
import platform.ohcrypto.OH_CryptoSymCipherParams_Create
import platform.ohcrypto.OH_CryptoSymCipherParams_Destroy
import platform.ohcrypto.OH_CryptoSymCipherParams_SetParam
import platform.ohcrypto.OH_CryptoSymCipher_Final
import platform.ohcrypto.OH_CryptoSymCipher_Init
import platform.ohcrypto.OH_CryptoSymCipher_Create
import platform.ohcrypto.OH_CryptoSymCipher_Destroy
import platform.ohcrypto.OH_CryptoSymCipher_Update
import platform.ohcrypto.OH_CryptoSymKeyGenerator_Convert
import platform.ohcrypto.OH_CryptoSymKeyGenerator_Create
import platform.ohcrypto.OH_CryptoSymKeyGenerator_Destroy
import platform.ohcrypto.OH_CryptoSymKey_Destroy
import platform.ohcrypto.OH_DigestCrypto_Destroy
import platform.dlfcn.RTLD_NOW
import platform.dlfcn.dlopen
import platform.dlfcn.dlsym
import platform.posix.O_RDONLY
import platform.posix.close
import platform.posix.open
import platform.posix.read
import kotlin.experimental.ExperimentalNativeApi

/**
 * 鸿蒙原生加解密实现：直接调用 HarmonyOS CryptoArchitectureKit C API（`libohcrypto.so`），
 * 与 Android/JVM/iOS 保持字节级一致（AES-GCM 密文尾随 16 字节 Tag、ECDSA DER 签名、PKCS#8 私钥）。
 */
@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.withBlob(block: (Crypto_DataBlob) -> Unit) {
    if (isEmpty()) {
        byteArrayOf(0).usePinned { pinned ->
            memScoped {
                val blob = alloc<Crypto_DataBlob>()
                blob.data = pinned.addressOf(0).reinterpret()
                blob.len = 0uL
                block(blob)
            }
        }
        return
    }
    usePinned { pinned ->
        memScoped {
            val blob = alloc<Crypto_DataBlob>()
            blob.data = pinned.addressOf(0).reinterpret()
            blob.len = size.convert()
            block(blob)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun Crypto_DataBlob.copyAndFree(): ByteArray {
    val length = len.toInt()
    val bytes = if (length > 0 && data != null) data!!.readBytes(length) else ByteArray(0)
    OH_Crypto_FreeDataBlob(ptr)
    return bytes
}

@OptIn(ExperimentalForeignApi::class)
private fun checkCrypto(code: UInt, operation: String) {
    check(code == CRYPTO_SUCCESS) { "HarmonyOS crypto $operation failed: $code" }
}

/**
 * HarmonyOS API 20 才引入的 KDF / PKCS#8 私钥编码 / ECDSA 签名符号。
 * 若 libkn.so 在加载阶段直接依赖它们，API 17~19 设备会因符号缺失导致整个原生库加载失败
 * （表现为 ArkTS 侧 `nativeApi is undefined`）。改为运行时 dlopen/dlsym，旧系统仍可正常进入共享 UI，
 * 只有实际调用门户绑定/Passkey 加密时才提示需要 API 20+。
 */
@OptIn(ExperimentalForeignApi::class)
private object OhosCryptoApi20 {
    private val handle: COpaquePointer? by lazy {
        memScoped { dlopen("libohcrypto.so".cstr.ptr, RTLD_NOW) }
    }

    private fun resolve(name: String): COpaquePointer {
        val h = handle
        if (h != null) {
            memScoped {
                val symbol = dlsym(h, name.cstr.ptr)
                if (symbol != null) return symbol
            }
        }
        return memScoped { dlsym(null, name.cstr.ptr) }
            ?: error("当前 HarmonyOS 版本缺少 $name，门户绑定/Passkey 原生加密需要 HarmonyOS API 20+")
    }

    val kdfParamsCreate: CPointer<CFunction<(CPointer<ByteVar>?, CValuesRef<CPointerVar<OH_CryptoKdfParams>>?) -> UInt>> by lazy {
        resolve("OH_CryptoKdfParams_Create").reinterpret()
    }
    val kdfParamsSetParam: CPointer<CFunction<(COpaquePointer?, UInt, CValuesRef<Crypto_DataBlob>?) -> UInt>> by lazy {
        resolve("OH_CryptoKdfParams_SetParam").reinterpret()
    }
    val kdfParamsDestroy: CPointer<CFunction<(COpaquePointer?) -> Unit>> by lazy {
        resolve("OH_CryptoKdfParams_Destroy").reinterpret()
    }
    val kdfCreate: CPointer<CFunction<(CPointer<ByteVar>?, CValuesRef<CPointerVar<OH_CryptoKdf>>?) -> UInt>> by lazy {
        resolve("OH_CryptoKdf_Create").reinterpret()
    }
    val kdfDerive: CPointer<CFunction<(COpaquePointer?, COpaquePointer?, Int, CValuesRef<Crypto_DataBlob>?) -> UInt>> by lazy {
        resolve("OH_CryptoKdf_Derive").reinterpret()
    }
    val kdfDestroy: CPointer<CFunction<(COpaquePointer?) -> Unit>> by lazy {
        resolve("OH_CryptoKdf_Destroy").reinterpret()
    }
    val keyPairGetPrivKey: CPointer<CFunction<(COpaquePointer?) -> CPointer<OH_CryptoPrivKey>?>> by lazy {
        resolve("OH_CryptoKeyPair_GetPrivKey").reinterpret()
    }
    val privKeyEncode: CPointer<CFunction<(COpaquePointer?, UInt, CPointer<ByteVar>?, COpaquePointer?, CValuesRef<Crypto_DataBlob>?) -> UInt>> by lazy {
        resolve("OH_CryptoPrivKey_Encode").reinterpret()
    }
    val signCreate: CPointer<CFunction<(CPointer<ByteVar>?, CValuesRef<CPointerVar<OH_CryptoSign>>?) -> UInt>> by lazy {
        resolve("OH_CryptoSign_Create").reinterpret()
    }
    val signInit: CPointer<CFunction<(COpaquePointer?, COpaquePointer?) -> UInt>> by lazy {
        resolve("OH_CryptoSign_Init").reinterpret()
    }
    val signUpdate: CPointer<CFunction<(COpaquePointer?, CValuesRef<Crypto_DataBlob>?) -> UInt>> by lazy {
        resolve("OH_CryptoSign_Update").reinterpret()
    }
    val signFinal: CPointer<CFunction<(COpaquePointer?, CValuesRef<Crypto_DataBlob>?, CValuesRef<Crypto_DataBlob>?) -> UInt>> by lazy {
        resolve("OH_CryptoSign_Final").reinterpret()
    }
    val signDestroy: CPointer<CFunction<(COpaquePointer?) -> Unit>> by lazy {
        resolve("OH_CryptoSign_Destroy").reinterpret()
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun ohosDigest(algo: String, data: ByteArray): ByteArray = memScoped {
    val ctx = alloc<CPointerVar<OH_CryptoDigest>>()
    checkCrypto(OH_CryptoDigest_Create(algo.cstr.ptr, ctx.ptr), "digest create $algo")
    try {
        if (data.isNotEmpty()) {
            data.withBlob { blob -> checkCrypto(OH_CryptoDigest_Update(ctx.value, blob.ptr), "digest update") }
        }
        val out = alloc<Crypto_DataBlob>()
        checkCrypto(OH_CryptoDigest_Final(ctx.value, out.ptr), "digest final")
        out.copyAndFree()
    } finally {
        OH_DigestCrypto_Destroy(ctx.value)
    }
}

@OptIn(ExperimentalForeignApi::class)
actual fun secureRandomBytes(size: Int): ByteArray {
    if (size <= 0) return ByteArray(0)
    val out = ByteArray(size)
    val fd = memScoped { open("/dev/urandom".cstr.ptr, O_RDONLY) }
    check(fd >= 0) { "无法打开系统安全随机源 /dev/urandom" }
    try {
        out.usePinned { pinned ->
            var offset = 0
            while (offset < size) {
                val n = read(fd, pinned.addressOf(offset), (size - offset).convert())
                check(n > 0) { "读取系统安全随机数失败" }
                offset += n.toInt()
            }
        }
    } finally {
        close(fd)
    }
    return out
}

actual fun sha256(data: ByteArray): ByteArray = ohosDigest("SHA256", data)

actual fun md5HexUpper(data: ByteArray): String {
    val digest = ohosDigest("MD5", data)
    val hex = "0123456789ABCDEF"
    return buildString(digest.size * 2) {
        digest.forEach { b ->
            val v = b.toInt() and 0xFF
            append(hex[v ushr 4])
            append(hex[v and 0x0F])
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun ohosSymCipher(
    key: ByteArray,
    iv: ByteArray,
    input: ByteArray,
    algoName: String,
    cipherMode: UInt,
    tag: ByteArray? = null,
): ByteArray = memScoped {
    require(key.size == 16 || key.size == 32) { "unsupported AES key length ${key.size}" }
    val keyAlgo = if (key.size == 32) "AES256" else "AES128"
    val cipherAlgo = "$keyAlgo|$algoName|PKCS7"

    val gen = alloc<CPointerVar<OH_CryptoSymKeyGenerator>>()
    checkCrypto(OH_CryptoSymKeyGenerator_Create(keyAlgo.cstr.ptr, gen.ptr), "key generator create")
    val keyCtx = alloc<CPointerVar<OH_CryptoSymKey>>()
    try {
        key.withBlob { blob ->
            checkCrypto(OH_CryptoSymKeyGenerator_Convert(gen.value, blob.ptr, keyCtx.ptr), "key convert")
        }
        val cipher = alloc<CPointerVar<OH_CryptoSymCipher>>()
        checkCrypto(OH_CryptoSymCipher_Create(cipherAlgo.cstr.ptr, cipher.ptr), "cipher create")
        val params = alloc<CPointerVar<OH_CryptoSymCipherParams>>()
        checkCrypto(OH_CryptoSymCipherParams_Create(params.ptr), "cipher params create")
        try {
            iv.withBlob { blob ->
                checkCrypto(
                    OH_CryptoSymCipherParams_SetParam(params.value, CRYPTO_IV_DATABLOB, blob.ptr),
                    "cipher set iv",
                )
            }
            if (tag != null) {
                tag.withBlob { blob ->
                    checkCrypto(
                        OH_CryptoSymCipherParams_SetParam(params.value, CRYPTO_TAG_DATABLOB, blob.ptr),
                        "cipher set tag",
                    )
                }
            } else if (algoName == "GCM") {
                ByteArray(16).withBlob { blob ->
                    checkCrypto(
                        OH_CryptoSymCipherParams_SetParam(params.value, CRYPTO_TAG_DATABLOB, blob.ptr),
                        "cipher set zero tag",
                    )
                }
            }
            checkCrypto(
                OH_CryptoSymCipher_Init(cipher.value, cipherMode, keyCtx.value, params.value),
                "cipher init",
            )
            val outUpdate = alloc<Crypto_DataBlob>()
            if (input.isNotEmpty()) {
                input.withBlob { blob ->
                    checkCrypto(OH_CryptoSymCipher_Update(cipher.value, blob.ptr, outUpdate.ptr), "cipher update")
                }
            }
            val updated = if (input.isNotEmpty()) outUpdate.copyAndFree() else ByteArray(0)
            val outFinal = alloc<Crypto_DataBlob>()
            checkCrypto(OH_CryptoSymCipher_Final(cipher.value, null, outFinal.ptr), "cipher final")
            updated + outFinal.copyAndFree()
        } finally {
            OH_CryptoSymCipherParams_Destroy(params.value)
            OH_CryptoSymCipher_Destroy(cipher.value)
        }
    } finally {
        OH_CryptoSymKey_Destroy(keyCtx.value)
        OH_CryptoSymKeyGenerator_Destroy(gen.value)
    }
}

@OptIn(ExperimentalForeignApi::class)
internal fun ohosAesCbcEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray =
    ohosSymCipher(key, iv, plaintext, "CBC", CRYPTO_ENCRYPT_MODE)

@OptIn(ExperimentalForeignApi::class)
internal fun ohosAesCbcDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray =
    ohosSymCipher(key, iv, ciphertext, "CBC", CRYPTO_DECRYPT_MODE)

@OptIn(ExperimentalForeignApi::class)
actual fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray {
    val combined = ohosSymCipher(key, iv, plaintext, "GCM", CRYPTO_ENCRYPT_MODE)
    check(combined.size >= 16) { "HarmonyOS AES-GCM output missing auth tag" }
    return combined
}

@OptIn(ExperimentalForeignApi::class)
actual fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertextWithTag: ByteArray): ByteArray {
    check(ciphertextWithTag.size >= 16) { "AES-GCM ciphertext too short" }
    val ciphertext = ciphertextWithTag.copyOfRange(0, ciphertextWithTag.size - 16)
    val tag = ciphertextWithTag.copyOfRange(ciphertextWithTag.size - 16, ciphertextWithTag.size)
    return ohosSymCipher(key, iv, ciphertext, "GCM", CRYPTO_DECRYPT_MODE, tag = tag)
}

@OptIn(ExperimentalForeignApi::class)
actual fun pbkdf2HmacSha256(
    password: String,
    salt: ByteArray,
    iterations: Int,
    keyBits: Int,
): ByteArray = memScoped {
    require(iterations > 0 && keyBits > 0 && keyBits % 8 == 0) { "invalid PBKDF2 parameters" }
    val params = alloc<CPointerVar<OH_CryptoKdfParams>>()
    checkCrypto(OhosCryptoApi20.kdfParamsCreate.invoke("PBKDF2".cstr.ptr, params.ptr), "kdf params create")
    val kdf = alloc<CPointerVar<OH_CryptoKdf>>()
    try {
        val passwordBytes = password.encodeToByteArray()
        passwordBytes.withBlob { blob ->
            checkCrypto(
                OhosCryptoApi20.kdfParamsSetParam.invoke(params.value, CRYPTO_KDF_KEY_DATABLOB, blob.ptr),
                "kdf set password",
            )
        }
        salt.withBlob { blob ->
            checkCrypto(
                OhosCryptoApi20.kdfParamsSetParam.invoke(params.value, CRYPTO_KDF_SALT_DATABLOB, blob.ptr),
                "kdf set salt",
            )
        }
        val iterationsVar = alloc<kotlinx.cinterop.IntVar>()
        iterationsVar.value = iterations
        val iterationsBlob = alloc<Crypto_DataBlob>()
        iterationsBlob.data = iterationsVar.ptr.reinterpret()
        iterationsBlob.len = 4uL
        checkCrypto(
            OhosCryptoApi20.kdfParamsSetParam.invoke(params.value, CRYPTO_KDF_ITER_COUNT_INT, iterationsBlob.ptr),
            "kdf set iterations",
        )
        checkCrypto(OhosCryptoApi20.kdfCreate.invoke("PBKDF2|SHA256".cstr.ptr, kdf.ptr), "kdf create")
        val out = alloc<Crypto_DataBlob>()
        checkCrypto(OhosCryptoApi20.kdfDerive.invoke(kdf.value, params.value, keyBits / 8, out.ptr), "kdf derive")
        out.copyAndFree()
    } finally {
        OhosCryptoApi20.kdfDestroy.invoke(kdf.value)
        OhosCryptoApi20.kdfParamsDestroy.invoke(params.value)
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun fixed32(input: ByteArray): ByteArray = when {
    input.size == 32 -> input
    input.size > 32 -> input.copyOfRange(input.size - 32, input.size)
    else -> ByteArray(32 - input.size) + input
}

@OptIn(ExperimentalForeignApi::class)
actual fun generateEcP256KeyPair(): EcP256KeyPair = memScoped {
    val gen = alloc<CPointerVar<OH_CryptoAsymKeyGenerator>>()
    checkCrypto(OH_CryptoAsymKeyGenerator_Create("ECC256".cstr.ptr, gen.ptr), "asym keygen create")
    val keyPair = alloc<CPointerVar<OH_CryptoKeyPair>>()
    try {
        checkCrypto(OH_CryptoAsymKeyGenerator_Generate(gen.value, keyPair.ptr), "asym keygen generate")
        val pub = OH_CryptoKeyPair_GetPubKey(keyPair.value)
        val priv = OhosCryptoApi20.keyPairGetPrivKey.invoke(keyPair.value)
            ?: error("HarmonyOS keyPairGetPrivKey returned null")
        val xOut = alloc<Crypto_DataBlob>()
        val yOut = alloc<Crypto_DataBlob>()
        checkCrypto(OH_CryptoPubKey_GetParam(pub, CRYPTO_ECC_PK_X_DATABLOB, xOut.ptr), "get pub x")
        checkCrypto(OH_CryptoPubKey_GetParam(pub, CRYPTO_ECC_PK_Y_DATABLOB, yOut.ptr), "get pub y")
        val x = xOut.copyAndFree()
        val y = yOut.copyAndFree()
        val privOut = alloc<Crypto_DataBlob>()
        checkCrypto(
            OhosCryptoApi20.privKeyEncode.invoke(priv, CRYPTO_DER, "PKCS8".cstr.ptr, null, privOut.ptr),
            "encode pkcs8 private key",
        )
        val privDer = privOut.copyAndFree()
        check(x.isNotEmpty() && y.isNotEmpty() && privDer.isNotEmpty()) { "invalid P-256 key material" }
        EcP256KeyPair(
            publicX = fixed32(x),
            publicY = fixed32(y),
            privateKeyPkcs8Der = privDer,
        )
    } finally {
        OH_CryptoKeyPair_Destroy(keyPair.value)
        OH_CryptoAsymKeyGenerator_Destroy(gen.value)
    }
}

@OptIn(ExperimentalForeignApi::class)
actual fun ecdsaSha256Sign(privateKeyPkcs8Der: ByteArray, data: ByteArray): ByteArray = memScoped {
    val gen = alloc<CPointerVar<OH_CryptoAsymKeyGenerator>>()
    checkCrypto(OH_CryptoAsymKeyGenerator_Create("ECC256".cstr.ptr, gen.ptr), "asym keygen create")
    val keyPair = alloc<CPointerVar<OH_CryptoKeyPair>>()
    try {
        privateKeyPkcs8Der.withBlob { blob ->
            checkCrypto(
                OH_CryptoAsymKeyGenerator_Convert(gen.value, CRYPTO_DER, null, blob.ptr, keyPair.ptr),
                "convert private key",
            )
        }
        val priv = OhosCryptoApi20.keyPairGetPrivKey.invoke(keyPair.value)
            ?: error("HarmonyOS keyPairGetPrivKey returned null")
        val sign = alloc<CPointerVar<OH_CryptoSign>>()
        checkCrypto(OhosCryptoApi20.signCreate.invoke("ECC256|SHA256".cstr.ptr, sign.ptr), "sign create")
        try {
            checkCrypto(OhosCryptoApi20.signInit.invoke(sign.value, priv), "sign init")
            if (data.isNotEmpty()) {
                data.withBlob { blob ->
                    checkCrypto(OhosCryptoApi20.signUpdate.invoke(sign.value, blob.ptr), "sign update")
                }
            }
            val out = alloc<Crypto_DataBlob>()
            checkCrypto(OhosCryptoApi20.signFinal.invoke(sign.value, null, out.ptr), "sign final")
            val signature = out.copyAndFree()
            check(signature.isNotEmpty()) { "HarmonyOS ECDSA signature empty" }
            signature
        } finally {
            OhosCryptoApi20.signDestroy.invoke(sign.value)
        }
    } finally {
        OH_CryptoKeyPair_Destroy(keyPair.value)
        OH_CryptoAsymKeyGenerator_Destroy(gen.value)
    }
}

/**
 * 保留跨端桥接点对象以兼容既有初始化代码；鸿蒙原生实现已直接使用 CryptoArchitectureKit。
 */
object OhosSecurityBridge {
    var secureRandomBytesDelegate: ((Int) -> ByteArray)? = null
    var sha256Delegate: ((ByteArray) -> ByteArray)? = null
    var md5HexUpperDelegate: ((ByteArray) -> String)? = null
    var aesGcmEncryptDelegate: ((ByteArray, ByteArray, ByteArray) -> ByteArray)? = null
    var aesGcmDecryptDelegate: ((ByteArray, ByteArray, ByteArray) -> ByteArray)? = null
    var pbkdf2Delegate: ((String, ByteArray, Int, Int) -> ByteArray)? = null
    var generateEcP256Delegate: (() -> EcP256KeyPair)? = null
    var ecdsaSignDelegate: ((ByteArray, ByteArray) -> ByteArray)? = null
}
