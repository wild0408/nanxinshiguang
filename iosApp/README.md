# 南信拾光 iOS 宿主工程（`iosApp`）

本目录为 **Compose Multiplatform iOS** 宿主骨架，复用根目录的 `:shared` 与 `:ui-shared`（打包为静态框架 `NanxinUiShared.framework`）。

## 目录结构

- `project.yml`：XcodeGen 工程声明（含 `embedAndSignAppleFrameworkForXcode` 预构建脚本；`iosApp` 目录下新增 Swift 文件会被自动纳入 Sources）
- `Configuration/Config.xcconfig`：Bundle ID、版本号与 iOS 16.0 最低系统版本配置
- `iosApp/iOSApp.swift`：SwiftUI `@main` 应用入口，启动时先注册 CryptoKit 安全桥接，再调用 `MainViewControllerKt.initIosPlatform`
- `iosApp/IosSecurityBridgeRegistration.swift`：iOS 宿主安全桥接（CryptoKit + Security），实现 AES-GCM、P-256 密钥生成与 ECDSA 签名并注入 KMP 层
- `iosApp/ContentView.swift`：`UIViewControllerRepresentable` 全屏沉浸式挂载 `MainViewControllerKt.MainViewController()`
- `iosApp/Info.plist`：已开启 `CADisableMinimumFrameDurationOnPhone`（120Hz ProMotion 高刷渲染）与中繁英三语声明

## 已完成项

- **共享根入口挂载**：`ui-shared/src/iosMain/.../MainViewController.kt` 已通过 `ComposeUIViewController` 挂载 `NanxinMultiplatformRoot`，并注入 `IosPlatformUiHost`。
- **安全桥接注入**：
  - Kotlin 入口 `MainViewControllerKt.installIosSecurityHostBridge(...)` 安装 `IosSecurityBridge` 的四个 delegate；该入口位于 `MainViewController.kt`，因此 Swift 导出类名与既有 `initIosPlatform` 一样稳定为 `MainViewControllerKt`。
  - Swift 侧 `IosSecurityBridgeRegistration.register()` 在 `iOSApp.init()` 中、`initIosPlatform(...)` 之前调用，保证应用启动即完成注入。
  - `PlatformCrypto.ios.kt` 中 SHA-256 / MD5 / PBKDF2 / 安全随机数仍走 CommonCrypto / Security；AES-GCM、P-256 密钥生成与 ECDSA 签名走 Swift CryptoKit 实现。
- **平台 UI Host 修复**：`IosPlatformUiHost.shareText` 为 iPad 的 `UIActivityViewController` 设置 `popoverPresentationController.sourceView/sourceRect`，避免 popover 缺少锚点导致 UIKit 抛异常崩溃。
- **统一门户密钥文件导入导出（iOS）**：
  - `PlatformCapabilities.supportsKeyFileTransfer` 仅由 `IosPlatformUiHost` 置为 `true`，共享根入口 `NanxinMultiplatformRoot` 据此为门户账户页接入导出/导入回调与导入口令弹窗（PBKDF2 + AES-GCM 加密文件格式与 Android / Desktop / 鸿蒙互通）。
  - 导入：`pickFileBytes` 使用 `UIDocumentPickerViewController(documentTypes = ["public.json", "public.text", "public.data"], inMode = UIDocumentPickerModeImport)` 调起系统文件选择器，通过 `IosDocumentPickerDelegate`（宿主侧强引用防弱引用提前释放，一次性保护防重复回调）读取所选 URL；读取前调用 `startAccessingSecurityScopedResource()` 并在 `finally` 中按需 `stopAccessingSecurityScopedResource()`，使用 `NSData.dataWithContentsOfURL` 转 `ByteArray`，取消/失败回调 `null`，业务回调统一 `dispatch_async` 切回主线程。
  - 导出：`saveFileBytes` 将字节写入 `NSTemporaryDirectory()` 下的临时文件（文件名经 `sanitizeExportFileName` 过滤路径分隔符、控制字符、`.`/`..` 等避免路径穿越），再用 `UIActivityViewController(activityItems = listOf(tempUrl))` 让用户“存储到文件”或分享；iPad 同样设置 popover 的 `sourceView/sourceRect`（缺少锚点视图时直接失败并清理临时文件），在 `completionWithItemsHandler` 中仅回调一次、清理临时文件并回传成功/取消结果。
  - 说明：受限于当前 Windows 开发环境，以上 UIKit / Foundation Kotlin/Native 绑定（如 `UIDocumentPickerDelegateProtocol` 方法签名、`NSData.dataWithBytes`/`dataWithContentsOfURL`、`dispatch_async` 主队列切换）**尚未在 macOS/Xcode 实编译与真机验证**，需在 macOS 上执行 `:ui-shared` 链接与 Xcode 构建并实机验证选择/保存/取消/iPad popover 交互。
- **手动 CI 工作流**：`.github/workflows/ios-shared-check.yml` 支持 `workflow_dispatch`，在 `macos-latest` 上使用 JDK 21 运行 `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true`，验证 `:shared` 的 iosMain 层可编译链接（可选校验 XcodeGen `project.yml` 生成，且不设为红门禁）。

## 安全桥接格式与失败语义（与 Android/JVM 互通）

| 能力 | 实现 | 与 Android/JVM 兼容格式 |
| --- | --- | --- |
| AES-GCM 加解密 | CryptoKit `AES.GCM`（128-bit Tag） | 密文布局严格为 `ciphertext \|\| tag(16B)`（不含 nonce），对应 JCA `AES/GCM/NoPadding`；IV/密钥长度与既有业务一致（通常 12 字节 IV、256-bit 密钥） |
| P-256 密钥生成 | CryptoKit `P256.Signing.PrivateKey`（`SecRandomCopyBytes` 生成随机标量） | 公钥 X/Y 各固定 32 字节大端坐标（取自 x9.63 非压缩点 `0x04 \|\| X \|\| Y`）；私钥为手写 ASN.1 构造的标准 PKCS#8 DER（外层 `PrivateKeyInfo` + 内层 SEC1 `ECPrivateKey`，含 `[0]` 曲线参数与 `[1]` 非压缩公钥），可被 JVM/Android `KeyFactory.getInstance("EC")` 解析 |
| ECDSA 签名 | CryptoKit `P256.Signing.PrivateKey.signature(for:)`（SHA-256） | 使用小型 ASN.1 解析器从 PKCS#8 DER 提取 32 字节私钥标量（兼容 JVM/Android 生成的可选 `[0] parameters`、`[1] publicKey` 字段及前导零），输出 `derRepresentation`，即与 JCA `SHA256withECDSA` 一致的 ASN.1 DER `(r, s)` 签名 |

**失败策略**：Swift 闭包内部捕获所有错误并返回空 `KotlinByteArray`（密钥生成返回全空材料），由 Kotlin 侧 `PlatformCrypto.ios.kt` 校验空结果并抛出可捕获的 Kotlin 异常（`aesGcmDecrypt` 失败时与 JVM/Android 一样以异常暴露；业务层普遍 `runCatching` 处理），不会因 Swift 未捕获错误导致 App 崩溃。注意：当前桥接约定对解密空结果一律按失败处理，而业务层加解密本身拒绝空明文，因此不受影响。

> 以上 Swift/CryptoKit 实现因当前开发环境为 Windows，**尚未在 macOS/Xcode 实际编译与运行验证**；需按下方命令在 macOS 上验证，尤其关注 PKCS#8 DER 与 DER 签名的跨端互通及 Swift 导出符号命名（`MainViewControllerKt.installIosSecurityHostBridge(...)`、`EcP256KeyPair`、`KotlinByteArray`）。

## 已知外部阻塞（非本仓库代码可修复）

- **NexioUI 0.1.10 / SoftGlass 0.1.8 尚未发布 iOS（Kotlin/Native）变体**，仅提供 android/jvm 制品。因此 `-Pnanxin.ios=true` 下：
  - `:shared:linkDebugFrameworkIosSimulatorArm64` 可正常验证（不依赖上述库，已配置手动工作流）；
  - `:ui-shared:linkDebugFrameworkIosSimulatorArm64` / `:ui-shared:embedAndSignAppleFrameworkForXcode` 会因依赖解析缺少 iOS 变体而失败，Xcode 完整构建需待上游发布 iOS 制品或替换依赖后解锁，当前不伪造绕过方案。
- 解锁条件：NexioUI、SoftGlass（及其 iOS 所需传递依赖）发布包含 `iosArm64` / `iosSimulatorArm64` 变体的制品后，再执行下述 `:ui-shared` 链接与 Xcode 构建验证。

## macOS / Xcode 构建步骤

```bash
# 1. 安装 XcodeGen（仅首次）
brew install xcodegen

# 2. 生成 Xcode 工程
cd iosApp
xcodegen generate

# 3. 命令行预验证 :shared iOS 共享层（待 macOS / 手动 CI 首次实跑确认）
cd ..
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true

# 4. 待 NexioUI / SoftGlass 发布 iOS 变体后，再验证 :ui-shared 框架与 Xcode 构建
./gradlew :ui-shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true
open iosApp/iosApp.xcodeproj
```

手动触发验证工作流：GitHub Actions → **iOS Shared Framework Check** → Run workflow（文件：`.github/workflows/ios-shared-check.yml`；不参与 PR 门禁）。

> 说明：根目录 Gradle 默认关闭 iOS 目标（`nanxin.ios=false`），以确保 Windows / Linux 日常 Android 与桌面端构建无需 Apple 工具链；macOS 与 Xcode 预构建脚本均通过 `-Pnanxin.ios=true` 显式开启。
