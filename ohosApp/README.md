# 南信拾光 HarmonyOS NEXT 原生宿主工程（`ohosApp` + `ohos`）

本仓库采用**双目录解耦方案**承载鸿蒙原生端，避免非官方 `ohosArm64` Kotlin 工具链影响主仓的 Android / Desktop / iOS（Kotlin 2.4.10 + AGP 9.3.1）构建：

- `ohosApp/`：华为 **DevEco Studio（HarmonyOS NEXT API 12–14，Stage 模型）** ArkTS 宿主工程
  - `EntryAbility.ets`：沉浸式 Edge-to-Edge 全屏、状态栏/导航条避让区监听、深浅色模式同步
  - `OhosPlatformBridge.ets`：与 `:ui-shared` `PlatformUiHost` 1:1 对应的鸿蒙原生能力桥接（`Want` 浏览器打开、`pasteboard` 剪贴板、`promptAction` 提示、`vibrator` 触觉反馈）
  - `Index.ets`：宿主 `XComponent`（`libraryname: 'nanxin_ohos'`）承载位与桥接自检页
- `../ohos/`：独立 Kotlin/Native `ohosArm64` Gradle 桥接工程，直接挂载 `../shared/src/commonMain/kotlin` 与 `../ui-shared/src/commonMain/kotlin`（零复制复用全量共享代码）

## 本地集成与构建步骤

1. 安装 **DevEco Studio 5.0.2+** 与 HarmonyOS NEXT SDK（API 14），配置 `OHOS_SDK_HOME` 环境变量。
2. 在 `ohos/` 目录按需配置支持 `ohosArm64` 的 Kotlin Multiplatform 工具链（如 Tencent `kotlin-ohos` / `ovCompose` 发行版），编译共享动态库：
   ```bash
   cd ohos
   ./gradlew :linkReleaseSharedOhosArm64
   ```
3. 将产出的 `libnanxin_ohos.so` 复制到 `ohosApp/entry/libs/arm64-v8a/`，并在 `Index.ets` 中将 `nativeComposeReady` 设为 `true`。
4. 使用 DevEco Studio 打开 `ohosApp/` 目录，签名后运行到 HarmonyOS NEXT 真机或模拟器。
