# 南信拾光 KMP 多端宿主工程规范

本仓库采用 **Kotlin Multiplatform + Compose Multiplatform** 分层架构，所有核心业务模型、网络客户端与 30 个通用页面沉淀在共享模块中，由四个轻量宿主工程按各自平台规范装配系统能力与生命周期。

---

## 1. 模块与目录拓扑

```text
nanxinshiguang/
├── shared/          # 纯 Kotlin 共享域层 / 解析器 / Ktor 网络客户端 / Okio 存储（0 Android 依赖）
│   └── src/
│       ├── commonMain/
│       ├── jvmMain/      # Android 与 Desktop 共用（CIO 引擎 + JCA AES）
│       └── iosMain/      # Apple 平台（Darwin 引擎 + CommonCrypto/CryptoKit 桥接）
│
├── ui-shared/       # Compose Multiplatform 共享 UI 层（NexioUI + SoftGlass + composeResources）
│   └── src/
│       ├── commonMain/   # 30 个共享页面、统一脚手架与跨平台根入口 NanxinMultiplatformRoot
│       ├── androidMain/  # BitmapFactory 解码、状态栏+CaptionBar 避让
│       ├── skikoMain/    # Skia 位图解码、桌面滚轮越界弹性回弹
│       └── iosMain/      # MainViewController (ComposeUIViewController) + IosPlatformUiHost
│
├── app/             # Android 宿主（AGP 9.5.3 · 保持 :app 模块名兼容既有 CI/Release 流水线）
│   └── src/main/kotlin/com/wild0408/nanxinshiguang/
│       ├── MyApplication.kt              # 精简 Koin + WorkManager 宿主入口
│       ├── MainActivity.kt               # 精简 Edge-to-Edge Activity，注入 AndroidPlatformUiHost
│       ├── core/host/                    # AndroidHostBootstrap + AndroidDeepLinkParser
│       ├── core/                         # Android Room3 / DataStore / VPN / OEM 适配 / 导航
│       ├── feature/                      # 仅保留 ViewModel 与少量 Android 专属页面
│       ├── service/                      # 通知、磁贴、通知栏快递监听、后台维护 Worker
│       └── widget/                       # 8 个桌面微件
│
├── desktopApp/      # Windows / macOS / Linux JVM 桌面预览与调试宿主
│   └── src/jvmMain/kotlin/.../desktop/
│       ├── Main.kt
│       └── DesktopPlatformUiHost.kt
│
├── iosApp/          # Apple iOS 16+ SwiftUI 宿主（XcodeGen 驱动，消费 NanxinUiShared.framework）
│   ├── project.yml
│   ├── Configuration/Config.xcconfig
│   └── iosApp/
│       ├── iOSApp.swift
│       ├── IosSecurityBridgeRegistration.swift
│       ├── ContentView.swift
│       └── Info.plist
│
├── ohosApp/         # HarmonyOS NEXT（API 12–14 Stage 模型）DevEco Studio ArkTS 宿主
│   ├── build-profile.json5
│   ├── AppScope/app.json5
│   └── entry/src/main/ets/
│       ├── entryability/EntryAbility.ets
│       ├── platform/OhosPlatformBridge.ets
│       ├── platform/OhosCryptoBridge.ets
│       └── pages/Index.ets
│
└── ohos/            # 独立 ohosArm64 Kotlin/Native 桥接工程（直接挂载 ../shared 与 ../ui-shared 源码）
    ├── settings.gradle.kts
    ├── build.gradle.kts
    └── src/ohosArm64Main/kotlin/.../
        ├── OhosMain.kt
        ├── core/network/HttpClientFactory.ohos.kt
        ├── core/ui/components/DesktopScrollBounce.ohos.kt
        ├── core/platform/Platform.ohos.kt
        ├── core/security/PlatformCrypto.ohos.kt
        ├── core/storage/PlatformStorage.ohos.kt
        └── core/ui/platform/OhosPlatformUiHost.kt / PlatformUiHost.ohos.kt
```

---

## 2. 宿主职责边界与平台能力桥接

所有共享页面均通过 `LocalPlatformUiHost.current` 访问宿主 OS 能力，不直接耦合 Android `Context`、UIKit 或 ArkTS Kit：

| 平台能力 | Android (`:app`) | Desktop (`:desktopApp`) | iOS (`iosApp`) | HarmonyOS (`ohosApp` + `ohos`) |
| --- | --- | --- | --- | --- |
| 根入口 | `MainActivity` → `NanxinApp` | `MainKt` → `DesktopMainTabShell` | `iOSApp.swift` → `MainViewController()` | `EntryAbility.ets` → `Index.ets` (`XComponent`) → `NanxinOhosRoot()` |
| `PlatformUiHost` | `AndroidPlatformUiHost` | `DesktopPlatformUiHost` | `IosPlatformUiHost` (UIKit) | `OhosPlatformUiHost` → `OhosPlatformBridge.ets` |
| HTTP 引擎 | Ktor CIO | Ktor CIO | Ktor Darwin | `HttpClientFactory.ohos.kt`（CIO 模板，待 Ktor-OHOS 移植制品） |
| AES-GCM / 口令加密 | `javax.crypto` (`jvmMain`) | `javax.crypto` (`jvmMain`) | Swift CryptoKit 桥接（`IosSecurityBridgeRegistration.swift`） | `OhosSecurityBridge`（`OhosCryptoBridge.ets`） |
| AES-128-CBC | `javax.crypto` (`jvmMain`) | `javax.crypto` (`jvmMain`) | `CommonCrypto` (`iosMain`) | `OhosCryptoBridge`（`OhosCryptoBridge.ets`） |
| 系统专属扩展 | 微件 / 磁贴 / 短信 / 通知监听 / CameraX / 支付宝 | 滚轮弹性回弹 / 窗口自适应 | 预留 WidgetKit / AVFoundation | 预留 FormExtensionAbility / Scan Kit |

---

## 3. 常用多端构建与校验命令

```bash
# 全量单元测试 + 22 项架构边界守卫（Windows / macOS / Linux 通用）
./gradlew :shared:jvmTest :ui-shared:jvmTest :desktopApp:compileKotlinJvm :app:testDebugUnitTest

# 运行桌面端实时预览
./gradlew :desktopApp:run

# 构建 Android Release 分包 APK
./gradlew :app:assembleRelease

# macOS 构建 iOS 静态框架并生成 Xcode 工程
./gradlew :ui-shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true
cd iosApp && xcodegen generate
```

## 4. iOS / HarmonyOS 适配现状与外部阻塞

### iOS

- **已通过 macOS CI 编译链接验证**：`ComposeUIViewController` 宿主入口、UIKit 平台能力桥接（链接 / 剪贴板 / 分享 / Toast / 触觉 / 文档选择器与系统保存面板）、`Application Support` 存储目录、Ktor Darwin 引擎、CommonCrypto 摘要与口令派生、CryptoKit 安全桥接（AES-GCM / P-256 PKCS#8 / ECDSA DER 签名，启动时由 `iOSApp.init()` 注册），以及共享门户账户页的加密密钥文件导入导出。
- **CI 门禁已收紧为必过**：`.github/workflows/ios-shared-check.yml` 在 `macos-latest` 上依次验证 `:shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true`、`:ui-shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true`、`xcodegen generate` 与 `xcodebuild` arm64 模拟器构建，均已实际通过。
- **iOS 依赖已解除阻塞（已通过 macOS CI 验证）**：NexioUI `0.1.14` / SoftGlass `0.1.12` 已改由上游 `maven-repo` 分支提供 `android / jvm / iosArm64 / iosSimulatorArm64` 全变体（上游 maven-repo 无 `maven-metadata.xml`，必须使用固定版本）。`settings.gradle.kts` 在 `jitpack.io` 之前配置了 `https://raw.githubusercontent.com/HaoZai000/NexioUI/maven-repo`（主）与 `https://cdn.jsdelivr.net/gh/HaoZai000/NexioUI@maven-repo`（备用镜像；实测 jsDelivr 对部分 jar 制品返回 403，故 raw GitHub 置于首位），并按 group 精确过滤。制品由 Kotlin `2.5.0` / Compose Multiplatform `1.13.0` 编译，因此工程工具链升级为 Kotlin `2.5.0`、Compose Multiplatform `1.13.0`、AGP `9.5.3`、Gradle `9.9.3`、`compileSdk 37.1`（`compileSdk { version = release(37) { minorApiLevel = 1 } }`，`targetSdk 37`、`minSdk 26`）。Windows 本机验证 Android/JVM 构建、测试与 lint，macOS CI 验证 `:shared` / `:ui-shared` 链接与 Xcode 模拟器构建。CryptoKit 实际登录、文档选择器 / 存储面板与 SoftGlass 实时着色器的运行时交互仍需在模拟器/真机验收。

### 跨平台共享增强

- **二维码生成**：`:shared` 提供纯 Kotlin QR Code Model 2 编码器（UTF-8 字节模式、版本 1–40、L/M/Q/H、自动掩码），`:ui-shared` 提供 Android `Bitmap` 与 Skiko `Image` 两种 `renderQrImageBitmap` 实现；桌面端与鸿蒙宿主已接入 `PlatformUiHost.generateQrBitmap`，iOS 复用 skikoMain actual。
- **门户密钥文件导入导出**：`PlatformUiHost` 新增 `pickFileBytes` / `saveFileBytes` 与 `supportsKeyFileTransfer` 能力位；iOS 通过 `UIDocumentPickerViewController` 导入、`UIActivityViewController` 存储/分享导出，共享根入口的门户账户页已接线导出/导入口令弹窗，并已通过 macOS CI 编译链接验证。
- **欢迎引导与关于页对齐**：新增共享 `SharedOnboardingHost`（欢迎页、启动主页选择、功能展示、收尾动画）并持久化 `hasCompletedOnboarding`；关于与更多页启用重播引导、系统诊断页与开源许可页。
- **信息公告详情页**：迁移公告详情解析到 `:shared`（标题/元信息/正文 blocks/图片/附件/校内网受限检测），新增共享 `BulletinDetailContent` + `LiveBulletinDetail`，对齐 Android 点击全屏预览、长按聚焦保存、附件下载缓存与系统预览/分享；新增 `SharedBulletinRepository` 对齐 Android 持久化缓存、服务端搜索、分页解析、图片/附件磁盘缓存与错误文案。
- **校园一卡通**：迁移 Android 原生充值/挂失/解挂/限额/安全键盘流程到共享 `SharedCampusCardRechargeController`，iOS/桌面可直接完成支付与二维码保存。
- **校园地图**：共享地图支持当前位置、定位跟随与步行导航进度；iOS 通过 `PlatformUiHost.startLocationUpdates` + CoreLocation Swift 桥接实现。
- **HarmonyOS NEXT**：`ohos/` 已升级为独立 CPF-KMP-CMP 构建（Kotlin `2.4.21-0.1.0` / CMP `1.12.0-0.1.0` / Ktor OHOS 移植版），直接挂载 `:shared` + `:ui-shared` 源码与 Compose 资源；`ohosApp/` 通过 `@cpf-kmp-cmp/compose` + NAPI（`libentry.so` / `libkn.so`）渲染完全相同的共享根 UI；平台 actual 已实现存储、CryptoArchitectureKit 原生加密（AES-CBC/GCM、SHA256、MD5、PBKDF2、P-256/ECDSA）及 toast/openUrl/剪贴板/触觉桥接；已完成开发工具链配置并构建测试签名 HAP。
- **扫码登录电脑端**：新增共享 `PortalQrHelper`/`KtorPortalSession.authorizePortalQr`/`confirmPortalQr` 与 `SharedPortalQrScanSheet`；iOS 通过 Swift AVFoundation 扫码桥接（`IosQrScannerBridgeRegistration.swift`）实现相机扫码，并补充 `NSCameraUsageDescription`。
- **iOS 真机修复**：保留原有 Liquid Glass 顶栏/底栏效果；共享根首屏 Tab 跟随“启动主页”设置；修复 Ktor Darwin 多 `Set-Cookie` 合并头丢失导致的 MFA 新设备校验失败，并补齐 MFA 日志/重试；校园公交改用 `www.ns-res.cn` 域名 + 限定域名 ATS 例外 + 友好短错误提示；补齐 1024×1024 iOS AppIcon、共享真实应用图标与 LaunchScreen 声明，修正 `CFBundlePackageType=APPL`；共享根采用路由栈保活下层页面以保留滚动位置；补齐课表加号/更多菜单/课表转换/课表管理与服务页、设置页、7MA 扫码入口。iDroid `classicMode=6` 黑边需升级到含上游 PR #4460 的版本（beta `0.12.0-89+`），非 App 配置问题。

### HarmonyOS

- **源码就绪（尚未在 OHOS 工具链实编验证）**：ArkTS Stage 宿主骨架（沉浸式全屏 / 避让区同步 / 深浅色监听）、`OhosPlatformBridge.ets`（打开链接 / 剪贴板 / Toast / 触觉 / 沙箱目录读取）、`OhosCryptoBridge.ets`（随机数 / 摘要 / AES-GCM / PBKDF2 / P-256 / ECDSA / AES-128-CBC）、`ohos/` Kotlin/Native 侧全部 21 个 expect actual（网络、存储、安全、平台 UI、窗口尺寸、顶部安全区、滚动透传）与桥接注册入口。
- **待解锁**：需接入 `kotlin-ohos` / Compose-OHOS（如 ovCompose）工具链并替换 `ohos/build.gradle.kts` 占位版本；官方 Ktor 与 JitPack 上的 NexioUI / SoftGlass 暂无 `ohosArm64` 制品；Kotlin/Native `@CName` C 导出层、N-API C++ 胶水层与 `libnanxin_ohos.so` 尚未生成，`ohosApp` 仍保持 `nativeComposeReady = false` 占位页。完整说明见 `ohos/README.md` 与 `ohosApp/README.md`。
