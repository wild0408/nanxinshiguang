# 南信拾光 HarmonyOS NEXT 原生宿主工程（`ohosApp` + `ohos`）

本仓库采用**双目录解耦方案**承载鸿蒙原生端，避免非官方 `ohosArm64` Kotlin 工具链影响主仓的 Android / Desktop / iOS（Kotlin 2.4.10 + AGP 9.3.1）构建：

- `ohosApp/`：华为 **DevEco Studio（HarmonyOS NEXT API 12–14，Stage 模型）** ArkTS 宿主工程
- `../ohos/`：独立 Kotlin/Native `ohosArm64` Gradle 桥接工程，直接挂载 `../shared/src/commonMain/kotlin` 与 `../ui-shared/src/commonMain/kotlin`（零复制复用全量共享代码）

> **当前状态（务必知悉）**
> - 尚无 `libnanxin_ohos.so` 与 N-API C++ 胶水层，`ohosApp` 仍是**宿主骨架 + 占位页**；
> - `pages/Index.ets` 中 `nativeComposeReady = false`，展示占位说明与原生 Toast/触觉桥接自检按钮，**未加载 Compose 界面**；
> - ArkTS 侧的 UI / 存储路径 / 加密能力已按 Kotlin 桥接契约写成**可由 N-API 注册的静态方法**，但尚未与 Kotlin/Native 实际连线，也未在真机/模拟器验证；
> - `ohos/` 共享动态库尚未编译链接，原因见文末“已知外部阻塞”。

## 1. 目录与文件说明

```text
ohosApp/
├── README.md
├── build-profile.json5                 # compatibleSdkVersion 5.0.0(12) / targetSdkVersion 5.0.2(14)
├── entry/
│   ├── build-profile.json5             # abiFilters: arm64-v8a
│   └── src/main/
│       ├── module.json5                # EntryAbility、INTERNET/GET_NETWORK_INFO/VIBRATE 权限
│       └── ets/
│           ├── entryability/EntryAbility.ets
│           ├── pages/Index.ets          # 占位页 + XComponent 承载位（nativeComposeReady=false）
│           └── platform/
│               ├── OhosPlatformBridge.ets   # UI 系统能力 + 沙箱目录
│               └── OhosCryptoBridge.ets     # 加密/安全原语（本次新增）
```

| 文件 | 作用 |
| --- | --- |
| `ets/entryability/EntryAbility.ets` | `onCreate` 绑定 `abilityContext`、同步 `ohosColorMode` 并记录 `filesDir/cacheDir`；沉浸式全屏、`avoidAreaChange` 同步 `ohosStatusBarTopPx` / `ohosNavBarBottomPx`、`onConfigurationUpdate` 深浅色同步均保持原逻辑 |
| `ets/platform/OhosPlatformBridge.ets` | 与 `:ui-shared` `PlatformUiHost` / Kotlin `OhosNativeUiBridge` 对应：`openUrl`、`copyText`、`readClipboardText`、`showToast`、`performHaptic`（**原方法签名均未改动**）；新增 `filesDir()` / `cacheDir()` 静态读取 |
| `ets/platform/OhosCryptoBridge.ets` | 基于 `@kit.CryptoArchitectureKit`（`cryptoFramework`）实现 Kotlin `OhosSecurityBridge` 的 8 项委托与 `OhosCryptoBridge` 的 AES-128-CBC 委托 |
| `ets/pages/Index.ets` | 占位页；`nativeComposeReady=false` 未改动；集成 `.so` 后置为 `true` 启用 `XComponent(libraryname: 'nanxin_ohos')` |

## 2. `OhosCryptoBridge.ets` 能力与 Kotlin 契约对应

导入：`import { cryptoFramework } from '@kit.CryptoArchitectureKit';`

所有方法均为**同步静态方法**，返回 `Uint8Array` / `string`，与 Kotlin/Native `OhosSecurityBridge` / `OhosCryptoBridge` 的同步函数类型一一对应（便于 N-API 同步调用，详见第 4 节）。

| ArkTS 静态方法（`OhosCryptoBridge`） | Kotlin 委托 / 共享函数 | 实现方式与 API 假设 |
| --- | --- | --- |
| `secureRandomBytes(size: number): Uint8Array` | `OhosSecurityBridge.randomBytesDelegate` ← `secureRandomBytes(size)` | `cryptoFramework.createRandom().generateRandomSync(size)`（系统安全随机源）；`size=0` 返回空数组 |
| `sha256(data: Uint8Array): Uint8Array` | `sha256Delegate` ← `sha256(data)` | `createMd('SHA256')` + `updateSync` + `digestSync`（API 12+ 同步），校验输出 32 字节 |
| `md5HexUpper(data: Uint8Array): string` | `md5HexUpperDelegate` ← `md5HexUpper(data)` | `createMd('MD5')` + `updateSync` + `digestSync`（cryptoFramework 自 API 9 支持 MD5），输出 32 位大写十六进制 |
| `aesGcmEncrypt(key, iv, plaintext): Uint8Array` | `aesGcmEncryptDelegate` ← `aesGcmEncrypt(key, iv, plaintext)` | `createCipher('AES128/192/256\|GCM\|NoPadding')`（按 key 长度选 `AES128`/`AES192`/`AES256`）；`initSync(ENCRYPT_MODE, symKey, GcmParamsSpec)` → `updateSync(plaintext)` + `doFinalSync(null)` 拼接输出 `ciphertext \|\| authTag(16B)`，与共享层/JVM `AES/GCM/NoPadding` 格式一致；校验输出长度 = 明文长度 + 16 |
| `aesGcmDecrypt(key, iv, ciphertextWithTag): Uint8Array` | `aesGcmDecryptDelegate` ← `aesGcmDecrypt(key, iv, ciphertextWithTag)` | 拆分末尾 16 字节作为 `GcmParamsSpec.authTag`，其余为密文；`initSync(DECRYPT_MODE, ...)` → `updateSync(ciphertext)` + `doFinalSync(null)` 验签并输出明文；认证失败由 cryptoFramework 抛异常；校验明文长度 = 密文长度 |
| `pbkdf2HmacSha256(password, salt, iterations, keyBits): Uint8Array` | `pbkdf2Delegate` ← `pbkdf2HmacSha256(password, salt, iterations, keyBits)` | `createKdf('PBKDF2\|SHA256')` + `generateSecretSync(PBKDF2Spec)`；`keySize = keyBits / 8`（字节）；`password` 按 UTF-8 字符串传入，与 JVM/iOS 口令编码一致 |
| `generateEcP256KeyPair(): OhosEcP256KeyPair` | `generateEcP256Delegate` ← `generateEcP256KeyPair()`，返回 `{ publicX, publicY, privateKeyPkcs8Der }` | `createAsyKeyGenerator('ECC256')`（ECC256 = `NID_X9_62_prime256v1` = secp256r1/P-256）+ `generateKeyPairSync()`；私钥 `priKey.getEncodedDer('PKCS8')`（API 12+，显式导出 PKCS#8 DER；`getEncoded()` 亦返回该私钥的 DER 编码）；公钥坐标优先 `pubKey.getAsyKeySpec(ECC_PK_X_BN/ECC_PK_Y_BN)` 转 32 字节定长大端，失败时回退解析 `pubKey.getEncodedDer('X509\|UNCOMPRESSED')` 的 X.509 SPKI DER 中未压缩点 `0x04 \|\| X \|\| Y` |
| `ecdsaSha256Sign(privateKeyPkcs8Der, data): Uint8Array` | `ecdsaSignDelegate` ← `ecdsaSha256Sign(privateKeyPkcs8Der, data)` | `createAsyKeyGenerator('ECC256').convertKeySync(null, priKeyBlob)` 导入 PKCS#8 DER 私钥；`createSign('ECC256\|SHA256')` → `initSync(priKey)` → `signSync(data)`；输出应为 ASN.1 DER `SEQUENCE{INTEGER r, INTEGER s}`（共享层约定），若个别版本返回 64 字节 `r\|\|s`（P1363）则自动转 DER，其它未知格式直接抛错 |
| `aes128CbcEncrypt(key, iv, plaintext): Uint8Array` | `OhosCryptoBridge.encryptDelegate` ← `aes128CbcEncrypt(key, iv, plaintext)` | 校验 key/iv 16 字节；`createCipher('AES128\|CBC\|PKCS7')` + `IvParamsSpec`；`initSync` 后直接 `doFinalSync` 一次性加密（与官方 CBC 同步示例一致），PKCS7 填充与 JVM `AES/CBC/PKCS5Padding` 等价（AES 分组 16 字节） |
| `aes128CbcDecrypt(key, iv, ciphertext): Uint8Array` | `OhosCryptoBridge.decryptDelegate` ← `aes128CbcDecrypt(key, iv, ciphertext)` | 同 `AES128\|CBC\|PKCS7`；`initSync` 后直接 `doFinalSync` 解密并去除填充；校验密文长度 ≥ 16 且为 16 的倍数；填充错误由 cryptoFramework 抛异常 |

共享层消费方（用于联调核对格式）：
- `PlatformPasswordCrypto` / `FileSecureVault`（`core/storage/SecureVault.kt`）：PBKDF2-HMAC-SHA256（默认 120000 次，256-bit）+ AES-256-GCM（12 字节 IV，`ciphertext || 16B tag` 后 Base64）；
- `PortalDeviceFingerprint` / `PortalWebAuthnCrypto`（`feature/portal/data/PortalAuthCrypto.kt`）：MD5 大写、安全随机数、P-256 密钥对（PKCS#8 PEM）、SHA256withECDSA DER 签名；
- `IdsPasswordEncryptor`（同文件）与 `PocketUniSigner`（`feature/pocketuni/data/PocketUniSigner.kt`）：AES-128-CBC / PKCS7。

### 2.1 API 版本与降级说明

- `compatibleSdkVersion = 5.0.0(12)`、`targetSdkVersion = 5.0.2(14)`。本实现依赖的 `updateSync/digestSync/initSync/doFinalSync/generateSecretSync/generateKeyPairSync/convertKeySync/signSync/getEncodedDer/getAsyKeySpec` 均为 **API 12+** 或更早可用接口，当前最低 API 12 可覆盖。
- **API < 12 设备**：同步接口与 `getEncodedDer` 不可用，需改为 Promise 异步接口并调整 N-API 等待模型（见第 4 节）；当前不支持 < API 12。
- `GcmParamsSpec` 的 `authTag`：加密时传 16 字节占位，实际 tag 取自 `doFinalSync(null)`；解密时必须填末尾 16 字节。GCM 为流模式，填充参数被忽略，这里显式用 `NoPadding`。
- 没有使用 HUKS（`@kit.UniversalKeystoreKit`）；当前契约需要进程内传入原始密钥/私钥字节并导出 PKCS#8 DER，`cryptoFramework` 已全覆盖。若未来要求密钥不出安全芯片，需扩展契约改用 HUKS 别名（如 `@kit.UniversalKeystoreKit` / HUKS 密钥库），并处理硬件密钥不可导出 PKCS#8 的语义差异。
- **无伪造数据**：随机数、摘要、PBKDF2、AES-GCM/CBC 均校验输出长度；认证/填充失败直接抛出异常；ECC 坐标/签名格式不确定处只做等价格式转换，不返回占位数据。

## 3. ArkTS → Kotlin 桥接对照（N-API 注册清单）

| Kotlin 契约（`ohos/src/ohosArm64Main/kotlin/com/wild0408/nanxinshiguang/`） | ArkTS 提供方 |
| --- | --- |
| `core/ui/platform/OhosPlatformUiHost.kt` `OhosNativeUiBridge.openUrl(url)` | `OhosPlatformBridge.openUrl(url)` |
| `OhosNativeUiBridge.copyText(label, text)` | `OhosPlatformBridge.copyText(label, text)` |
| `OhosNativeUiBridge.readClipboardText(): String?` | `OhosPlatformBridge.readClipboardText(): string \| null` |
| `OhosNativeUiBridge.showToast(message)` | `OhosPlatformBridge.showToast(message)` |
| `OhosNativeUiBridge.performHaptic(kind)` | `OhosPlatformBridge.performHaptic(kind)`（`'LIGHT_TAP' \| 'CONFIRM' \| 'LONG_PRESS' \| 'WARNING'`） |
| `core/storage/PlatformStorage.ohos.kt` `OhosStorageBridge.filesDirPath` | `OhosPlatformBridge.filesDir()`（`EntryAbility.onCreate` 已 `attachContext`；未附着返回 `''`，Kotlin 侧 `takeIf { isNotBlank() } ?: 默认路径` 兜底） |
| `OhosStorageBridge.cacheDirPath` | `OhosPlatformBridge.cacheDir()` |
| `OhosMain.kt` `OhosHostRegistry.initPlatform(debugEnabled, filesDirPath, cacheDirPath)` / `installStoragePaths` | 由 `EntryAbility.onCreate` 的 `attachContext` 之后，经 N-API 传入 `OhosPlatformBridge.filesDir()` / `cacheDir()` |
| `core/security/PlatformCrypto.ohos.kt` `OhosSecurityBridge` 8 个委托 | `OhosCryptoBridge` 对应 8 个静态方法（见第 2 节） |
| `core/platform/Platform.ohos.kt` `OhosCryptoBridge.encryptDelegate/decryptDelegate` | `OhosCryptoBridge.aes128CbcEncrypt/aes128CbcDecrypt` |

## 4. N-API 对接注意事项（待实现胶水层）

当前**没有** C++ N-API 胶水层与 `libnanxin_ohos.so`，以下为后续接入时必须遵守的约束：

1. **线程模型（同步阻塞）**：Kotlin 侧委托类型为同步函数（非 `suspend`），ArkTS `OhosCryptoBridge` 也全部为 `*Sync` 同步实现。Kotlin/Native 的调用线程不能直接使用任意 `napi_env`；必须在 JS 主线程（或注册时的 `napi_env`）上调用 ArkTS 静态方法，可通过 `napi_threadsafe_function` 投递到 JS 线程并**阻塞等待结果**（或由 JS 侧主动驱动调用），并确保不跨线程释放 `napi_env`。调用期间会阻塞 JS 线程：PBKDF2 120000 次迭代、P-256 生成、ECDSA 签名等在低端设备上可能耗时明显，后续建议把整个 `FileSecureVault` 打开/解密放到 TaskPool/Worker，或在 Kotlin 侧改为异步回调模型。
2. **异常传递**：ArkTS 抛出的 `Error` 在 N-API 侧表现为 pending exception；C++ 必须先检查 `napi_is_exception_pending` / 调用 `napi_get_and_clear_last_exception`，把 message（及可能的 `code`）转成 Kotlin 异常（Kotlin/Native `Throwable`）抛出，不能让异常逃逸或把 `undefined` 当正常返回值。共享层 `SecureVault` / `PortalPasswordCrypto` 依赖异常表达认证/填充失败，绝不能返回空字节冒充成功。
3. **二进制转换**：Kotlin `ByteArray` ↔ ArkTS `Uint8Array` 使用 `napi_create_typedarray(napi_uint8_array, ...)` / `napi_get_typedarray_info`（`napi_is_typedarray` 校验）并**拷贝**数据，不共享 GC 内存；`getAsyKeyPair()` 返回对象需 `napi_get_named_property` 依次读取 `publicX` / `publicY` / `privateKeyPkcs8Der` 三个 `Uint8Array`。
4. **字符串转换**：`copyText` 的 `label/text`、`readClipboardText` 返回值、`performHaptic` 的 `kind`、`filesDir()/cacheDir()` 路径使用 UTF-8（`napi_get_value_string_utf8` / `napi_create_string_utf8`）；`pbkdf2HmacSha256` 的 `password` 以 UTF-8 字符串传入 ArkTS，与 JVM/iOS 保持一致。
5. **布尔/可选值**：`readClipboardText()` 可能返回 `null`，N-API 需转成 Kotlin `null` 而不是空串；`performHaptic(kind)` 需按 `PlatformHaptic.name` 传入字符串。
6. **初始化顺序**：`EntryAbility.onCreate` 先执行 `OhosPlatformBridge.attachContext(this.context)`；随后（如通过 `windowStage.loadContent` 后的 XComponent 加载 `.so`）再调用 Kotlin `OhosHostRegistry.initPlatform(...)`、`installNativeBridge(...)`、`installCbcCryptoBridge(...)` 并设置 `OhosSecurityBridge` 的 8 个委托。未安装委托时 Kotlin 会抛出 `"...Delegate is not installed"`，属于预期保护。
7. **模块加载**：`libnanxin_ohos.so` 放入 `entry/libs/arm64-v8a/` 后，`Index.ets` 的 `XComponent` 以 `libraryname: 'nanxin_ohos'` 加载；`Index.ets` 中的 `nativeComposeReady` 当前保持 `false`，不要在 `.so` 与胶水层就绪前改为 `true`。
8. **Kotlin/Native C 导出层**：Kotlin/Native `sharedLib` 不会自动导出 `OhosHostRegistry`、`OhosSecurityBridge`、`OhosCryptoBridge` 的对象方法/属性 setter。N-API 胶水层需要依赖 `ohos/` 额外提供的 `@CName` 顶层包装函数（例如 `nanxin_ohos_init_platform`、`nanxin_ohos_install_ui_bridge`、`nanxin_ohos_install_security_bridge_*`、`nanxin_ohos_start_compose`）来调用这些初始化与委托安装入口；当前该 C 导出层与 N-API 胶水尚未实现，属于待补齐项。

## 5. 构建与联调步骤

1. 安装 **DevEco Studio 5.0.2+** 与 HarmonyOS NEXT SDK（API 12–14），配置 `OHOS_SDK_HOME` 环境变量。
2. 在 `ohos/` 目录准备支持 `ohosArm64` 的 Kotlin Multiplatform 工具链（如腾讯 `kotlin-ohos` / Compose-OHOS / `ovCompose` 发行版），替换 `ohos/build.gradle.kts` 中的占位版本并补齐仓库配置；确认 Ktor / NexioUI / SoftGlass 有 `ohosArm64` 制品或移植坐标。
3. 编译共享动态库（待工具链与依赖就绪后）：
   ```bash
   cd ohos
   ./gradlew :linkReleaseSharedOhosArm64
   # 产出示例：ohos/build/bin/ohosArm64/releaseShared/libnanxin_ohos.so
   ```
4. 实现 N-API C++ 胶水层（注册 `OhosPlatformBridge` 与 `OhosCryptoBridge` 的静态方法、初始化 Kotlin runtime、安装全部委托），与 `.so` 一起放入 `ohosApp/entry/libs/arm64-v8a/`，并在 `entry/build-profile.json5` / CMake 侧配置好 native 库（当前 `externalNativeOptions.abiFilters` 仅含 `arm64-v8a`）。
5. 使用 DevEco Studio 打开 `ohosApp/` 目录，签名后运行到 HarmonyOS NEXT 真机/模拟器：
   - 首次可先在占位页验证 Toast / 触觉桥接；
   - 再在 `Index.ets` 中将 `nativeComposeReady` 改为 `true` 验证 `XComponent` 加载与 Compose 界面；
   - 最后按第 2 节格式核对加密互通性（与 Android/JVM 生成密文交叉加解密）。
6. 联调建议用例：
   - `aesGcmEncrypt`/`aesGcmDecrypt` 与 JVM `AES/GCM/NoPadding` 交叉校验（12 字节 IV、16 字节 tag、UTF-8 文本）；
   - `pbkdf2HmacSha256` 与 JVM `PBKDF2WithHmacSHA256` 同口令/盐/迭代次数输出逐字节一致；
   - `aes128CbcEncrypt` 与 `PocketUniSigner.decryptXSign` / `IdsPasswordEncryptor` 互通；
   - `generateEcP256KeyPair` 公钥 32+32 字节与 PKCS#8 私钥可被 JVM `KeyFactory` 解析，`ecdsaSha256Sign` DER 签名可被 JVM `SHA256withECDSA` 验签通过；
   - `md5HexUpper` 与标准 MD5 测试向量一致；`secureRandomBytes` 长度与随机性正常。

## 6. 已知外部阻塞（与 `ohos/README.md` 一致）

1. **Kotlin / Compose 无官方 `ohosArm64` 目标**：依赖非官方 `kotlin-ohos` / Compose-OHOS（`ovCompose`）工具链及插件仓库，占位版本未替换前 `ohos/` 无法配置成功；
2. **官方 Ktor 无 `ohosArm64` 制品**：`ktor-client-core`、`ktor-client-content-negotiation`、`ktor-serialization-kotlinx-json`、`ktor-client-cio` 均无 ohos 变体，需替换为移植版引擎或等待上游；
3. **NexioUI / SoftGlass 无 `ohosArm64` 制品**：JitPack 当前仅发布 android/jvm 变体，`:ui-shared` 大量使用其 API，这是共享 Compose UI 在鸿蒙编译的最大外部阻塞；
4. **N-API 胶水层与 `.so` 缺失**：`ohosApp` 目前仅有可被 N-API 调用的 ArkTS 静态实现，未编译 C++ 胶水层、未生成 `.so`、未在 `XComponent` 中加载 Kotlin/Native runtime；
5. **未在真机/模拟器验证**：本目录仅完成 ArkTS 源码静态检查（未运行 DevEco Studio / hvigor / 真机构建），加密实现与 `cryptoFramework` 的具体行为（尤其 GCM `updateSync` + `doFinalSync(null)` 输出拼接、ECDSA 签名 DER 编码、ECC 公钥坐标读取）需在 API 12–14 真机环境按第 5 节测试向量复核。
