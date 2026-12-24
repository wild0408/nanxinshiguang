import CryptoKit
import Foundation
import Security
import NanxinUiShared

/// iOS 宿主密码学桥接注册入口。
///
/// 通过 `MainViewControllerKt.installIosSecurityHostBridge(...)` 向共享 KMP 层 `IosSecurityBridge`
/// 注入四个 delegate（AES-GCM 加解密、P-256 密钥生成、ECDSA 签名），实现与 Android/JVM
/// `PlatformCrypto.jvm.kt` 的字节级互通：
/// - AES-GCM：128-bit Tag，密文布局严格为 `ciphertext || tag(16B)`（不含 nonce）；
/// - P-256：公钥 X/Y 各为固定 32 字节大端无符号坐标；私钥输出标准 PKCS#8 DER；
/// - ECDSA：使用 SHA-256 摘要，输出 ASN.1 DER 编码的 `(r, s)` 签名（对应 JCA `SHA256withECDSA`）。
///
/// 失败策略：所有 Swift 闭包均在内部捕获错误并返回空 `KotlinByteArray`（或空的密钥材料），
/// 由 Kotlin 侧 `PlatformCrypto.ios.kt` 校验后抛出可捕获异常，绝不让错误穿透 Swift 闭包导致 App 崩溃。
///
/// 注意：当前仓库在 Windows 环境开发，本文件尚未在 macOS/Xcode 实际编译验证；
/// 需在 macOS 上通过 `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true`
/// 以及后续解锁 `:ui-shared` 后的 Xcode 构建验证 Swift 导入符号与桥接行为。
enum IosSecurityBridgeRegistration {
/// 在 `iOSApp.init()` 中、`MainViewControllerKt.initializeIosPlatform(...)` 之前调用一次。
    static func register() {
        MainViewControllerKt.installIosSecurityHostBridge(
            aesGcmEncrypt: { key, iv, plaintext in
                KotlinByteArray.from(
                    data: IosSecurityBridgeCrypto.aesGcmEncrypt(
                        key: key.toData(),
                        iv: iv.toData(),
                        plaintext: plaintext.toData()
                    )
                )
            },
            aesGcmDecrypt: { key, iv, ciphertextWithTag in
                KotlinByteArray.from(
                    data: IosSecurityBridgeCrypto.aesGcmDecrypt(
                        key: key.toData(),
                        iv: iv.toData(),
                        ciphertextWithTag: ciphertextWithTag.toData()
                    )
                )
            },
            generateEcP256: {
                IosSecurityBridgeCrypto.generateEcP256KeyPair()
            },
            ecdsaSign: { privateKeyPkcs8Der, data in
                KotlinByteArray.from(
                    data: IosSecurityBridgeCrypto.ecdsaSha256Sign(
                        privateKeyPkcs8Der: privateKeyPkcs8Der.toData(),
                        data: data.toData()
                    )
                )
            }
        )
    }
}

// MARK: - KotlinByteArray <-> Foundation.Data 转换

private extension KotlinByteArray {
    /// 将 Swift `Data` 拷贝为 Kotlin/Native 导出的 `KotlinByteArray`（对应 Kotlin `ByteArray`）。
    /// 失败结果约定为 `size == 0` 的空数组。
    static func from(data: Data) -> KotlinByteArray {
        let result = KotlinByteArray(size: Int32(data.count))
        data.withUnsafeBytes { rawBuffer in
            for (offset, byte) in rawBuffer.enumerated() {
                result.set(index: Int32(offset), value: Int8(bitPattern: byte))
            }
        }
        return result
    }

    /// 将 `KotlinByteArray` 拷贝为 Swift `Data`。
    func toData() -> Data {
        let count = Int(size)
        guard count > 0 else { return Data() }
        var bytes = [UInt8](repeating: 0, count: count)
        for index in 0..<count {
            bytes[index] = UInt8(bitPattern: get(index: Int32(index)))
        }
        return Data(bytes)
    }
}

// MARK: - CryptoKit 实现

private enum IosSecurityBridgeCrypto {
    private static let gcmTagLength = 16
    private static let p256CoordinateLength = 32

    // MARK: AES-GCM

    /// AES-GCM 加密（CryptoKit 固定 128-bit Tag），返回 `ciphertext || tag(16B)`。
    /// 对应 JVM `Cipher.getInstance("AES/GCM/NoPadding")` 的输出布局（不含 nonce）。
    static func aesGcmEncrypt(key: Data, iv: Data, plaintext: Data) -> Data {
        guard [16, 24, 32].contains(key.count) else {
            NSLog("[IosSecurityBridge] AES-GCM encrypt rejected invalid key length: \(key.count)")
            return Data()
        }
        do {
            let symmetricKey = SymmetricKey(data: key)
            // Nonce 直接复用调用方传入的 IV（业务层统一使用 12 字节随机 IV）。
            let nonce = try AES.GCM.Nonce(data: iv)
            let sealedBox = try AES.GCM.seal(plaintext, using: symmetricKey, nonce: nonce)
            return sealedBox.ciphertext + sealedBox.tag
        } catch {
            NSLog("[IosSecurityBridge] AES-GCM encrypt failed: \(error)")
            return Data()
        }
    }

    /// AES-GCM 解密，输入布局 `ciphertext || tag(16B)`；认证失败或参数非法时返回空 Data。
    static func aesGcmDecrypt(key: Data, iv: Data, ciphertextWithTag: Data) -> Data {
        guard [16, 24, 32].contains(key.count) else {
            NSLog("[IosSecurityBridge] AES-GCM decrypt rejected invalid key length: \(key.count)")
            return Data()
        }
        guard ciphertextWithTag.count >= gcmTagLength else {
            NSLog("[IosSecurityBridge] AES-GCM decrypt rejected truncated ciphertext: \(ciphertextWithTag.count)")
            return Data()
        }
        let ciphertext = Data(ciphertextWithTag.prefix(ciphertextWithTag.count - gcmTagLength))
        let tag = Data(ciphertextWithTag.suffix(gcmTagLength))
        do {
            let symmetricKey = SymmetricKey(data: key)
            let nonce = try AES.GCM.Nonce(data: iv)
            let sealedBox = try AES.GCM.SealedBox(nonce: nonce, ciphertext: ciphertext, tag: tag)
            return try AES.GCM.open(sealedBox, using: symmetricKey)
        } catch {
            NSLog("[IosSecurityBridge] AES-GCM decrypt failed: \(error)")
            return Data()
        }
    }

    // MARK: P-256 密钥生成

    /// 生成 P-256（secp256r1）密钥对：
    /// - 公钥 X/Y 固定 32 字节（CryptoKit x9.63 非压缩点 `0x04 || X || Y` 切片）；
    /// - 私钥输出标准 PKCS#8 DER（见 `buildPkcs8Der`），可被 JVM/Android `KeyFactory.getInstance("EC")` 解析。
    static func generateEcP256KeyPair() -> IosKeyPairBytes {
        let privateKey = generateP256PrivateKey()
        let scalar = privateKey.rawRepresentation // 32 字节大端私钥标量
        let uncompressed = privateKey.publicKey.x963Representation // 0x04 || X(32) || Y(32)
        let uncompressedBytes = [UInt8](uncompressed)
        // CryptoKit 的 x9.63 坐标为定长大端 32 字节（天然保留前导零），无需像 JVM BigInteger 那样补零；
        // 下方 guard 仍强制校验前缀与长度，避免上游表示变化时静默产出错误密钥。
        guard scalar.count == p256CoordinateLength,
              uncompressedBytes.count == 1 + 2 * p256CoordinateLength,
              uncompressedBytes.first == 0x04 else {
            // 理论上不可达（CryptoKit P-256 固定编码长度）；返回空材料由 Kotlin 侧校验并抛错，
            // 避免因 ObjC 闭包返回类型非空而被迫返回无效密钥造成静默错误。
            NSLog("[IosSecurityBridge] P-256 key generation produced unexpected representation sizes")
            return IosKeyPairBytes(
                publicX: KotlinByteArray(size: 0),
                publicY: KotlinByteArray(size: 0),
                privateKeyPkcs8Der: KotlinByteArray(size: 0)
            )
        }
        let x = Data(uncompressedBytes[1..<(1 + p256CoordinateLength)])
        let y = Data(uncompressedBytes[(1 + p256CoordinateLength)..<(1 + 2 * p256CoordinateLength)])
        let pkcs8 = buildPkcs8Der(
            privateScalar: scalar,
            publicKeyUncompressed: Data(uncompressedBytes)
        )
        return IosKeyPairBytes(
            publicX: KotlinByteArray.from(data: x),
            publicY: KotlinByteArray.from(data: y),
            privateKeyPkcs8Der: KotlinByteArray.from(data: pkcs8)
        )
    }

    /// 使用 Security.framework 的 `SecRandomCopyBytes` 生成 32 字节随机标量，
    /// 交由 CryptoKit 校验其落在 P-256 合法标量范围 [1, n-1]；极端情况下回退到 CryptoKit 内置生成器。
    private static func generateP256PrivateKey() -> P256.Signing.PrivateKey {
        for _ in 0..<8 {
            var bytes = [UInt8](repeating: 0, count: p256CoordinateLength)
            let status = bytes.withUnsafeMutableBytes { buffer -> OSStatus in
                guard let baseAddress = buffer.baseAddress else { return errSecParam }
                return SecRandomCopyBytes(kSecRandomDefault, buffer.count, baseAddress)
            }
            if status == errSecSuccess,
               let key = try? P256.Signing.PrivateKey(rawRepresentation: Data(bytes)) {
                return key
            }
        }
        return P256.Signing.PrivateKey()
    }

    /// 构造 P-256 私钥 PKCS#8 DER（RFC 5208 PrivateKeyInfo 包裹 RFC 5915 SEC1 ECPrivateKey）：
    ///
    /// ```
    /// SEQUENCE {
    ///   INTEGER 0
    ///   SEQUENCE {                                  -- AlgorithmIdentifier
    ///     OID id-ecPublicKey (1.2.840.10045.2.1)
    ///     OID prime256v1     (1.2.840.10045.3.1.7)
    ///   }
    ///   OCTET STRING {                              -- SEC1 ECPrivateKey
    ///     SEQUENCE {
    ///       INTEGER 1
    ///       OCTET STRING privateScalar (32B)
    ///       [0] EXPLICIT OID prime256v1             -- parameters（Optional）
    ///       [1] EXPLICIT BIT STRING (0x00 || 0x04 || X || Y) -- publicKey（Optional）
    ///     }
    ///   }
    /// }
    /// ```
    ///
    /// 与 OpenSSL / JVM SunEC / Android Conscrypt 常见编码结构一致；同时给出外层与内层曲线参数，
    /// 且附带非压缩公钥，最大化跨端 `KeyFactory` 解析兼容性。
    private static func buildPkcs8Der(privateScalar: Data, publicKeyUncompressed: Data) -> Data {
        let prime256v1OidBytes: [UInt8] = [0x2A, 0x86, 0x48, 0xCE, 0x3D, 0x03, 0x01, 0x07]
        let ecPublicKeyOidBytes: [UInt8] = [0x2A, 0x86, 0x48, 0xCE, 0x3D, 0x02, 0x01]

        let ecPrivateKey = Der.sequence(
            Der.integer(1)
                + Der.octetString(privateScalar)
                + Der.explicit(tag: 0xA0, content: Der.oid(prime256v1OidBytes))
                + Der.explicit(
                    tag: 0xA1,
                    content: Der.bitString(Data([0x00]) + publicKeyUncompressed)
                )
        )
        let algorithmIdentifier = Der.sequence(
            Der.oid(ecPublicKeyOidBytes) + Der.oid(prime256v1OidBytes)
        )
        return Der.sequence(
            Der.integer(0)
                + algorithmIdentifier
                + Der.octetString(ecPrivateKey)
        )
    }

    // MARK: ECDSA SHA-256 签名

    /// 解析 PKCS#8 DER 私钥（兼容 Android/JVM 生成的结构，含可选 `[0] parameters` 与 `[1] publicKey`），
    /// 使用 SHA-256 对 `data` 做 ECDSA 签名并输出 ASN.1 DER 编码签名（与 JCA `SHA256withECDSA` 一致）。
    static func ecdsaSha256Sign(privateKeyPkcs8Der: Data, data: Data) -> Data {
        do {
            let scalar = try extractP256PrivateScalar(fromPkcs8: privateKeyPkcs8Der)
            let privateKey = try P256.Signing.PrivateKey(rawRepresentation: scalar)
            // CryptoKit 的 `signature(for: Data)` 内部先计算 SHA-256 再做 ECDSA。
            let signature = try privateKey.signature(for: data)
            // `derRepresentation` 是标准 ASN.1 DER `SEQUENCE { INTEGER r, INTEGER s }`，
            // 与 JVM/Android `Signature.getInstance("SHA256withECDSA")` 输出格式一致。
            return signature.derRepresentation
        } catch {
            NSLog("[IosSecurityBridge] ECDSA SHA-256 sign failed: \(error)")
            return Data()
        }
    }

    /// 从 PKCS#8 DER 中提取并规范化 32 字节大端 P-256 私钥标量。
    private static func extractP256PrivateScalar(fromPkcs8 der: Data) throws -> Data {
        var outerReader = DerReader(der)
        guard let outer = outerReader.readTLV(), outer.tag == 0x30, outerReader.isAtEnd else {
            throw IosSecurityBridgeError.invalidPkcs8("invalid outer SEQUENCE or trailing bytes")
        }
        var infoReader = DerReader(Data(outer.content))
        guard let version = infoReader.readTLV(), version.tag == 0x02 else {
            throw IosSecurityBridgeError.invalidPkcs8("missing version INTEGER")
        }
        guard let algorithm = infoReader.readTLV(),
              algorithm.tag == 0x30,
              isP256AlgorithmIdentifier(algorithm.content) else {
            throw IosSecurityBridgeError.invalidPkcs8(
                "unsupported AlgorithmIdentifier; expected id-ecPublicKey / prime256v1"
            )
        }
        guard let privateKeyOctets = infoReader.readTLV(), privateKeyOctets.tag == 0x04 else {
            throw IosSecurityBridgeError.invalidPkcs8("missing privateKey OCTET STRING")
        }
        // 标准 PKCS#8 允许在 privateKey 后出现可选 attributes ([0] IMPLICIT SET)，但仅接受这一种尾部字段。
        if !infoReader.isAtEnd {
            guard let attributes = infoReader.readTLV(),
                  attributes.tag == 0xA0,
                  infoReader.isAtEnd else {
                throw IosSecurityBridgeError.invalidPkcs8("unexpected trailing fields in PrivateKeyInfo")
            }
        }

        // 标准结构：OCTET STRING 内容为 SEC1 ECPrivateKey DER。
        if let scalar = extractScalarFromEcPrivateKey(Data(privateKeyOctets.content)) {
            return scalar
        }
        // 兼容部分实现直接以原始 1~32 字节标量填充 OCTET STRING 的非标准变体。
        if let scalar = normalizePrivateScalar(Data(privateKeyOctets.content)) {
            return scalar
        }
        throw IosSecurityBridgeError.invalidPkcs8("unable to extract EC private scalar")
    }

    /// 校验 AlgorithmIdentifier 为 id-ecPublicKey + prime256v1（P-256），拒绝其他椭圆曲线私钥。
    private static func isP256AlgorithmIdentifier(_ content: [UInt8]) -> Bool {
        let ecPublicKeyOid: [UInt8] = [0x2A, 0x86, 0x48, 0xCE, 0x3D, 0x02, 0x01]
        let prime256v1Oid: [UInt8] = [0x2A, 0x86, 0x48, 0xCE, 0x3D, 0x03, 0x01, 0x07]
        var reader = DerReader(Data(content))
        guard let algOid = reader.readTLV(),
              algOid.tag == 0x06,
              algOid.content == ecPublicKeyOid else {
            return false
        }
        guard let curveOid = reader.readTLV(),
              curveOid.tag == 0x06,
              curveOid.content == prime256v1Oid,
              reader.isAtEnd else {
            return false
        }
        return true
    }

    /// 解析 RFC 5915 SEC1 ECPrivateKey：`SEQUENCE { version, privateKey, [0] params?, [1] publicKey? }`。
    /// 仅提取 `privateKey`，其余可选字段（无论是否存在/顺序如何）均忽略。
    private static func extractScalarFromEcPrivateKey(_ sec1Der: Data) -> Data? {
        var outerReader = DerReader(sec1Der)
        guard let sequence = outerReader.readTLV(), sequence.tag == 0x30 else {
            return nil
        }
        var reader = DerReader(Data(sequence.content))
        guard let version = reader.readTLV(), version.tag == 0x02, version.content == [0x01] else {
            return nil
        }
        guard let privateKey = reader.readTLV(), privateKey.tag == 0x04 else {
            return nil
        }
        return normalizePrivateScalar(Data(privateKey.content))
    }

    /// 将私钥标量规范化为固定 32 字节大端表示：
    /// 去掉多余前导 0x00（例如某些编码器补符号字节），不足 32 字节时左侧补零。
    private static func normalizePrivateScalar(_ raw: Data) -> Data? {
        var bytes = [UInt8](raw)
        while bytes.count > p256CoordinateLength && bytes.first == 0 {
            bytes.removeFirst()
        }
        guard !bytes.isEmpty, bytes.count <= p256CoordinateLength else {
            return nil
        }
        if bytes.count < p256CoordinateLength {
            bytes = [UInt8](repeating: 0, count: p256CoordinateLength - bytes.count) + bytes
        }
        return Data(bytes)
    }
}

// MARK: - 最小 DER 编码器

/// 极简 ASN.1 DER 编码工具，仅覆盖本文件构造 PKCS#8 所需的类型。
private enum Der {
    static func encodeLength(_ length: Int) -> Data {
        if length < 0x80 {
            return Data([UInt8(length)])
        }
        var value = length
        var bytes: [UInt8] = []
        while value > 0 {
            bytes.insert(UInt8(value & 0xFF), at: 0)
            value >>= 8
        }
        return Data([0x80 | UInt8(bytes.count)] + bytes)
    }

    static func tlv(tag: UInt8, content: Data) -> Data {
        var out = Data([tag])
        out.append(encodeLength(content.count))
        out.append(content)
        return out
    }

    static func sequence(_ content: Data) -> Data {
        tlv(tag: 0x30, content: content)
    }

    static func integer(_ value: UInt8) -> Data {
        tlv(tag: 0x02, content: Data([value]))
    }

    static func octetString(_ content: Data) -> Data {
        tlv(tag: 0x04, content: content)
    }

    static func bitString(_ content: Data) -> Data {
        tlv(tag: 0x03, content: content)
    }

    static func oid(_ valueBytes: [UInt8]) -> Data {
        tlv(tag: 0x06, content: Data(valueBytes))
    }

    static func explicit(tag: UInt8, content: Data) -> Data {
        tlv(tag: tag, content: content)
    }
}

// MARK: - 最小 DER 解析器

/// 极简 ASN.1 DER 读取器：支持单字节 tag、短/长格式长度；对越界与不定长输入防御性返回 nil。
private struct DerReader {
    private let bytes: [UInt8]
    private var offset: Int

    init(_ data: Data) {
        self.bytes = [UInt8](data)
        self.offset = 0
    }

    var isAtEnd: Bool {
        offset >= bytes.count
    }

    mutating func readTLV() -> (tag: UInt8, content: [UInt8])? {
        guard offset < bytes.count else { return nil }
        let tag = bytes[offset]
        offset += 1
        // 本模块涉及的 PKCS#8/SEC1 结构均为单字节 tag；拒绝高 tag 编号形式（0x1F）。
        guard tag & 0x1F != 0x1F else { return nil }
        guard offset < bytes.count else { return nil }
        let firstLengthByte = bytes[offset]
        offset += 1
        var length = 0
        if firstLengthByte & 0x80 == 0 {
            length = Int(firstLengthByte)
        } else {
            let lengthByteCount = Int(firstLengthByte & 0x7F)
            // 拒绝不定长（0x80）与超长长度字段，防止恶意输入导致越界或大内存分配。
            guard lengthByteCount > 0,
                  lengthByteCount <= 4,
                  offset + lengthByteCount <= bytes.count else {
                return nil
            }
            for _ in 0..<lengthByteCount {
                length = (length << 8) | Int(bytes[offset])
                offset += 1
            }
        }
        guard length >= 0, offset + length <= bytes.count else {
            return nil
        }
        let content = Array(bytes[offset..<(offset + length)])
        offset += length
        return (tag, content)
    }
}

private enum IosSecurityBridgeError: Error, CustomStringConvertible {
    case invalidPkcs8(String)

    var description: String {
        switch self {
        case .invalidPkcs8(let reason):
            return "Invalid PKCS#8 EC private key: \(reason)"
        }
    }
}
