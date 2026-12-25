# 南信拾光 HarmonyOS NEXT 共享 UI 桥接工程（`ohos/`）

本目录是独立的 `ohosArm64` Kotlin/Native / Compose-OHOS 工程，直接挂载共享层源码，
为 `ohosApp/` 提供 `libkn.so` 与 Compose Multiplatform UI。

> 当前状态：**已在本机完成工具链安装、ohosArm64 共享库编译链接、ArkTS/NAPI 宿主构建与 HAP 签名**。
> 使用 CPF-KMP-CMP 社区公版工具链：Kotlin `2.4.21-0.1.0` / Compose Multiplatform `1.12.0-0.1.0`
> （Ohos Skiko `0.150.1-0.1.0`，`@cpf-kmp-cmp/compose` `1.12.0-0.1.0`，HarmonyOS SDK API 17+）。

## 1. 环境配置（Windows）

1. 安装 HarmonyOS Command Line Tools（验证版本：`6.1.1.280`，内含 HarmonyOS SDK API 24、hvigor 6.24.2、ohpm 6.1.2）。
   本机安装路径：`D:\SDK\HarmonyOS\command-line-tools`。
2. 配置环境变量（用户级已写入）：
   - `OHOS_SDK_HOME=D:\SDK\HarmonyOS\command-line-tools\sdk\default\openharmony`
   - `DEVECO_SDK_HOME=D:\SDK\HarmonyOS\command-line-tools\sdk`
   - `PATH` 追加：`command-line-tools\bin`、`command-line-tools\tool\node`、`sdk\default\openharmony\toolchains`
3. 在 `ohos/local.properties` 配置：
   ```properties
   local.deveco.path=D:/SDK/HarmonyOS/command-line-tools
   ```
4. 首次编译会从 eazytec Maven 仓下载 CPF 定制 Kotlin/Native 编译器、LLVM 与 OHOS sysroot，并从 OHPM 下载
   `@cpf-kmp-cmp/compose`。

## 2. 一键构建

```powershell
powershell -ExecutionPolicy Bypass -File .\ohos\build-harmony.ps1
```

手动步骤：

```powershell
$env:OHOS_SDK_HOME="D:\SDK\HarmonyOS\command-line-tools\sdk\default\openharmony"
$env:DEVECO_SDK_HOME="D:\SDK\HarmonyOS\command-line-tools\sdk"
.\ohos\gradlew.bat -p ohos publishDebugBinariesToHarmonyApp --no-daemon --console=plain
Set-Location ohosApp
ohpm install --all
hvigorw assembleHap --mode module -p product=default -p module=entry@default -p buildMode=debug --no-daemon
```

一键脚本默认生成 ARM64 真机包。手动 Gradle 发布默认包含两种架构。
- `build/harmony/nanxinshiguang-v2.17.0-harmonyos-arm64-debug-unsigned.hap`
- `build/harmony/nanxinshiguang-v2.17.0-harmonyos-arm64-debug-signed-test.hap`（使用 OpenHarmony 内置测试证书签名，
  可用 `hap-sign-tool verify-app` 校验；HarmonyOS NEXT 零售真机安装需在 DevEco Studio 用华为开发者账号重签名）

> 构建注意：发布任务必须拷贝 `prepareComposeResourcesTaskForCommonMain` 生成的
> `build/generated/compose/resourceGenerator/preparedResources/commonMain/composeResources`（含 `values/*.cvr`）。
> 仅拷贝源码 XML 会在设备上报 `Failed to open raw file: .../strings.commonMain.cvr` 导致白屏。

## 3. 共享源码挂载与平台 actual

- 挂载 `../shared/src/commonMain/kotlin`、`../ui-shared/src/commonMain/kotlin` 与 `../ui-shared/src/commonMain/composeResources`。
- NexioUI `0.1.14` 与 SoftGlass `0.1.12` 源码按上游 README 约定放在 `third_party/`，在 OHOS 工程中直接参与编译，
  与 Android/iOS/Desktop 使用同一版本源码；为适配 Kotlin 2.4.21 做了两处无行为变化的最小兼容补丁：
  - 将 Kotlin 2.5 的方括号解构语法改为标准圆括号解构/临时变量；
  - 将 CMP 1.13 新增的 `InputTransformation.maxLengthTrim` 替换为等价的本地 `InputTransformation` 实现。
- `src/ohosMain/kotlin` 提供共享层全部 expect/actual：
  - 存储：`OhosStorageBridge`（默认应用沙箱 `.../files/nanxin_kmp` 与 `.../cache/nanxin_kmp`）；
  - 加密：直接调用 HarmonyOS CryptoArchitectureKit C API（`libohcrypto.so`）实现 AES-128-CBC、AES-GCM、
    SHA-256、MD5、PBKDF2-HMAC-SHA256、P-256 密钥生成（PKCS#8 DER）与 ECDSA 签名（DER）；
    API 20 才引入的 KDF / PKCS#8 私钥编码 / ECDSA 签名符号改为运行时 `dlopen/dlsym` 解析，
    避免 API 17~19 设备因符号缺失导致整个 `libkn.so` 加载失败（`nativeApi is undefined`）；
  - 平台 UI：`OhosPlatformUiHost` 通过 `ohos_bridge.h` 调用 `ohosApp` 的 NAPI 桥接实现 openUrl/copyText/showToast/performHaptic；
  - 网络：Ktor OHOS 移植版 Curl 引擎（`io.ktor:ktor-client-curl:3.5.1-0.1.0-01`，静态内置 libcurl + OpenSSL）；
    CIO 在 OHOS 上不支持 TLS，会报 `TLS sessions are not supported on Native platform`。
    `HttpClientFactory.ohos.kt` 显式检测并设置系统 CA（优先 `/etc/ssl/certs/cacert.pem`，
    回退 `/etc/security/certificates`），避免 HTTPS 报 `CURLE_PEER_FAILED_VERIFICATION`；
    另外 `icard.nuist.edu.cn` 只下发叶证书、缺少 `Xcc Trust OV SSL CA` 中间证书，
    因此把公开中间证书/根证书追加到系统 CA bundle 的私有副本（或使用 rawfile 预置全量公共 CA），
    `network_config.json` 放行 `ns-res.cn` / `meeting.nuist.edu.cn` 明文 HTTP；
    共享 VPN 在 OHOS 暂关闭（与桌面一致）。

## 3.1 本机模拟器（已验证）

- Windows 需启用 `HypervisorPlatform`、`VirtualMachinePlatform` 并重启（本机已启用，`bcdedit hypervisorlaunchtype Auto`）。
- 工具：`D:\SDK\HarmonyOS\command-line-tools\bin\Emulator.bat`（Emulator 6.1.1.200）
- 镜像：`HarmonyOS 6.1.1(24)` Phone（`D:\HarmonyOS\emulator\images`）
- 实例：`nanxin_phone`（`D:\HarmonyOS\emulator\instances`）

```powershell
$em="D:\SDK\HarmonyOS\command-line-tools\bin\Emulator.bat"
& $em -license accept
& $em -start nanxin_phone -instancePath D:\HarmonyOS\emulator\instances -imageRoot D:\HarmonyOS\emulator\images
$hdc="D:\SDK\HarmonyOS\command-line-tools\sdk\default\openharmony\toolchains\hdc.exe"
& $hdc tconn 127.0.0.1:5555
& $hdc -t 127.0.0.1:5555 install -r build\harmony\nanxinshiguang-v2.17.0-harmonyos-arm64-debug-signed-test.hap
& $hdc -t 127.0.0.1:5555 shell aa start -a EntryAbility -b com.wild0408.nanxinshiguang.ohos
```

已在本机模拟器验证：欢迎页/门户绑定面板、引导页、课表首页、服务页、我的页均可正常渲染。
注意：**HOA（Harmony on Android）**只是 Android 上的实验性 HAP 兼容层，不是真鸿蒙运行环境，
不能用于验证依赖 HarmonyOS NAPI/ArkUI/系统库的 Compose 应用。

## 5. 构建耗时与安装包体积说明

- 全量 Kotlin 变更需要重新做 Kotlin/Native 链接：当前共享代码 + Compose/Skiko + 静态 libcurl/OpenSSL
  在双 ABI（`arm64-v8a` + `x86_64`）下各需约 7~8 分钟，合计约 16 分钟；
  这是链接阶段耗时，不是 hvigor 打包（仅约 15~20 秒）。
- 只改 ArkTS / 资源 / `network_config.json` 时不会触发 `libkn.so` 重新链接，脚本整体约 20 秒。
- 一键脚本只对打包副本执行 `llvm-strip`，原始符号留在 `ohos/build/bin`。用 `-KeepSymbols` 可跳过这一步。HAP 压缩原生库，安装时解压，下载大小和设备占用分别统计。
- 默认 `-Abi arm64` 供真机使用。模拟器使用 `-Abi x64`，需要两种架构时显式指定 `-Abi all`。

## 4. 当前已知平台差异

- 系统文件选择器使用 `DocumentViewPicker`，通过 N-API 传递二进制数据。课表 JSON 和加密密钥导入上限为 16 MiB。导出的文件、公告附件与图片保存到用户选择的位置。
- 系统分享/应用内文件预览/系统定位在 OHOS 暂未接线，`OhosPlatformUiHost.capabilities` 保持 false，
  共享 UI 自动隐藏对应入口；后续按端补齐 ArkTS 能力并打开 capability 即可，无需改共享 UI。
- 门户登录暂为共享原生实现，未接入 WebView 兜底。扫码由 Scan Kit 提供，允许从相册选图。
