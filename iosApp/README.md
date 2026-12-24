# 南信拾光 iOS 宿主工程（`iosApp`）

本目录为 **Compose Multiplatform iOS** 宿主骨架，复用根目录的 `:shared` 与 `:ui-shared`（打包为静态框架 `NanxinUiShared.framework`）。

## 目录结构

- `project.yml`：XcodeGen 工程声明（含 `embedAndSignAppleFrameworkForXcode` 预构建脚本；`iosApp` 目录下新增 Swift 文件会被自动纳入 Sources）
- `Configuration/Config.xcconfig`：Bundle ID、版本号与 iOS 16.0 最低系统版本配置
- `iosApp/iOSApp.swift`：SwiftUI `@main` 应用入口，启动时先注册 CryptoKit 安全桥接，再调用 `MainViewControllerKt.initializeIosPlatform`
- `iosApp/IosSecurityBridgeRegistration.swift`：iOS 宿主安全桥接（CryptoKit + Security），实现 AES-GCM、P-256 密钥生成与 ECDSA 签名并注入 KMP 层
- `iosApp/IosQrScannerBridgeRegistration.swift`：iOS 宿主相机扫码桥接（AVFoundation），向共享层注入统一身份认证电脑端扫码登录控制器
- `iosApp/ContentView.swift`：`UIViewControllerRepresentable` 全屏沉浸式挂载 `MainViewControllerKt.MainViewController()`
- `iosApp/Info.plist`：已开启 `CADisableMinimumFrameDurationOnPhone`（120Hz ProMotion 高刷渲染）与中繁英三语声明；仅对校园公交域名 `ns-res.cn` 与场馆预约域名 `meeting.nuist.edu.cn` 开放 ATS 明文例外，并声明 `NSCameraUsageDescription`
- `iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png`：从 Android 启动图标合成的 1024×1024 不透明 iOS App 图标

## 已完成项

- **共享根入口挂载**：`ui-shared/src/iosMain/.../MainViewController.kt` 已通过 `ComposeUIViewController` 挂载 `NanxinMultiplatformRoot`，并注入 `IosPlatformUiHost`。
- **安全桥接注入**：
- Kotlin 入口 `MainViewControllerKt.installIosSecurityHostBridge(...)` 安装 `IosSecurityBridge` 的四个 delegate；该入口位于 `MainViewController.kt`，因此 Swift 导出类名与既有 `initializeIosPlatform` 一样稳定为 `MainViewControllerKt`。
- Swift 侧 `IosSecurityBridgeRegistration.register()` 在 `iOSApp.init()` 中、`initializeIosPlatform(...)` 之前调用，保证应用启动即完成注入。
  - `PlatformCrypto.ios.kt` 中 SHA-256 / MD5 / PBKDF2 / 安全随机数仍走 CommonCrypto / Security；AES-GCM、P-256 密钥生成与 ECDSA 签名走 Swift CryptoKit 实现。
- **平台 UI Host 修复**：`IosPlatformUiHost.shareText` 为 iPad 的 `UIActivityViewController` 设置 `popoverPresentationController.sourceView/sourceRect`，避免 popover 缺少锚点导致 UIKit 抛异常崩溃。
- **统一门户密钥文件导入导出（iOS）**：
  - `PlatformCapabilities.supportsKeyFileTransfer` 仅由 `IosPlatformUiHost` 置为 `true`，共享根入口 `NanxinMultiplatformRoot` 据此为门户账户页接入导出/导入回调与导入口令弹窗（PBKDF2 + AES-GCM 加密文件格式与 Android / Desktop / 鸿蒙互通）。
  - 导入：`pickFileBytes` 使用 `UIDocumentPickerViewController(documentTypes = ["public.json", "public.text", "public.data"], inMode = UIDocumentPickerModeImport)` 调起系统文件选择器，通过 `IosDocumentPickerDelegate`（宿主侧强引用防弱引用提前释放，一次性保护防重复回调）读取所选 URL；读取前调用 `startAccessingSecurityScopedResource()` 并在 `finally` 中按需 `stopAccessingSecurityScopedResource()`，使用 `NSFileManager.contentsAtPath` 读取文件并转 `ByteArray`，取消/失败回调 `null`，业务回调统一 `dispatch_async` 切回主线程。
  - 导出：`saveFileBytes` 将字节写入 `NSTemporaryDirectory()` 下的临时文件（文件名经 `sanitizeExportFileName` 过滤路径分隔符、控制字符、`.`/`..` 等避免路径穿越；写入使用 POSIX `fopen/fwrite/fclose`），再用 `UIActivityViewController(activityItems = listOf(tempUrl))` 让用户“存储到文件”或分享；iPad 同样设置 popover 的 `sourceView/sourceRect`（缺少锚点视图时直接失败并清理临时文件），在 `completionWithItemsHandler` 中仅回调一次、清理临时文件并回传成功/取消结果。
  - 说明：以上 UIKit / Foundation Kotlin/Native 实现已通过 macOS CI 的 `:ui-shared` 链接与 `xcodebuild` 模拟器编译验证；真机/模拟器上的选择、保存、取消与 iPad popover 交互仍需实际点击验收。
- **CI 工作流（必过门禁）**：`.github/workflows/ios-shared-check.yml` 支持 `workflow_dispatch` 与 main/dev 路径触发，在 `macos-latest` 上使用 JDK 21 依次运行 `:shared` 与 `:ui-shared` 的 `linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true`、`xcodegen generate` 与 `xcodebuild` arm64 模拟器构建，均已实际通过。

## 安全桥接格式与失败语义（与 Android/JVM 互通）

| 能力 | 实现 | 与 Android/JVM 兼容格式 |
| --- | --- | --- |
| AES-GCM 加解密 | CryptoKit `AES.GCM`（128-bit Tag） | 密文布局严格为 `ciphertext \|\| tag(16B)`（不含 nonce），对应 JCA `AES/GCM/NoPadding`；IV/密钥长度与既有业务一致（通常 12 字节 IV、256-bit 密钥） |
| P-256 密钥生成 | CryptoKit `P256.Signing.PrivateKey`（`SecRandomCopyBytes` 生成随机标量） | 公钥 X/Y 各固定 32 字节大端坐标（取自 x9.63 非压缩点 `0x04 \|\| X \|\| Y`）；私钥为手写 ASN.1 构造的标准 PKCS#8 DER（外层 `PrivateKeyInfo` + 内层 SEC1 `ECPrivateKey`，含 `[0]` 曲线参数与 `[1]` 非压缩公钥），可被 JVM/Android `KeyFactory.getInstance("EC")` 解析 |
| ECDSA 签名 | CryptoKit `P256.Signing.PrivateKey.signature(for:)`（SHA-256） | 使用小型 ASN.1 解析器从 PKCS#8 DER 提取 32 字节私钥标量（兼容 JVM/Android 生成的可选 `[0] parameters`、`[1] publicKey` 字段及前导零），输出 `derRepresentation`，即与 JCA `SHA256withECDSA` 一致的 ASN.1 DER `(r, s)` 签名 |

**失败策略**：Swift 闭包内部捕获所有错误并返回空 `KotlinByteArray`（密钥生成返回全空材料），由 Kotlin 侧 `PlatformCrypto.ios.kt` 校验空结果并抛出可捕获的 Kotlin 异常（`aesGcmDecrypt` 失败时与 JVM/Android 一样以异常暴露；业务层普遍 `runCatching` 处理），不会因 Swift 未捕获错误导致 App 崩溃。注意：当前桥接约定对解密空结果一律按失败处理，而业务层加解密本身拒绝空明文，因此不受影响。

> 以上 Swift/CryptoKit 实现已通过 macOS CI 编译链接与 Xcode 模拟器构建；Swift 导出符号命名（`MainViewControllerKt.installIosSecurityHostBridge(...)`、`EcP256KeyPair`、`KotlinByteArray`、`initializeIosPlatform(...)`）已在编译阶段验证。PKCS#8 DER 与 DER 签名的跨端互通、统一门户 Passkey 实际登录流程仍需在模拟器/真机上验收。

## iOS 依赖制品与工具链要求（已接入上游 maven-repo）

- **NexioUI / SoftGlass 已改用上游 `maven-repo` 分支发布的含 iOS 变体制品**（JitPack 上仍未发布 iOS 变体）：
  - 仓库地址：`https://raw.githubusercontent.com/HaoZai000/NexioUI/maven-repo`（主）与 `https://cdn.jsdelivr.net/gh/HaoZai000/NexioUI@maven-repo`（备用镜像，实测 jsDelivr 对部分 jar 制品返回 403，故 raw GitHub 置于首位），配置在 `settings.gradle.kts` 中 `jitpack.io` 之前，并分别以 content filter 仅匹配 `com.github.HaoZai000.NexioUI` 与 `com.github.HaoZai000.SoftGlass`。
  - 固定版本（该 maven-repo 无 `maven-metadata.xml`，请勿使用动态版本）：NexioUI `0.1.14`、SoftGlass `0.1.12`。两者均提供 `android / jvm / iosArm64 / iosSimulatorArm64` 全变体（klib manifest 为 `compiler_version=2.5.0`，依赖 Compose `1.13.0` 与 `kotlin-stdlib:2.5.0`）；NexioUI `0.1.14` 的 POM 依赖 SoftGlass `0.1.11`，本工程直接声明 `0.1.12` 并由 Gradle 统一解析升级。
  - 兼容工具链：Kotlin `2.5.0`、Compose Multiplatform `1.13.0`、AGP `9.5.3`、Gradle `9.9.3`、`compileSdk 37.1`（AGP 9.5 新 DSL：`compileSdk { version = release(37) { minorApiLevel = 1 } }`）、`targetSdk 37`、`minSdk 26`。
- **解锁状态**：`:ui-shared` 的 iOS 依赖解析阻塞已由上游 maven-repo 制品解除；`:shared` / `:ui-shared` 链接、`xcodegen generate` 与 `xcodebuild` arm64 模拟器构建已通过 `macos-latest` CI 验证，并已收紧为必过门禁。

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

# 4. 链接 :ui-shared iOS 共享 UI 框架（已通过 macOS CI 验证）
./gradlew :ui-shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true
open iosApp/iosApp.xcodeproj
```

手动触发验证工作流：GitHub Actions → **iOS Shared Framework Check** → Run workflow（文件：`.github/workflows/ios-shared-check.yml`；不参与 PR 门禁）。

## 真机反馈对齐与修复（第六轮）

- **全屏显示 / 上下黑边**：`ContentView` 全屏挂载，`LaunchScreen.storyboard` 与 `UILaunchStoryboardName` 已正确打入包内，`CFBundlePackageType` 已修正为 `APPL`。若在 Xiaomi 15 的 iDroid 模拟器上仅第三方侧载 IPA 出现上下黑边、系统应用正常，根因是 iDroid 0.9–0.12.0 的 SpringBoard `classicMode=6` 第三方应用兼容画布回退（上游 issue #3413 / PR #4460）；请将 iDroid 升级到 2026-12-23 之后的版本（beta `0.12.0-89-g648bf35b` 或更新稳定版）并重启一次 iOS 客户机。App 端已满足 PR #4460 要求的 iPhone app + 启动屏 + iOS 11+ SDK 条件。
- **新设备多因素登录**：导致 iOS 一直提示“需要在新设备上完成安全校验”的根因是 Ktor Darwin 引擎经 `NSHTTPURLResponse.allHeaderFields` 读取响应头时会把多个 `Set-Cookie` 合并为逗号分隔字符串，旧 CookieJar 只解析第一个 Cookie，导致登录后的 `JSESSIONID` / `CASTGC` / `route` 丢失、挑战页拿不到会话。现已在共享层新增逗号感知的 `Set-Cookie` 拆包（保留 `Expires` 日期逗号）、Darwin 会话关闭系统自动 Cookie/缓存、补全 MFA 日志与挑战页重试，并增加单测；`PortalCasHtmlParser` 继续兼容多种 `reAuthUserId` / `reAuthType` / `service` 输出格式。
- **默认首屏跟随设置**：共享根加载完本地偏好后再决定首屏 Tab（`TODAY_SCHEDULE → 今日`、`COURSE_SCHEDULE → 课表`），不再固定落到服务页。
- **欢迎引导**：新增共享 `SharedOnboardingHost`（欢迎页、启动主页选择、功能展示、收尾动画），首次启动展示，可在关于页重播。
- **关于页面**：关于与更多页启用重播引导、系统诊断页与开源许可页；诊断页汇总版本/平台/数据目录与宿主能力状态，许可页内置跨平台依赖清单。
- **信息公告详情页**：新增共享公告详情解析与页面（正文块、点击全屏查看大图、长按聚焦预览（弹簧过渡、背景模糊、保存图片）、附件下载缓存与 QuickLook 预览/分享、原网页打开/分享、错误重试与校内网受限提示），替换原先直接跳外部浏览器。
- **信息公告状态与缓存对齐 Android**：迁移 `SharedBulletinRepository`，持久化订阅规则、已读记录、各分类首页缓存与订阅信息流；对齐 `wp_paging` 总数/翻页解析、服务端全站搜索、图片并发限流与磁盘缓存、附件下载缓存与 5 跳重定向/大小限制。
- **校园一卡通原生操作对齐 Android**：电子账户/宿舍电费充值、收银台下单、直充与安全键盘支付、二维码支付及保存、挂失/解挂、消费限额修改全部在应用内完成，复用共享安全键盘与收银台 UI；不再跳转外部网页。
- **校园地图定位与步行导航**：通过 CoreLocation 桥接共享地图的当前位置、罗盘朝向、实时步行导航进度与到达提示，不再只弹出“未启用定位”占位提示。
- **扫码登录电脑端**：新增共享扫码登录弹窗与 iOS AVFoundation 扫码桥接，支持权限请求、取消、待确认信息展示与确认登录。
- **校园公交**：`BusRepository` API 域名改为 `http://www.ns-res.cn:8080` 并在 Info.plist 添加仅限该域名的 ATS 例外；错误统一转换为简短中文提示并限制状态条行数，不再显示原始长异常文本。
- **软件图标**：补齐 iOS AppIcon 1024×1024 不透明图标；共享 `composeResources/drawable/app_icon.png` 同时用于欢迎引导、收尾动画与关于页图标，不再绘制假徽标/渐变占位。
- **页面状态与滚动位置**：共享根改为路由栈并保持下层页面组合存活（隐藏层不绘制、不参与命中测试，返回时滚动位置与页面数据原样保留）；修复课表页“+”、更多菜单（课表转换 / 课表管理）、今日页菜单、设置页课表管理/课程管理/转换入口。
- **扫码入口**：服务页与设置页顶栏在已绑定门户时显示扫码登录电脑端按钮；7MA 卡片“扫码用车”自动拉起相机并查询车辆；iOS 扫码页补充 presentation 失败兜底，避免扫码回调卡死。
- **文案精简**：删除共享新增的多余二级解释文案（门户账号/绑定/扫码弹窗、公告详情、开源许可、引导展示页等），与 Android 端保持简洁一致。

## 真机反馈对齐与修复（第七轮）

- **底栏位置偏高**：iOS 主屏幕指示条底部安全区（34pt）高于 Android 手势导航栏，共享悬浮底栏在 iOS 上按平台收紧 14dp 避让（`IosPlatformUiHost.bottomBarBottomInsetTrim`），Android / 桌面端保持原值不变。
- **弹窗输入框下方安全区过高**：`BlurBottomSheet` 自身已通过 `imePadding` 避让键盘，共享弹窗内容区不再重复叠加 `WindowInsets.ime` / `safeDrawing` 底部高度；已清理门户绑定/扫码弹窗、快递新增弹窗、7MA 登录弹窗与 PU 活动详情弹窗的重复 IME 内边距。
- **场馆预约请求失败**：`meeting.nuist.edu.cn` 仅支持明文 HTTP，iOS ATS 默认拦截导致统一报「场馆预约请求失败」；已在 `Info.plist` 为该域名开放 `NSExceptionAllowsInsecureHTTPLoads`。
- **首次引导优先登录**：共享欢迎页对齐 Android：未绑定账号时主按钮为「登录统一门户」、次按钮为「暂不登录，先体验一下」；登录成功后推进展示页并触发教务课表同步。已绑定/重播引导时主按钮为「开启新版体验」、次按钮为「切换或重新绑定门户账号」。
- **校园地图缓存**：共享端新增 `CampusMapCache`（内存 LRU → 磁盘缓存 → 网络，POI JSON 本地缓存 + 10 分钟刷新节流 + 404 缺失记忆 + 在途去重）与进程内 ImageBitmap 缓存；校园地图 / 校园公交 / 7MA 地图重新进入时直接复用缓存，不再每次重新加载。

## 真机反馈对齐与修复（第八轮：应用内校园 VPN 接入 iOS）

- **共享 VPN 隧道内核下沉**：在 `:shared` 新增跨平台 VPN 核心（`core/vpn`）：
  - `KotlinVpnTunnel` + `TunnelConnection` / `TunnelMultiplexer` / `TunnelTcpConnection` / `TunnelProxyServer` / `TunnelFrame` / `Ipv4Tcp`：TLS 建连 → Enlink 握手 → 多路复用 TCP 栈 → 本地回环 HTTP CONNECT 代理；
  - `VpnAuthClient`：复用统一门户会话完成 `https://client.vpn.nuist.edu.cn` 控制器 CAS 登录，解析 `clientInfo` Cookie 与 `rules/{uid}` 换取网关地址/隧道 token；
  - `CampusVpnGateway`：单飞建立、指数退避、按 `engineId` 精确失效；
  - `CampusVpnRoutePolicy`：与 Android 端一致的隧道白名单（`bulletin` / `elib` / `cxxf` / `cxcyjy`，控制器域强制直连）；
  - `DefaultSharedCampusNetworkDetector`：沿用公告详情页认证重定向判定校内/校外，并带缓存。
- **iOS 底层桥接**：新增 `IosVpnSocketBridgeRegistration.swift`：
  - TLS 流使用 `Network.framework` 的 `NWConnection`（系统证书校验 + SNI + 读取缓冲）；
  - 本地回环 CONNECT 代理监听/客户端使用 Darwin loopback socket；
  - 通过 `MainViewControllerKt.installIosVpnSocketBridge(...)` 注入 Kotlin/Native 层，`iOSApp.init()` 中在初始化平台前完成注册。
- **共享 HTTP 路由接入**：
  - `CampusVpnHttpRoute` 按 URL 选择直连/隧道代理客户端，隧道传输异常时失效旧引擎并自动重试一次；
  - `KtorPortalSession`（图书馆借阅、双创换票/学分等）、`BulletinPublicClient`、`KtorLibraryClient` 已接入该路由；
  - iOS 通过 `NSURLSessionConfiguration.connectionProxyDictionary` 将白名单域指向本地回环代理。
- **状态展示**：共享公告列表/详情、图书馆、双创学分页面已订阅 `CampusVpnGateway.stateFlow`，隧道建立期间展示连接提示。
- **平台隔离**：`isSharedVpnPlatformEnabled` 仅在 iOS 为 true；JVM/桌面保持直连；Android 端继续使用 `:app` 自带 VPN 实现，不受影响。
- **暂未覆盖**：鸿蒙/桌面端尚未启用共享 VPN 路由（共享隧道核心已具备，JVM socket 实际实现已保留；桌面 Ktor CIO 代理与鸿蒙网络层待后续接入）。

## 真机未签名 IPA 构建与安装

- 手动触发 GitHub Actions → **iOS Device Unsigned IPA**（`.github/workflows/ios-device-ipa.yml`）；工作流会在 `macos-latest` 上编译 `iosArm64` Release 框架、生成 Xcode 工程、以 `CODE_SIGNING_ALLOWED=NO` 构建 `iphoneos` Release，并上传 `nanxinshiguang-v2.17.0-ios-arm64-unsigned.ipa` 及 SHA-256。
- 该 IPA 为**未签名包**，不能直接安装到普通 iPhone：下载到 Windows / macOS 后，用 Sideloadly、AltStore、爱思助手等工具登录自己的 Apple ID 重签名，再通过 USB 或无线安装到设备（免费 Apple ID 签名有效期通常为 7 天）。
- 若后续需要 CI 直接产出可安装的已签名 IPA，可在仓库 Secrets 配置 Apple 开发者证书（`.p12`）、描述文件与 Team ID 后新增签名归档步骤；当前工作流只负责产出可重签名的未签名 IPA。

> 说明：根目录 Gradle 默认关闭 iOS 目标（`nanxin.ios=false`），以确保 Windows / Linux 日常 Android 与桌面端构建无需 Apple 工具链；macOS 与 Xcode 预构建脚本均通过 `-Pnanxin.ios=true` 显式开启。
