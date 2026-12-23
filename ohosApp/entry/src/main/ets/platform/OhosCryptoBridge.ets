import { cryptoFramework } from '@kit.CryptoArchitectureKit';

/**
 * 南信拾光 HarmonyOS NEXT 加密桥接（ArkTS 侧实现）。
 *
 * 对齐 Kotlin/Native 侧两个桥接契约：
 * - `ohos/.../core/security/PlatformCrypto.ohos.kt` 的 `OhosSecurityBridge`（8 个委托）；
 * - `ohos/.../core/platform/Platform.ohos.kt` 的 `OhosCryptoBridge`（AES-128-CBC 加解密）。
 *
 * 设计约束：
 * 1. 所有能力均使用 `cryptoFramework` 的 **同步** API（API 12+ 的 `*Sync` / `getEncodedDer` /
 *    `getAsyKeySpec` / `convertKeySync`），因此本类静态方法同步返回 `Uint8Array` / `string`，
 *    与 Kotlin 侧同步函数类型 `(ByteArray) -> ByteArray` 一一对应，便于 N-API 直接同步调用。
 *    - `compatibleSdkVersion = 5.0.0(12)`，上述同步接口自 API 12 起可用；
 *    - 若后续需兼容 API 12 以下设备，需改用 Promise 版接口，并由 N-API 侧通过
 *      `napi_async_work` + `napi_threadsafe_function` 异步等待完成后再回到 Kotlin（当前不支持 < API 12）。
 * 2. 不做任何“假数据”降级：参数非法、算法不受支持或认证失败时直接抛错；
 *    仅在接口形态存在跨版本差异处（如 ECDSA 签名编码、ECC 公钥坐标读取）提供等价格式的安全回退。
 * 3. 当前 `.so` / N-API 胶水层尚未接入，本类的方法由未来 `libnanxin_ohos.so` 通过 N-API 注册为
 *    Kotlin 委托；类型转换约定见文件末尾注释与 `ohosApp/README.md`。
 */
export interface OhosEcP256KeyPair {
  /** 32 字节定长大端 X 坐标（P-256 / secp256r1）。 */
  publicX: Uint8Array;
  /** 32 字节定长大端 Y 坐标。 */
  publicY: Uint8Array;
  /** PKCS#8 DER 编码的 P-256 私钥。 */
  privateKeyPkcs8Der: Uint8Array;
}

interface AesKeyMaterial {
  algName: string;
  symKey: cryptoFramework.SymKey;
}

interface DerTlv {
  tag: number;
  valueOffset: number;
  length: number;
  nextOffset: number;
}

const AES_GCM_TAG_BYTES = 16;
const GCM_IV_MIN_BYTES = 1;
const GCM_IV_MAX_BYTES = 16;

function concatBytes(chunks: Uint8Array[]): Uint8Array {
  let total = 0;
  for (let i = 0; i < chunks.length; i++) {
    total += chunks[i].length;
  }
  const out = new Uint8Array(total);
  let offset = 0;
  for (let i = 0; i < chunks.length; i++) {
    out.set(chunks[i], offset);
    offset += chunks[i].length;
  }
  return out;
}

function bytesToUpperHex(bytes: Uint8Array): string {
  const table = '0123456789ABCDEF';
  let out = '';
  for (let i = 0; i < bytes.length; i++) {
    const value = bytes[i] & 0xFF;
    out += table.charAt((value >>> 4) & 0x0F);
    out += table.charAt(value & 0x0F);
  }
  return out;
}

function parseDerTlv(bytes: Uint8Array, offset: number): DerTlv {
  if (offset + 2 > bytes.length) {
    throw new Error('Invalid DER: truncated TLV header');
  }
  const tag = bytes[offset];
  let length = bytes[offset + 1];
  let headerLength = 2;
  if ((length & 0x80) !== 0) {
    const lengthBytes = length & 0x7F;
    if (lengthBytes === 0 || lengthBytes > 4 || offset + 2 + lengthBytes > bytes.length) {
      throw new Error('Invalid DER: unsupported length encoding');
    }
    length = 0;
    for (let i = 0; i < lengthBytes; i++) {
      length = length * 256 + bytes[offset + 2 + i];
    }
    headerLength = 2 + lengthBytes;
  }
  const valueOffset = offset + headerLength;
  if (valueOffset + length > bytes.length) {
    throw new Error('Invalid DER: value exceeds buffer length');
  }
  return {
    tag: tag,
    valueOffset: valueOffset,
    length: length,
    nextOffset: valueOffset + length,
  };
}

/**
 * 将 X.509 SubjectPublicKeyInfo DER 中的 ECC 未压缩公钥点（0x04 || X || Y）解析出来。
 * 用于 `getAsyKeySpec(ECC_PK_X_BN/ECC_PK_Y_BN)` 异常时的安全回退路径。
 */
function extractUncompressedEcPoint(spkiDer: Uint8Array): Uint8Array {
  const outer = parseDerTlv(spkiDer, 0);
  if (outer.tag !== 0x30 || outer.nextOffset !== spkiDer.length) {
    throw new Error('Invalid X.509 SubjectPublicKeyInfo: outer SEQUENCE mismatch');
  }
  const algorithm = parseDerTlv(spkiDer, outer.valueOffset);
  if (algorithm.tag !== 0x30) {
    throw new Error('Invalid X.509 SubjectPublicKeyInfo: AlgorithmIdentifier missing');
  }
  const subjectPublicKey = parseDerTlv(spkiDer, algorithm.nextOffset);
  if (subjectPublicKey.tag !== 0x03 || subjectPublicKey.length < 2) {
    throw new Error('Invalid X.509 SubjectPublicKeyInfo: BIT STRING missing');
  }
  const contentOffset = subjectPublicKey.valueOffset;
  // BIT STRING 首字节为未使用比特数，ECC 公钥固定为 0x00。
  if (spkiDer[contentOffset] !== 0x00) {
    throw new Error('Invalid X.509 SubjectPublicKeyInfo: unexpected BIT STRING padding');
  }
  const point = spkiDer.slice(contentOffset + 1, subjectPublicKey.nextOffset);
  if (point.length !== 65 || point[0] !== 0x04) {
    throw new Error(`Invalid uncompressed P-256 public point: length=${point.length}`);
  }
  return point;
}

/** 将非负 bigint 转为定长大端字节数组（P-256 坐标固定 32 字节）。 */
function bigintToFixedBytes(value: bigint, byteLength: number): Uint8Array {
  let hex = value.toString(16);
  if (hex.length > 0 && hex.charAt(0) === '-') {
    throw new Error('Unexpected negative bigint for unsigned coordinate');
  }
  if (hex.length >= 2 && hex.charAt(0) === '0' && (hex.charAt(1) === 'x' || hex.charAt(1) === 'X')) {
    hex = hex.substring(2);
  }
  const targetHexLength = byteLength * 2;
  if (hex.length > targetHexLength) {
    throw new Error(`Coordinate exceeds ${byteLength} bytes: hexLength=${hex.length}`);
  }
  while (hex.length < targetHexLength) {
    hex = '0' + hex;
  }
  const out = new Uint8Array(byteLength);
  for (let i = 0; i < byteLength; i++) {
    out[i] = parseInt(hex.substring(i * 2, i * 2 + 2), 16);
  }
  return out;
}

function encodeDerTlv(tag: number, value: Uint8Array): Uint8Array {
  let lengthBytes: number[];
  if (value.length < 0x80) {
    lengthBytes = [value.length];
  } else if (value.length <= 0xFF) {
    lengthBytes = [0x81, value.length];
  } else {
    lengthBytes = [0x82, (value.length >>> 8) & 0xFF, value.length & 0xFF];
  }
  const out = new Uint8Array(1 + lengthBytes.length + value.length);
  out[0] = tag;
  for (let i = 0; i < lengthBytes.length; i++) {
    out[1 + i] = lengthBytes[i];
  }
  out.set(value, 1 + lengthBytes.length);
  return out;
}

function encodeDerUnsignedInteger(fixedWidth: Uint8Array): Uint8Array {
  // 去掉前导 0，再按 DER 规则在最高位为 1 时补 0x00，避免被解释为负数。
  let start = 0;
  while (start < fixedWidth.length - 1 && fixedWidth[start] === 0) {
    start++;
  }
  const significant = fixedWidth.slice(start);
  const needsLeadingZero = (significant[0] & 0x80) !== 0;
  const value = new Uint8Array(significant.length + (needsLeadingZero ? 1 : 0));
  if (needsLeadingZero) {
    value[0] = 0x00;
    value.set(significant, 1);
  } else {
    value.set(significant, 0);
  }
  return encodeDerTlv(0x02, value);
}

/** 判断字节序列是否为合法 DER `SEQUENCE { INTEGER r, INTEGER s }` ECDSA 签名。 */
function isDerEcdsaSignature(signature: Uint8Array): boolean {
  try {
    const seq = parseDerTlv(signature, 0);
    if (seq.tag !== 0x30 || seq.nextOffset !== signature.length || seq.length < 8) {
      return false;
    }
    const r = parseDerTlv(signature, seq.valueOffset);
    if (r.tag !== 0x02 || r.length === 0) {
      return false;
    }
    const s = parseDerTlv(signature, r.nextOffset);
    if (s.tag !== 0x02 || s.length === 0) {
      return false;
    }
    return s.nextOffset === seq.nextOffset;
  } catch (_e) {
    return false;
  }
}

/**
 * 兜底：如果底层 cryptoFramework 返回的是固定 64 字节 `r || s`（P1363），
 * 转为共享层约定的 DER 编码签名；否则抛错，不返回未定义格式的数据。
 */
function normalizeEcdsaSignature(raw: Uint8Array): Uint8Array {
  if (isDerEcdsaSignature(raw)) {
    return raw;
  }
  if (raw.length === 64) {
    const r = encodeDerUnsignedInteger(raw.slice(0, 32));
    const s = encodeDerUnsignedInteger(raw.slice(32, 64));
    return encodeDerTlv(0x30, concatBytes([r, s]));
  }
  throw new Error(
    `Unsupported ECDSA signature encoding: length=${raw.length}, expected DER SEQUENCE or 64-byte r||s`,
  );
}

export class OhosCryptoBridge {
  /**
   * 加密安全随机字节，对应 Kotlin `OhosSecurityBridge.randomBytesDelegate` / `secureRandomBytes(size)`。
   * 使用 `cryptoFramework.createRandom().generateRandomSync`（系统安全随机源）。
   */
  static secureRandomBytes(size: number): Uint8Array {
    if (!Number.isInteger(size) || size < 0) {
      throw new Error(`secureRandomBytes: invalid size=${size}`);
    }
    if (size === 0) {
      return new Uint8Array(0);
    }
    const random = cryptoFramework.createRandom();
    const blob = random.generateRandomSync(size);
    if (!blob || blob.data.length !== size) {
      throw new Error(`secureRandomBytes: unexpected output length for size=${size}`);
    }
    return blob.data.slice();
  }

  /**
   * SHA-256 摘要（32 字节），对应 `OhosSecurityBridge.sha256Delegate`。
   * API 12+ 同步接口：`Md.updateSync` + `Md.digestSync`。
   */
  static sha256(data: Uint8Array): Uint8Array {
    const md = cryptoFramework.createMd('SHA256');
    if (data.length > 0) {
      md.updateSync({ data: data });
    }
    const result = md.digestSync();
    if (!result || result.data.length !== 32) {
      throw new Error(`sha256: unexpected digest length=${result ? result.data.length : -1}`);
    }
    return result.data.slice();
  }

  /**
   * MD5 摘要并输出 32 位大写十六进制字符串，对应 `OhosSecurityBridge.md5HexUpperDelegate`。
   * cryptoFramework 自 API 9 起支持 `createMd('MD5')`；该能力仅用于设备指纹等非安全敏感场景。
   */
  static md5HexUpper(data: Uint8Array): string {
    const md = cryptoFramework.createMd('MD5');
    if (data.length > 0) {
      md.updateSync({ data: data });
    }
    const result = md.digestSync();
    if (!result || result.data.length !== 16) {
      throw new Error(`md5HexUpper: unexpected digest length=${result ? result.data.length : -1}`);
    }
    return bytesToUpperHex(result.data);
  }

  /**
   * 将原始 key 转为 SymKey，按 key 长度选择 AES128/AES192/AES256（AES-GCM 共享层实际使用 256-bit）。
   */
  private static convertAesKey(key: Uint8Array): AesKeyMaterial {
    let algName = '';
    switch (key.length) {
      case 16:
        algName = 'AES128';
        break;
      case 24:
        algName = 'AES192';
        break;
      case 32:
        algName = 'AES256';
        break;
      default:
        throw new Error(`Unsupported AES key length: ${key.length} bytes (expected 16/24/32)`);
    }
    const generator = cryptoFramework.createSymKeyGenerator(algName);
    const symKey = generator.convertKeySync({ data: key.slice() });
    return { algName: algName, symKey: symKey };
  }

  private static clearSymKeyQuietly(symKey: cryptoFramework.SymKey): void {
    try {
      symKey.clearMem();
    } catch (_e) {
      // 仅用于释放底层密钥内存，失败不影响主流程结果。
    }
  }

  /**
   * AES-GCM 加密（128-bit Tag），对应 `OhosSecurityBridge.aesGcmEncryptDelegate`。
   * 返回与共享层/JVM `AES/GCM/NoPadding` 一致的 `ciphertext || authTag(16B)` 拼接格式。
   *
   * API 行为说明（HarmonyOS/OpenHarmony 5.0.x，API 12+）：
   * - GCM 模式下 `updateSync(plaintext)` 输出密文，`doFinalSync(null)` 输出末尾 16 字节 authTag；
   *   两者按顺序拼接即 `ciphertext || authTag`（官方 GCM 指南与 `doFinalSync` 文档约定）。
   * - GCM 为流模式，填充参数会被忽略；此处使用 `NoPadding` 以明确语义。
   */
  static aesGcmEncrypt(key: Uint8Array, iv: Uint8Array, plaintext: Uint8Array): Uint8Array {
    if (iv.length < GCM_IV_MIN_BYTES || iv.length > GCM_IV_MAX_BYTES) {
      throw new Error(`aesGcmEncrypt: invalid GCM IV length=${iv.length} (expected 1..16, usually 12)`);
    }
    const keyMaterial = OhosCryptoBridge.convertAesKey(key);
    try {
      const gcmParams: cryptoFramework.GcmParamsSpec = {
        iv: { data: iv.slice() },
        aad: { data: new Uint8Array(0) },
        // 加密阶段 authTag 为占位值；实际 tag 由 doFinalSync(null) 返回。
        authTag: { data: new Uint8Array(AES_GCM_TAG_BYTES) },
        algName: 'GcmParamsSpec',
      };
      const cipher = cryptoFramework.createCipher(`${keyMaterial.algName}|GCM|NoPadding`);
      cipher.initSync(cryptoFramework.CryptoMode.ENCRYPT_MODE, keyMaterial.symKey, gcmParams);

      const chunks: Uint8Array[] = [];
      if (plaintext.length > 0) {
        const updateOut = cipher.updateSync({ data: plaintext.slice() });
        if (updateOut && updateOut.data.length > 0) {
          chunks.push(updateOut.data.slice());
        }
      }
      const finalOut = cipher.doFinalSync(null);
      if (finalOut && finalOut.data.length > 0) {
        chunks.push(finalOut.data.slice());
      }
      const combined = concatBytes(chunks);
      const expectedLength = plaintext.length + AES_GCM_TAG_BYTES;
      if (combined.length !== expectedLength) {
        throw new Error(
          `aesGcmEncrypt: unexpected output length=${combined.length} (expected ${expectedLength})`,
        );
      }
      return combined;
    } finally {
      OhosCryptoBridge.clearSymKeyQuietly(keyMaterial.symKey);
    }
  }

  /**
   * AES-GCM 解密（128-bit Tag），对应 `OhosSecurityBridge.aesGcmDecryptDelegate`。
   * 入参为共享层约定的 `ciphertext || authTag(16B)`；末尾 16 字节拆出填入 `GcmParamsSpec.authTag`，
   * 认证失败 / 标签不匹配会由 cryptoFramework 抛异常（共享层 `runCatching` 会转为 null）。
   */
  static aesGcmDecrypt(key: Uint8Array, iv: Uint8Array, ciphertextWithTag: Uint8Array): Uint8Array {
    if (iv.length < GCM_IV_MIN_BYTES || iv.length > GCM_IV_MAX_BYTES) {
      throw new Error(`aesGcmDecrypt: invalid GCM IV length=${iv.length} (expected 1..16, usually 12)`);
    }
    if (ciphertextWithTag.length < AES_GCM_TAG_BYTES) {
      throw new Error(
        `aesGcmDecrypt: input too short (${ciphertextWithTag.length} bytes), missing 16-byte authTag`,
      );
    }
    const ciphertextLength = ciphertextWithTag.length - AES_GCM_TAG_BYTES;
    const ciphertext = ciphertextWithTag.slice(0, ciphertextLength);
    const authTag = ciphertextWithTag.slice(ciphertextLength);

    const keyMaterial = OhosCryptoBridge.convertAesKey(key);
    try {
      const gcmParams: cryptoFramework.GcmParamsSpec = {
        iv: { data: iv.slice() },
        aad: { data: new Uint8Array(0) },
        authTag: { data: authTag },
        algName: 'GcmParamsSpec',
      };
      const cipher = cryptoFramework.createCipher(`${keyMaterial.algName}|GCM|NoPadding`);
      cipher.initSync(cryptoFramework.CryptoMode.DECRYPT_MODE, keyMaterial.symKey, gcmParams);

      const chunks: Uint8Array[] = [];
      if (ciphertext.length > 0) {
        const updateOut = cipher.updateSync({ data: ciphertext });
        if (updateOut && updateOut.data.length > 0) {
          chunks.push(updateOut.data.slice());
        }
      }
      // GCM 解密在 doFinalSync 阶段校验 authTag；认证失败会在此抛出异常。
      const finalOut = cipher.doFinalSync(null);
      if (finalOut && finalOut.data.length > 0) {
        chunks.push(finalOut.data.slice());
      }
      const plaintext = concatBytes(chunks);
      if (plaintext.length !== ciphertextLength) {
        throw new Error(
          `aesGcmDecrypt: unexpected plaintext length=${plaintext.length} (expected ${ciphertextLength})`,
        );
      }
      return plaintext;
    } finally {
      OhosCryptoBridge.clearSymKeyQuietly(keyMaterial.symKey);
    }
  }

  /**
   * PBKDF2-HMAC-SHA256 口令密钥派生，对应 `OhosSecurityBridge.pbkdf2Delegate`。
   * - `keyBits` 必须为正且为 8 的倍数；API 的 `PBKDF2Spec.keySize` 单位为字节，即 `keyBits / 8`。
   * - `password` 直接以 UTF-8 字符串传入（与 Kotlin/JVM、iOS 的 UTF-8 口令编码一致）；
   *   如未来出现非 UTF-8 字节口令，可改用 Uint8Array 传入同一字段。
   * - `generateSecretSync` 为 API 12+ 同步接口；120000 次迭代在大口令库场景可能耗时较长，
   *   N-API 侧调用方需注意不要阻塞 UI 线程过久（后续可将整个保险库操作迁移到 TaskPool/Worker）。
   */
  static pbkdf2HmacSha256(password: string, salt: Uint8Array, iterations: number, keyBits: number): Uint8Array {
    if (!Number.isInteger(iterations) || iterations <= 0) {
      throw new Error(`pbkdf2HmacSha256: invalid iterations=${iterations}`);
    }
    if (!Number.isInteger(keyBits) || keyBits <= 0 || keyBits % 8 !== 0) {
      throw new Error(`pbkdf2HmacSha256: invalid keyBits=${keyBits} (must be positive multiple of 8)`);
    }
    const keySize = keyBits / 8;
    const spec: cryptoFramework.PBKDF2Spec = {
      algName: 'PBKDF2',
      password: password,
      salt: salt.slice(),
      iterations: iterations,
      keySize: keySize,
    };
    const kdf = cryptoFramework.createKdf('PBKDF2|SHA256');
    const secret = kdf.generateSecretSync(spec);
    if (!secret || secret.data.length !== keySize) {
      throw new Error(
        `pbkdf2HmacSha256: unexpected derived key length=${secret ? secret.data.length : -1} (expected ${keySize})`,
      );
    }
    return secret.data.slice();
  }

  /**
   * 生成 P-256（secp256r1 / NIST P-256，算法名 `ECC256`）密钥对，对应
   * `OhosSecurityBridge.generateEcP256Delegate`。
   * - 公钥坐标优先通过 `getAsyKeySpec(ECC_PK_X_BN / ECC_PK_Y_BN)` 获取并补零为 32 字节；
   * - 若该参数读取失败，则回退解析 `getEncodedDer('X509|UNCOMPRESSED')` 的 X.509 SPKI DER；
   * - 私钥通过 `priKey.getEncodedDer('PKCS8')` 输出 PKCS#8 DER（不是 `getEncoded()` 的 RFC5915 格式）。
   * - `generateKeyPairSync` 为 API 12+；P-256 生成非常快，但仍应在 N-API 中捕获异常并透传。
   */
  static generateEcP256KeyPair(): OhosEcP256KeyPair {
    const generator = cryptoFramework.createAsyKeyGenerator('ECC256');
    const keyPair = generator.generateKeyPairSync();
    if (!keyPair) {
      throw new Error('generateEcP256KeyPair: generateKeyPairSync returned null');
    }
    const privateKeyPkcs8Der = keyPair.priKey.getEncodedDer('PKCS8').data.slice();
    if (privateKeyPkcs8Der.length === 0) {
      throw new Error('generateEcP256KeyPair: empty PKCS#8 private key output');
    }

    let publicX = new Uint8Array(0);
    let publicY = new Uint8Array(0);
    try {
      const xSpec = keyPair.pubKey.getAsyKeySpec(cryptoFramework.AsyKeySpecItem.ECC_PK_X_BN);
      const ySpec = keyPair.pubKey.getAsyKeySpec(cryptoFramework.AsyKeySpecItem.ECC_PK_Y_BN);
      if (typeof xSpec !== 'bigint' || typeof ySpec !== 'bigint') {
        throw new Error('ECC public key coordinates are not bigint');
      }
      publicX = bigintToFixedBytes(xSpec as bigint, 32);
      publicY = bigintToFixedBytes(ySpec as bigint, 32);
    } catch (_e) {
      // 回退路径：X.509 SubjectPublicKeyInfo DER -> BIT STRING -> 0x04 || X(32B) || Y(32B)。
      const spki = keyPair.pubKey.getEncodedDer('X509|UNCOMPRESSED');
      const point = extractUncompressedEcPoint(spki.data);
      publicX = point.slice(1, 33);
      publicY = point.slice(33, 65);
    }

    return {
      publicX: publicX,
      publicY: publicY,
      privateKeyPkcs8Der: privateKeyPkcs8Der,
    };
  }

  /**
   * SHA256withECDSA 签名，对应 `OhosSecurityBridge.ecdsaSignDelegate`。
   * - 入参私钥为 PKCS#8 DER，通过 `AsyKeyGenerator('ECC256').convertKeySync(null, priKeyBlob)` 还原；
   * - 签名算法字符串为 `ECC256|SHA256`，同步三段式/一次性接口为 `initSync` + `signSync`；
   * - 共享层契约要求输出 ASN.1 DER 编码 `SEQUENCE { INTEGER r, INTEGER s }`；
   *   HarmonyOS/OpenHarmony 的 ECDSA 签名通常即 DER，若个别版本返回 64 字节 `r||s`（P1363），
   *   此处自动转 DER；其它未知格式直接抛错，避免静默返回错误格式。
   * - 空消息不在共享层签名路径中出现；cryptoFramework 对空 DataBlob 有限制，因此显式报错。
   */
  static ecdsaSha256Sign(privateKeyPkcs8Der: Uint8Array, data: Uint8Array): Uint8Array {
    if (privateKeyPkcs8Der.length === 0) {
      throw new Error('ecdsaSha256Sign: empty PKCS#8 private key');
    }
    if (data.length === 0) {
      throw new Error('ecdsaSha256Sign: empty payload is not supported by cryptoFramework DataBlob');
    }
    const generator = cryptoFramework.createAsyKeyGenerator('ECC256');
    const keyPair = generator.convertKeySync(null, { data: privateKeyPkcs8Der.slice() });
    if (!keyPair || !keyPair.priKey) {
      throw new Error('ecdsaSha256Sign: convertKeySync returned no private key');
    }
    try {
      const signer = cryptoFramework.createSign('ECC256|SHA256');
      signer.initSync(keyPair.priKey);
      // 官方文档允许在明文较短时直接一次性传入 signSync（无需先 updateSync）。
      const signed = signer.signSync({ data: data.slice() });
      if (!signed || signed.data.length === 0) {
        throw new Error('ecdsaSha256Sign: signSync returned empty signature');
      }
      return normalizeEcdsaSignature(signed.data.slice());
    } finally {
      try {
        keyPair.priKey.clearMem();
      } catch (_e) {
        // 释放失败不影响签名结果。
      }
    }
  }

  /**
   * AES-128-CBC / PKCS7 加密，对应 Kotlin `OhosCryptoBridge.encryptDelegate`
   * （用于 `Platform.ohos.kt` 的 `aes128CbcEncrypt`，如金智 IDS 密码与 PocketUni X-Sign）。
   * 与官方 CBC 同步示例一致：`initSync` 后直接 `doFinalSync` 一次性处理，PKCS7 填充。
   */
  static aes128CbcEncrypt(key: Uint8Array, iv: Uint8Array, plaintext: Uint8Array): Uint8Array {
    if (key.length !== 16) {
      throw new Error(`aes128CbcEncrypt: invalid key length=${key.length} (expected 16)`);
    }
    if (iv.length !== 16) {
      throw new Error(`aes128CbcEncrypt: invalid IV length=${iv.length} (expected 16)`);
    }
    const generator = cryptoFramework.createSymKeyGenerator('AES128');
    const symKey = generator.convertKeySync({ data: key.slice() });
    try {
      const ivParams: cryptoFramework.IvParamsSpec = {
        iv: { data: iv.slice() },
        algName: 'IvParamsSpec',
      };
      const cipher = cryptoFramework.createCipher('AES128|CBC|PKCS7');
      cipher.initSync(cryptoFramework.CryptoMode.ENCRYPT_MODE, symKey, ivParams);

      // 与官方 CBC 同步示例一致：initSync 后直接 doFinalSync 一次性处理（空明文时传 null 以生成 PKCS7 填充块）。
      const out = plaintext.length > 0
        ? cipher.doFinalSync({ data: plaintext.slice() })
        : cipher.doFinalSync(null);
      if (!out || out.data.length === 0) {
        throw new Error('aes128CbcEncrypt: empty ciphertext output');
      }
      const ciphertext = out.data.slice();
      const expectedLength = (Math.floor(plaintext.length / 16) + 1) * 16;
      if (ciphertext.length !== expectedLength) {
        throw new Error(
          `aes128CbcEncrypt: unexpected ciphertext length=${ciphertext.length} (expected ${expectedLength})`,
        );
      }
      return ciphertext;
    } finally {
      OhosCryptoBridge.clearSymKeyQuietly(symKey);
    }
  }

  /**
   * AES-128-CBC / PKCS7 解密，对应 Kotlin `OhosCryptoBridge.decryptDelegate`。
   * 填充/密钥/IV 不匹配时由 cryptoFramework 抛异常。
   */
  static aes128CbcDecrypt(key: Uint8Array, iv: Uint8Array, ciphertext: Uint8Array): Uint8Array {
    if (key.length !== 16) {
      throw new Error(`aes128CbcDecrypt: invalid key length=${key.length} (expected 16)`);
    }
    if (iv.length !== 16) {
      throw new Error(`aes128CbcDecrypt: invalid IV length=${iv.length} (expected 16)`);
    }
    if (ciphertext.length < 16 || ciphertext.length % 16 !== 0) {
      throw new Error(`aes128CbcDecrypt: invalid ciphertext length=${ciphertext.length}`);
    }
    const generator = cryptoFramework.createSymKeyGenerator('AES128');
    const symKey = generator.convertKeySync({ data: key.slice() });
    try {
      const ivParams: cryptoFramework.IvParamsSpec = {
        iv: { data: iv.slice() },
        algName: 'IvParamsSpec',
      };
      const cipher = cryptoFramework.createCipher('AES128|CBC|PKCS7');
      cipher.initSync(cryptoFramework.CryptoMode.DECRYPT_MODE, symKey, ivParams);

      // 与官方 CBC 同步示例一致：initSync 后直接 doFinalSync 一次性解密并去除 PKCS7 填充。
      const out = cipher.doFinalSync({ data: ciphertext.slice() });
      const plaintext = out ? out.data.slice() : new Uint8Array(0);
      if (plaintext.length > ciphertext.length) {
        throw new Error(
          `aes128CbcDecrypt: unexpected plaintext length=${plaintext.length} > ciphertext ${ciphertext.length}`,
        );
      }
      return plaintext;
    } finally {
      OhosCryptoBridge.clearSymKeyQuietly(symKey);
    }
  }
}
