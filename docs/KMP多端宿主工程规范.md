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
│       └── iosMain/      # Apple 平台（Darwin 引擎 + CommonCrypto AES）
│
├── ui-shared/       # Compose Multiplatform 共享 UI 层（NexioUI + SoftGlass + composeResources）
│   └── src/
│       ├── commonMain/   # 30 个共享页面、统一脚手架与跨平台根入口 NanxinMultiplatformRoot
│       ├── androidMain/  # BitmapFactory 解码、状态栏+CaptionBar 避让
│       ├── skikoMain/    # Skia 位图解码、桌面滚轮越界弹性回弹
│       └── iosMain/      # MainViewController (ComposeUIViewController) + IosPlatformUiHost
│
├── app/             # Android 宿主（AGP 9.3.1 · 保持 :app 模块名兼容既有 CI/Release 流水线）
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
│       ├── ContentView.swift
│       └── Info.plist
│
├── ohosApp/         # HarmonyOS NEXT（API 12–14 Stage 模型）DevEco Studio ArkTS 宿主
│   ├── build-profile.json5
│   ├── AppScope/app.json5
│   └── entry/src/main/ets/
│       ├── entryability/EntryAbility.ets
│       ├── platform/OhosPlatformBridge.ets
│       └── pages/Index.ets
│
└── ohos/            # 独立 ohosArm64 Kotlin/Native 桥接工程（直接挂载 ../shared 与 ../ui-shared 源码）
    ├── settings.gradle.kts
    ├── build.gradle.kts
    └── src/ohosArm64Main/kotlin/.../
        ├── OhosMain.kt
        ├── core/platform/Platform.ohos.kt
        └── core/ui/platform/OhosPlatformUiHost.kt
```

---

## 2. 宿主职责边界与平台能力桥接

所有共享页面均通过 `LocalPlatformUiHost.current` 访问宿主 OS 能力，不直接耦合 Android `Context`、UIKit 或 ArkTS Kit：

| 平台能力 | Android (`:app`) | Desktop (`:desktopApp`) | iOS (`iosApp`) | HarmonyOS (`ohosApp` + `ohos`) |
| --- | --- | --- | --- | --- |
| 根入口 | `MainActivity` → `NanxinApp` | `MainKt` → `DesktopMainTabShell` | `iOSApp.swift` → `MainViewController()` | `EntryAbility.ets` → `Index.ets` (`XComponent`) → `NanxinOhosRoot()` |
| `PlatformUiHost` | `AndroidPlatformUiHost` | `DesktopPlatformUiHost` | `IosPlatformUiHost` (UIKit) | `OhosPlatformUiHost` → `OhosPlatformBridge.ets` |
| HTTP 引擎 | Ktor CIO | Ktor CIO | Ktor Darwin | OHOS Native / Ktor-OHOS |
| AES-128-CBC | `javax.crypto` (`jvmMain`) | `javax.crypto` (`jvmMain`) | `CommonCrypto` (`iosMain`) | `OhosCryptoBridge` (HUKS / OpenSSL) |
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
