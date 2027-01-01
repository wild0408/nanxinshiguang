# 南信拾光 KMP 多端宿主工程规范

本仓库采用 **Kotlin Multiplatform + Compose Multiplatform** 分层架构，四端共用主标签布局与业务页面组件。Android 继续通过原生路由和 ViewModel 绑定数据，Desktop、iOS、HarmonyOS 共用跨端根入口。

---

## 1. 模块与目录拓扑

```text
nanxinshiguang/
├── third_party/     # 本地 KMP UI 基础设施子工程（供四端统一编译）
│   ├── softglass/   # 液态玻璃 / 材质着色器引擎
│   └── nexioui/     # NexioUI 跨平台组件库与形变转场
│
├── shared/          # 纯 Kotlin 共享域层 / 解析器 / Ktor 业务客户端 / Okio 存储（0 Android 依赖）
│   └── src/
│       ├── commonMain/   # 全部业务模型、解析器、Ktor 客户端（公告/图书馆/公交/一卡通/电费/预约/PU/7MA/快递/地图/VPN）
│       ├── commonTest/   # 跨平台共享单元测试
│       ├── jvmMain/      # Android 与 Desktop 共用（CIO 引擎 + JCA AES）
│       └── iosMain/      # Apple 平台（Darwin 引擎 + CommonCrypto/CryptoKit 桥接）
│
├── ui-shared/       # Compose Multiplatform 共享 UI 与状态控制器层（composeResources）
│   └── src/
│       ├── commonMain/kotlin/com/wild0408/nanxinshiguang/
│       │   ├── app/
│       │   │   ├── NanxinMultiplatformApp.kt       # 跨平台统一根入口 NanxinMultiplatformRoot
│       │   │   ├── SharedMainTabShell.kt           # 4 主 Tab 外壳与共享底栏/侧栏
│       │   │   ├── MainTabScaffold.kt              # 四端共用主 Tab 脚手架（含 Android）
│       │   │   ├── SharedRoute.kt                  # 跨端路由定义
│       │   │   ├── SharedRootDialogs.kt            # 根级弹窗/浮层（门户绑定/课程编辑/扫码/引导页）
│       │   │   ├── MultiplatformBackgroundEffects.kt # 每日自动同步、提醒排程、分享导入副作用
│       │   │   ├── navigation/                     # 二级路由宿主（SharedSecondaryRouteHost / SharedSettingsRouteHost）
│       │   │   ├── screens/                        # 跨端业务宿主页（LiveBulletin / LiveMaps / StudyServices / CardServices / ScheduleTools）
│       │   │   └── services/                       # 组合服务状态与缓存（CampusServices / AcademicServicesState / CampusCardServicesState / SharedFeatureCache）
│       │   ├── core/ui/                            # 共享主题、PlatformUiHost、通用组件、ConcurrentMorphOverlayHost
│       │   └── feature/*/ui/                       # 共享页面组件与跨端状态控制器（BusMapController / FreeClassroomController / LibraryController / BulletinController / CampusMapController / CampusBookingController / PocketUniController）
│       ├── androidMain/  # BitmapFactory 解码、PlatformEmbeddedWebView (WebView)、状态栏避让
│       ├── skikoMain/    # Skia 位图解码、桌面滚轮越界弹性回弹
│       ├── iosMain/      # MainViewController + IosPlatformUiHost + WKWebView
│       └── jvmTest/      # 共享控制器单元测试（SharedControllersTest）
│
├── app/             # Android 宿主（AGP 9.5.3 · 保持 :app 模块名兼容既有 CI/Release 流水线）
│   └── src/main/kotlin/com/wild0408/nanxinshiguang/
│       ├── MyApplication.kt              # 精简 Koin + WorkManager 宿主入口
│       ├── MainActivity.kt               # 精简 Edge-to-Edge Activity，注入 AndroidPlatformUiHost
│       ├── core/host/                    # AndroidHostBootstrap + AndroidDeepLinkParser
│       ├── core/navigation/              # NanxinApp + SecondaryScreenHost + ThinFeatureScreenBindings + SettingsAndGradeScreenBindings
│       ├── core/network/                 # CampusVpnGateway + CampusRequest + AndroidBulletinHttpTransport + AndroidLibraryHttpTransport
│       ├── core/                         # Android Room / DataStore / SecureCrypto / OEM 适配
│       ├── feature/                      # ViewModel 绑定、Android 本地存储适配与平台专属页面
│       ├── service/                      # 通知、磁贴、通知栏快递监听、后台维护 Worker
│       └── widget/                       # 8 个桌面微件
│
├── desktopApp/      # Windows / macOS / Linux JVM 桌面宿主（含 MSI/DMG/DEB 打包配置）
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
│       ├── IosVpnSocketBridgeRegistration.swift
│       ├── ContentView.swift
│       └── Info.plist
│
├── ohosApp/         # HarmonyOS NEXT（API 17+ Stage 模型）DevEco Studio ArkTS 宿主
│   ├── build-profile.json5
│   ├── AppScope/app.json5
│   └── entry/src/main/ets/
│       ├── entryability/EntryAbility.ets
│       ├── platform/OhosPlatformBridge.ets
│       ├── platform/OhosCryptoBridge.ets
│       ├── platform/OhosVpnTlsBridge.ets
│       └── pages/Index.ets
│
├── ohos/            # 独立 ARM64 / x64 Kotlin/Native 桥接工程（直接挂载 ../shared 与 ../ui-shared 源码）
│   ├── settings.gradle.kts
│   ├── build.gradle.kts
│   ├── build-harmony.ps1
│   └── src/ohosMain/kotlin/.../
│       ├── OhosMain.kt
│       ├── core/network/HttpClientFactory.ohos.kt
│       ├── core/vpn/VpnPlatform.ohos.kt
│       └── core/ui/platform/OhosPlatformUiHost.kt / OhosNotificationBridge.kt
│
├── tools/           # 版本号同步、Changelog 生成、Gitee Release 同步、图标生成脚本
└── docs/            # 架构规范、设计文档与协议审计记录
```

---

## 2. 宿主职责边界与平台能力桥接

所有共享页面均通过 `LocalPlatformUiHost.current` 访问宿主 OS 能力，不直接耦合 Android `Context`、UIKit 或 ArkTS Kit：

| 平台能力 | Android (`:app`) | Desktop (`:desktopApp`) | iOS (`iosApp`) | HarmonyOS (`ohosApp` + `ohos`) |
| --- | --- | --- | --- | --- |
| 根入口 | `MainActivity` → `NanxinApp` | `MainKt` → `NanxinMultiplatformRoot` | `iOSApp.swift` → `MainViewController()` | `EntryAbility.ets` → `Index.ets` (`XComponent`) → `NanxinOhosRoot()` |
| `PlatformUiHost` | `AndroidPlatformUiHost` | `DesktopPlatformUiHost` | `IosPlatformUiHost` (UIKit) | `OhosPlatformUiHost` → `OhosPlatformBridge.ets` |
| HTTP 引擎 | Ktor CIO | Ktor CIO | Ktor Darwin | `HttpClientFactory.ohos.kt`（Curl + 本地 VPN 代理支持） |
| 校园 VPN | `VpnPlatform.jvm.kt`（OkHttp/SSLSocket + 本地代理） | `VpnPlatform.jvm.kt`（本地代理） | `VpnPlatform.ios.kt`（NWConnection TLS + 本地代理） | `VpnPlatform.ohos.kt`（POSIX 回环 + `OhosVpnTlsBridge.ets` `TLSSocket`） |
| 应用内附件预览 | 系统 FileProvider / 默认查看器 | `Desktop.getDesktop().open` | `QLPreviewController`（QuickLook） | `@kit.PreviewKit`（`filePreview.openPreview`） |
| 公告内嵌网页 | `PlatformEmbeddedWebView`（`WebView`） | 外部浏览器卡片 | `PlatformEmbeddedWebView`（`WKWebView`） | 外部浏览器卡片 |
| AES-GCM / 口令加密 | `javax.crypto` (`jvmMain`) | `javax.crypto` (`jvmMain`) | Swift CryptoKit 桥接（`IosSecurityBridgeRegistration.swift`） | `OhosSecurityBridge`（`OhosCryptoBridge.ets`） |
| AES-128-CBC | `javax.crypto` (`jvmMain`) | `javax.crypto` (`jvmMain`) | `CommonCrypto` (`iosMain`) | `OhosCryptoBridge`（`OhosCryptoBridge.ets`） |
| 文件导入与导出 | AndroidDocuments / 系统文档选择器 | JFileChooser | UIDocumentPicker / 系统分享面板 | DocumentViewPicker / CoreFileKit |
| 系统专属扩展 | 微件 / 磁贴 / 短信 / 通知监听 / CameraX / 支付宝 | 滚轮回弹 / 系统文件选择与保存 | 预留 WidgetKit / AVFoundation | 扫码 / 定位 / 附件预览 / 系统分享 / 预留 FormExtensionAbility |

---

## 3. 常用多端构建与校验命令

文件交互通过 `PlatformUiHost.pickFileBytes` 和 `saveFileBytes` 发起。返回 false 表示未启动，调用方自行处理提示。返回 true 后宿主须回调一次，取消或失败时分别返回 null 和 false。Android 与鸿蒙在后台读取文件，导入上限为 16 MiB。业务层持有独立的字节数组，不能在文件流关闭后再异步读取。

```bash
# 全量单元测试 + 架构边界守卫（Windows / macOS / Linux 通用）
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

共享源码由独立 Gradle 工程编译，C++ 与 ArkTS 通过 N-API 调用。默认产物供 ARM64 真机重签，模拟器使用 `-Abi x64`，通用测试包使用 `-Abi all`。详见 [构建与签名](../ohos/README.md)。

### 待补齐的功能

Android 的通知设置、微件管理、短信快递监听和相机权限依赖系统专属能力。跨端根入口已全面对齐调课、按周批量删除、多套/组合作息管理与编辑、自定义课表壁纸（选图 / 模糊度 / 遮罩 / 移除）、与 Android 协议互通的 WebDAV 云端备份恢复（`Backup/meta.json` + `Backup/course-<digest>.cbor`，配置经 `SecureVault` 加密持久化）、公告内嵌网页（Android `WebView` + iOS `WKWebView`）、桌面端附件打开；鸿蒙端已补齐定位（LocationKit）、应用内附件预览（PreviewKit）、系统分享（ShareKit）、扫码（ScanKit + `canIUse` 守卫）、文件导入导出与校园 VPN（`VpnPlatform.ohos.kt` + `OhosVpnTlsBridge.ets` + `HttpClientFactory.ohos.kt` Curl 本地代理）。

WebDAV 每次先写入按 SHA-256 摘要命名的模块文件，回读验证全部成功后才提交 `meta.json`。Android 还可写入 `style-<digest>.cbor`。恢复时，旧清单没有摘要的模块仍按 `course.cbor`、`style.cbor` 读取。共用云端目录的设备应先全部升级，旧客户端可能拒绝新清单或读取历史文件。当前版本保留历史模块，未自动清理。

Android 通过引导导入空课表或手动教务同步建立绑定。后台仅更新最近绑定且账号、学期和课程 ID 集合仍匹配的课表。换学期、恢复备份或增加本地课程后，需在目标课表重新手动同步才会继续自动覆盖。跨平台宿主只按教务来源与学期匹配，后台保留用户当前选中的课表。课表、考试与成绩分别记录成功日期。
