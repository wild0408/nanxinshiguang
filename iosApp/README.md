# 南信拾光 iOS 宿主工程（`iosApp`）

本目录为 **Compose Multiplatform iOS** 宿主骨架，复用根目录的 `:shared` 与 `:ui-shared`（打包为静态框架 `NanxinUiShared.framework`）。

## 目录结构

- `project.yml`：XcodeGen 工程声明（含 `embedAndSignAppleFrameworkForXcode` 预构建脚本）
- `Configuration/Config.xcconfig`：Bundle ID、版本号与 iOS 16.0 最低系统版本配置
- `iosApp/iOSApp.swift`：SwiftUI `@main` 应用入口，调用 `MainViewControllerKt.initIosPlatform`
- `iosApp/ContentView.swift`：`UIViewControllerRepresentable` 全屏沉浸式挂载 `MainViewControllerKt.MainViewController()`
- `iosApp/Info.plist`：已开启 `CADisableMinimumFrameDurationOnPhone`（120Hz ProMotion 高刷渲染）与中繁英三语声明

## macOS / Xcode 构建步骤

```bash
# 1. 安装 XcodeGen（仅首次）
brew install xcodegen

# 2. 生成 Xcode 工程
cd iosApp
xcodegen generate

# 3. 命令行预验证 Kotlin/Native iOS 框架编译（仓库根目录执行）
cd ..
./gradlew :ui-shared:linkDebugFrameworkIosSimulatorArm64 -Pnanxin.ios=true

# 4. 打开 Xcode 运行到模拟器或真机
open iosApp/iosApp.xcodeproj
```

> 说明：根目录 Gradle 默认关闭 iOS 目标（`nanxin.ios=false`），以确保 Windows / Linux 日常 Android 与桌面端构建无需 Apple 工具链；macOS 与 Xcode 预构建脚本均通过 `-Pnanxin.ios=true` 显式开启。
