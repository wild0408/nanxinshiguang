# 南信拾光 iOS 宿主工程（`iosApp`）

本目录为 **Compose Multiplatform iOS** 宿主骨架，复用根目录的 `:shared` 与 `:ui-shared`（打包为静态框架 `NanxinUiShared.framework`）。

## 目录结构

- `project.yml`：XcodeGen 工程声明（含 `embedAndSignAppleFrameworkForXcode` 预构建脚本；`iosApp` 目录下新增 Swift 文件会被自动纳入 Sources）
- `Configuration/Config.xcconfig`：Bundle ID、版本号与 iOS 16.0 最低系统版本配置
- `iosApp/iOSApp.swift`：SwiftUI `@main` 应用入口，启动时先注册 CryptoKit 安全桥接，再调用 `MainViewControllerKt.initializeIosPlatform`
- `iosApp/IosSecurityBridgeRegistration.swift`：iOS 宿主安全桥接（CryptoKit + Security），实现 AES-GCM、P-256 密钥生成与 ECDSA 签名并注入 KMP 层
- `iosApp/ContentView.swift`：`UIViewControllerRepresentable` 全屏沉浸式挂载 `MainViewControllerKt.MainViewController()`
- `iosApp/Info.plist`：已开启 `CADisableMinimumFrameDurationOnPhone`（120Hz ProMotion 高刷渲染）与中繁英三语声明

## 已完成项

- **共享根入口挂载**：`ui-shared/src/iosMain/.../MainViewController.kt` 已通过 `ComposeUIViewController` 挂载 `NanxinMultiplatformRoot`，并注入 `IosPlatformUiHost`。
- **安全桥接注入**：
- Kotlin 入口 `MainViewControllerKt.installIosSecurityHostBridge(...)` 安装 `IosSecurityBridge` 的四个 delegate；该入口位于 `MainViewController.kt`，因此 Swift 导出类名与既有 `initializeIosPlatform` 一样稳定为 `MainViewControllerKt`。
- Swift 侧 `IosSecurityBridgeRegistration.register()` 在 `iOSApp.init()` 中、`initializeIosPlatform(...)` 之前调用，保证应用启动即完成注入。
  - `PlatformCrypto.ios.kt` 中 SHA-256 / MD5 / PBKDF2 / 安全随机数仍走 CommonCrypto / Security；AES-GCM、P-256 密钥生成与 ECDSA 签名走 Swift CryptoKit 实现。
- **平台 UI Host 修复**：`IosPlatformUiHost.shareText` 为 iPad 的 `UIActivityViewController` 设置 `popoverPresentationController.sourceView/sourceRect`，避免 popover 缺少锚点导致 UIKit 抛异常崩溃。
- **统一门户密钥文件导入导出（iOS）**：
  - `PlatformCapabilities.supportsKeyFileTransfer` 仅由 `IosPlatformUiHost` 置为 `true`，共享根入口 `NanxinMultiplatformRoot` 据此为门户账户页接入导出/导入回调与导入口令弹窗（PBKDF2 + AES-GCM 加密文件格式与 Android / Desktop / 鸿蒙互通）。
  - 导入：`pickFileBytes` 使用 `UIDocumentPickerViewController(documentTypes = ["public.json", "public.text", "public.data"], inMode = UIDocumentPickerModeImport)` 调起系统文件选择器，通过 `IosDocumentPickerDelegate`（宿主侧强引用防弱引用提前释放，一次性保护防重复回调）读取所选 URL；读取前调用 `startAccessingSecurityScopedResource()` 并在 `finally` 中按需 `stopAccessingSecurityScopedResource()`，使用 `NSData.dataWithContentsOfURL` 转 `ByteArray`，取消/失败回调 `null`，业务回调统一 `dispatch_async` 切回主线程。
  - 导出：`saveFileBytes` 将字节写入 `NSTemporaryDirectory()` 下的临时文件（文件名经 `sanitizeExportFileName` 过滤路径分隔符、控制字符、`.`/`..` 等避免路径穿越），再用 `UIActivityViewController(activityItems = listOf(tempUrl))` 让用户“存储到文件”或分享；iPad 同样设置 popover 的 `sourceView/sourceRect`（缺少锚点视图时直接失败并清理临时文件），在 `completionWithItemsHandler` 中仅回调一次、清理临时文件并回传成功/取消结果。
  - 说明：受限于当前 Windows 开发环境，以上 UIKit / Foundation Kotlin/Native 绑定（如 `UIDocumentPickerDelegateProtocol` 方法签名、`NSData.dataWithBytes`/`dataWithContentsOfURL`、`dispatch_async` 主队列切换）**尚未在 macOS/Xcode 实编译与真机验证**，需在 macOS 上执行 `:ui-shared` 链接与 Xcode 构建并实机验证选择/保存/取消/iPad popover 交互。
- **手动 CI 工作流**：`.github/workflows/ios-shared-check.yml` 支持 `workflow_dispatch`，在 `macos-latest` 上使用 JDK 21 依次运行 `:shared:linkDebugFrameworkIosSimulatorArm64` 与 `:ui-shared:linkDebugFrameworkIosSimulatorArm64`（均带 `-Pnanxin.ios=true`）验证 iOS 共享层可编译链接；保留可选 XcodeGen `project.yml` 生成与 `xcodebuild` 模拟器构建步骤（`continue-on-error`，暂不设为红门禁，待真实 macOS CI 结果稳定后再收紧）。

## 安全桥接格式与失败语义（与 Android/JVM 互通）

| 能力 | 实现 | 与 Android/JVM 兼容格式 |
| --- | --- | --- |
| AES-GCM 加解密 | CryptoKit `AES.GCM`（128-bit Tag） | 密文布局严格为 `ciphertext \|\| tag(16B)`（不含 nonce），对应 JCA `AES/GCM/NoPadding`；IV/密钥长度与既有业务一致（通常 12 字节 IV、256-bit 密钥） |
| P-256 密钥生成 | CryptoKit `P256.Signing.PrivateKey`（`SecRandomCopyBytes` 生成随机标量） | 公钥 X/Y 各固定 32 字节大端坐标（取自 x9.63 非压缩点 `0x04 \|\| X \|\| Y`）；私钥为手写 ASN.1 构造的标准 PKCS#8 DER（外层 `PrivateKeyInfo` + 内层 SEC1 `ECPrivateKey`，含 `[0]` 曲线参数与 `[1]` 非压缩公钥），可被 JVM/Android `KeyFactory.getInstance("EC")` 解析 |
| ECDSA 签名 | CryptoKit `P256.Signing.PrivateKey.signature(for:)`（SHA-256） | 使用小型 ASN.1 解析器从 PKCS#8 DER 提取 32 字节私钥标量（兼容 JVM/Android 生成的可选 `[0] parameters`、`[1] publicKey` 字段及前导零），输出 `derRepresentation`，即与 JCA `SHA256withECDSA` 一致的 ASN.1 DER `(r, s)` 签名 |

**失败策略**：Swift 闭包内部捕获所有错误并返回空 `KotlinByteArray`（密钥生成返回全空材料），由 Kotlin 侧 `PlatformCrypto.ios.kt` 校验空结果并抛出可捕获的 Kotlin 异常（`aesGcmDecrypt` 失败时与 JVM/Android 一样以异常暴露；业务层普遍 `runCatching` 处理），不会因 Swift 未捕获错误导致 App 崩溃。注意：当前桥接约定对解密空结果一律按失败处理，而业务层加解密本身拒绝空明文，因此不受影响。

> 以上 Swift/CryptoKit 实现因当前开发环境为 Windows，**尚未在 macOS/Xcode 实际编译与运行验证**；需按下方命令在 macOS 上验证，尤其关注 PKCS#8 DER 与 DER 签名的跨端互通及 Swift 导出符号命名（`MainViewControllerKt.installIosSecurityHostBridge(...)`、`EcP256KeyPair`、`KotlinByteArray`）。

## iOS 依赖制品与工具链要求（已接入上游 maven-repo）

- **NexioUI / SoftGlass 已改用上游 `maven-repo` 分支发布的含 iOS 变体制品**（JitPack 上仍未发布 iOS 变体）：
  - 仓库地址：`https://raw.githubusercontent.com/HaoZai000/NexioUI/maven-repo`（主）与 `https://cdn.jsdelivr.net/gh/HaoZai000/NexioUI@maven-repo`（备用镜像，实测 jsDelivr 对部分 jar 制品返回 403，故 raw GitHub 置于首位），配置在 `settings.gradle.kts` 中 `jitpack.io` 之前，并分别以 content filter 仅匹配 `com.github.HaoZai000.NexioUI` 与 `com.github.HaoZai000.SoftGlass`。
  - 固定版本（该 maven-repo 无 `maven-metadata.xml`，请勿使用动态版本）：NexioUI `0.1.14`、SoftGlass `0.1.12`。两者均提供 `android / jvm / iosArm64 / iosSimulatorArm64` 全变体（klib manifest 为 `compiler_version=2.5.0`，依赖 Compose `1.13.0` 与 `kotlin-stdlib:2.5.0`）；NexioUI `0.1.14` 的 POM 依赖 SoftGlass `0.1.11`，本工程直接声明 `0.1.12` 并由 Gradle 统一解析升级。
  - 兼容工具链：Kotlin `2.5.0`、Compose Multiplatform `1.13.0`、AGP `9.5.3`、Gradle `9.9.3`、`compileSdk 37.1`（AGP 9.5 新 DSL：`compileSdk { version = release(37) { minorApiLevel = 1 } }`）、`targetSdk 37`、`minSdk 26`。
- **解锁状态**：`:ui-shared` 的 iOS 依赖解析阻塞已由上游 maven-repo 制品解除，手动工作流已加入 `:ui-shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true` 必过步骤；但当前开发环境为 Windows，**尚未在 macOS 上实际运行 `:ui-shared` 链接与 Xcode 构建验证**，需由 macOS 本机或 GitHub Actions `macos-latest` 首次实跑确认（可选 `xcodegen` / `xcodebuild` 步骤暂以 `continue-on-error` 观察）。

## macOS / Xcode 构建步骤

```bash
# 1. 安装 XcodeGen（仅首次）
brew install xcodegen

# 2. 生成 Xcode 工程
cd iosApp
xcodegen generate

# 3. 命令行预验证 :shared iOS 共享层（macOS）
cd ..
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true

# 4. 链接 :ui-shared iOS 共享 UI 框架（已接入上游 maven-repo iOS 制品，仍需 macOS 实跑验证）
./gradlew :ui-shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true
open iosApp/iosApp.xcodeproj
```

手动触发验证工作流：GitHub Actions → **iOS Shared Framework Check** → Run workflow（文件：`.github/workflows/ios-shared-check.yml`；不参与 PR 门禁）。

> 说明：根目录 Gradle 默认关闭 iOS 目标（`nanxin.ios=false`），以确保 Windows / Linux 日常 Android 与桌面端构建无需 Apple 工具链；macOS 与 Xcode 预构建脚本均通过 `-Pnanxin.ios=true` 显式开启。
