# 南信拾光 HarmonyOS NEXT Kotlin/Native 桥接工程（`ohos/`）

本目录是独立的 `ohosArm64` Kotlin/Native / Compose-OHOS 桥接工程，直接挂载共享层源码，
在保持主仓库（Android / Desktop / iOS）官方 Kotlin + AGP 构建不受影响的前提下，为 `ohosApp/` 提供
`libnanxin_ohos.so` 与 ArkTS N-API 桥接契约。

> 当前状态：**共享层 expect/actual 已 1:1 补齐，静态检查通过；尚未实际编译链接**。
> 原因见“已知阻塞与风险”：官方 Kotlin / Compose / Ktor / NexioUI / SoftGlass 尚无 `ohosArm64` 制品。

## 1. 当前完成度

### 1.1 已补齐的 expect actual

| 共享层 expect | `ohos/` actual | 实现要点 |
| --- | --- | --- |
| `shared/.../core/network/HttpClientFactory.kt` 的 `internal expect fun createPlatformHttpClient(keepAliveMs, connectAttempts, configure)` | `src/ohosArm64Main/.../core/network/HttpClientFactory.ohos.kt` | 使用 Ktor CIO 引擎并按 JVM 语义把 `keepAliveMs` / `connectAttempts` 映射到 `engine { endpoint { ... } }`；超时、重定向、JSON 等全部由共享层 `configure` 注入；保留默认 TLS 校验，不做自定义信任。 |
| `ui-shared/.../core/ui/platform/PlatformUiHost.kt` 的 `decodeImageBitmap(bytes)` | `src/ohosArm64Main/.../core/ui/platform/PlatformUiHost.ohos.kt` | 复用 Compose-OHOS / ovCompose 内置 Skiko：`org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()`，空字节 / 解码失败返回 `null`。 |
| 同上 `rememberPlatformWindowMetrics()` | 同上 | `LocalWindowInfo.current.containerSize` + `LocalDensity.current.density` 换算 `widthDp/heightDp`，`isInMultiWindowMode = false`。 |
| 同上 `rememberPlatformTopSystemBarInset()` | 同上 | `WindowInsets.statusBars.asPaddingValues().calculateTopPadding()`；若 Compose-OHOS 未上报 inset 则自然退化为 `0.dp`，由 ArkTS `EntryAbility.syncAvoidAreas` 写入的 `ohosStatusBarTopPx` 兜底。 |
| `ui-shared/.../core/ui/components/DesktopScrollBounce.kt` 的 `desktopWheelScrollAndBounce(...)` | `src/ohosArm64Main/.../core/ui/components/DesktopScrollBounce.ohos.kt` | 触屏越界回弹已由 NexioUI `overScrollVertical()` 驱动，直接透传 `this`（与 Android 实现一致）。 |

### 1.2 既有 actual 与桥接骨架

| 文件 | 作用 |
| --- | --- |
| `OhosMain.kt` | `OhosHostRegistry` 初始化入口与 `NanxinOhosRoot()` Compose 根入口 |
| `core/platform/Platform.ohos.kt` | `Platform.kt` 的 6 个 actual（平台类型 / 时间 / IO 调度器 / AES-128-CBC 桥接 / 设备档案） |
| `core/storage/PlatformStorage.ohos.kt` | `OhosStorageBridge` 与数据目录 / 缓存目录 actual |
| `core/security/PlatformCrypto.ohos.kt` | `OhosSecurityBridge` 与 8 个安全原语 actual |
| `core/ui/platform/OhosPlatformUiHost.kt` | `PlatformUiHost` 的鸿蒙宿主实现，转发到 `OhosNativeUiBridge` |

## 2. 目录与挂载关系

```text
ohos/
├── settings.gradle.kts        # 独立工程仓库配置（JitPack 仅放行 com.github.HaoZai000.*）
├── build.gradle.kts           # kotlin-ohos / Compose-OHOS 模板（插件版本为占位符）
├── README.md
└── src/ohosArm64Main/kotlin/com/wild0408/nanxinshiguang/
    ├── OhosMain.kt
    └── core/{network,platform,storage,security,ui/platform,ui/components}/...
```

`build.gradle.kts` 中明确挂载：

- `../shared/src/commonMain/kotlin`
- `../ui-shared/src/commonMain/kotlin`
- `../ui-shared/src/commonMain/composeResources`（通过 `compose.resources.customDirectory`）
- `src/ohosArm64Main/kotlin`

共享层源码不复制、不删减，OHOS 侧只提供 expect actual、桥接与宿主入口。
架构守卫 `iosAndOhosBridgeSourcesMustStayFreeOfAndroidAndJvmImports` 要求
`ohos/src/ohosArm64Main/kotlin` 下所有 `.kt` 文件不得出现 `import android.` / `import java.` / `import javax.`；
本目录新增与修改文件均满足。

## 3. ArkTS / N-API 对接契约

### 3.1 推荐启动顺序

1. `ohosApp/entry/src/main/ets/entryability/EntryAbility.ets` 的 `onCreate` 已调用
   `OhosPlatformBridge.attachContext(this.context)`。
2. 通过 N-API 调用 Kotlin 初始化入口：
   ```kotlin
   // 完整签名（三参，推荐）：写入日志开关与沙箱目录
   OhosHostRegistry.initPlatform(
       debugEnabled = BuildConfig.DEBUG,
       filesDirPath = abilityContext.filesDir,
       cacheDirPath = abilityContext.cacheDir,
   )

   // 兼容旧调用（无参 / 单参）：仅初始化日志，不改目录
   OhosHostRegistry.initPlatform()
   OhosHostRegistry.initPlatform(debugEnabled = true)

   // 单独更新目录（可重复调用）
   OhosHostRegistry.installStoragePaths(filesDirPath, cacheDirPath)
   ```
3. 注册 ArkTS 侧 `OhosPlatformBridge` 回调到 Kotlin/Native：
   ```kotlin
   OhosHostRegistry.installNativeBridge(object : OhosNativeUiBridge {
       override fun openUrl(url: String) { /* ArkTS startAbility viewData */ }
       override fun copyText(label: String, text: String) { /* pasteboard + toast */ }
       override fun readClipboardText(): String? = null
       override fun showToast(message: String) { /* promptAction.showToast */ }
       override fun performHaptic(kind: String) { /* vibrator，kind 为 PlatformHaptic.name */ }
   })
   ```
   传入 `null` 可卸载桥接；未安装时 `OhosPlatformUiHost` 的所有调用安全 no-op。
4. 按需安装加密 / 安全桥接（否则调用对应 API 会抛出 “not installed” 错误）：
   - `OhosHostRegistry.installCbcCryptoBridge(encrypt, decrypt)` 或直接赋值 `OhosCryptoBridge.encryptDelegate / decryptDelegate`；
   - 直接赋值 `OhosSecurityBridge` 的 8 个委托：`randomBytesDelegate`、`sha256Delegate`、
     `md5HexUpperDelegate`、`aesGcmEncryptDelegate`、`aesGcmDecryptDelegate`、`pbkdf2Delegate`、
     `generateEcP256Delegate`、`ecdsaSignDelegate`。
   - ⚠️ **C/NAPI 导出限制**：Kotlin/Native `sharedLib` 不会自动把 `OhosHostRegistry` 对象方法或
     委托 setter 暴露为 C 符号；`libnanxin_ohos.so` 还需提供一层 `@CName` 顶层包装函数
     （初始化、安装 UI 桥、安装 CBC 桥、安装 8 个安全委托、启动 Compose）或通过 cinterop/N-API
     胶水调用，详见 `ohosApp/README.md` 第 4 节。
5. `Index.ets` 将 `nativeComposeReady` 置为 `true`，`XComponent` 以 `libraryname: 'nanxin_ohos'`
   加载动态库，由 Compose-OHOS 启动器进入 `NanxinOhosRoot()`。

### 3.2 `PlatformCapabilities` 现状

`OhosPlatformUiHost.capabilities` 中全部能力当前均为 `false`。

- `supportsSystemShare = false`：ArkTS 桥仅实现 openUrl / copyText / readClipboardText / showToast / performHaptic，
  未接入系统分享（Share Kit），因此共享层自动隐藏分享入口；
  待 `OhosNativeUiBridge` 增加 `shareText(text, title)` 并注入实现后，再把该开关改回 `true`。
- `supportsHomeScreenWidgets`：预留 FormExtensionAbility 服务卡片；
- `supportsCameraQrScanner`：预留 Scan Kit。

### 3.3 存储与安全桥接字段

- `OhosStorageBridge.filesDirPath` / `cacheDirPath`：由 `initPlatform(debugEnabled, filesDirPath, cacheDirPath)`
  或 `installStoragePaths` 写入。未注入时回落到
  `/data/storage/el2/base/haps/entry/{files,cache}/nanxin_kmp`。
- `OhosCryptoBridge` / `OhosSecurityBridge`：均由 ArkTS / HUKS / OpenSSL N-API 层注入实现。

## 4. 构建步骤

1. 安装 DevEco Studio 5.0.2+ 与 HarmonyOS NEXT SDK（API 12–14），配置 `OHOS_SDK_HOME`。
2. 准备支持 `ohosArm64` 的 Kotlin / Compose 工具链（如腾讯 `kotlin-ohos` / `ovCompose`），
   将 `ohos/build.gradle.kts` 中的 `REPLACE_WITH_KOTLIN_OHOS_VERSION`、`REPLACE_WITH_COMPOSE_OHOS_VERSION`
   替换为实际版本，并在 `ohos/settings.gradle.kts` 追加工具链 Maven 仓库。
3. 确认 Ktor / NexioUI / SoftGlass / Compose 制品有 `ohosArm64` 变体（或已替换为 OHOS 移植版坐标）。
4. 编译共享动态库：
   ```bash
   # 在仓库根目录
   ./gradlew -p ohos linkReleaseSharedOhosArm64
   # 或
   cd ohos && ../gradlew linkReleaseSharedOhosArm64
   ```
5. 将 `ohos/build/bin/ohosArm64/releaseShared/libnanxin_ohos.so` 复制到
   `ohosApp/entry/libs/arm64-v8a/`（具体文件名以链接任务实际输出为准）。
6. 用 DevEco Studio 打开 `ohosApp/`，签名后运行到 HarmonyOS NEXT 真机 / 模拟器。

> 根仓库 `settings.gradle.kts` 未 `include(":ohos")`，因此在工具链与占位版本未替换前，
> 该独立工程不会影响主仓 Android / Desktop / iOS 的 Gradle 同步与构建。

## 5. 静态检查

- `ohos/src/ohosArm64Main/kotlin` 下所有 `.kt` 均无 `import android.` / `import java.` / `import javax.`；
- 新增 3 个 actual 文件的包名、可见性、函数名、参数与返回类型与 `shared` / `ui-shared` 中 expect 声明逐项一致；
- 未运行 Gradle / DevEco（按任务要求，且外部工具链/制品尚未就绪）。

## 6. 已知阻塞与风险

1. **Kotlin / Compose 无官方 ohosArm64 目标**：需非官方 `kotlin-ohos` / `ovCompose` 工具链与对应插件仓库；
   占位版本未替换前 `ohos/` 无法配置成功（但主仓不受影响）。
2. **官方 Ktor 无 ohosArm64 变体**：`ktor-client-core`、`ktor-client-content-negotiation`、
   `ktor-serialization-kotlinx-json`、`ktor-client-cio` 均无 ohos 制品。
   - `HttpClientFactory.ohos.kt` 按 CIO 公共 API 编写，接入移植版引擎时可能需要替换引擎工厂与 `endpoint` DSL；
   - JVM 端为部分仅下发叶子证书的校园站点补全 AIA 中间证书链（`PlatformTrustManager`），OHOS 端当前未实现该逻辑，
     若直接访问此类站点可能出现 TLS 握手失败，后续需在 OHOS 引擎 / 系统网络栈侧补齐。
3. **NexioUI / SoftGlass 无 ohosArm64 制品**：JitPack 当前仅发布 android/jvm 变体，而 `:ui-shared` 大量使用
   `SharedScrollBehavior`、`NexioText`、`overScrollVertical` 等 API；这是共享 UI 在鸿蒙编译的最大外部阻塞，
   需上游发布 ohos 制品或提供 ohos 源码移植（不得在 `ohos/` 内伪造或删减共享层依赖）。
4. **Compose-OHOS 能力差异**：`compose.resources.customDirectory`、`WindowInsets.statusBars`、
   `LocalWindowInfo.current.containerSize`、`org.jetbrains.skia.Image` 在不同发行版中支持度可能不同；
   已给出降级路径（资源目录符号链接、inset 退化为 `0.dp`、Skia 不可用时改走 N-API 解码）。
5. **N-API 桥接尚未闭环**：`ohosApp` 侧目前只有 UI 桥的 5 个方法（且无分享），尚未提供 crypto / security 委托、
   存储路径注入与 Compose 启动器调用；若运行到加密或存储路径相关功能会因委托未安装或回落到默认路径而失败。
6. **未编译验证**：当前仅完成源码静态对齐，所有 Kotlin/Native actual 仍需在实际工具链下编译验证。
