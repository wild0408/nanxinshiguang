# 南信拾光 NexioUI + SoftGlass 完整重构方案

> 日期：2026-11-29  
> 分支：`feat/nexioui-refactor`（基于 `main` `v1.0.11` `edf3c53`）  
> 核心依赖：`com.github.HaoZai000.NexioUI:nexioui:0.1.2`（Apache-2.0）、`com.github.HaoZai000.SoftGlass:softglass:0.1.4`（Apache-2.0）  
> 规范依据：`d:\Vaults\ai\3-资源\开发环境\NexioUI 开发指南与踩坑规范.md`  
> 合规边界：`NexioSchedule` 采用 AGPL-3.0 协议，仅参考其架构思想与交互规范，不复制其源码；UI 控件与玻璃材质全部使用 Apache-2.0 的 `NexioUI` 与 `SoftGlass`。

## 1. 重构目标与已确认决策

1. **单一 UI 体系**：彻底移除 Material 3 UI 页面、Miuix（`miuix-ui` / `miuix-icons` / `miuix-preference`）、vendored `com.kyant.{backdrop,capsule}` 与旧 `hyper/` 层，全面统一为 `NexioUI` + `SoftGlass`。
2. **纯 Android 工程架构**：移除 `kotlin-multiplatform` 与 `compose-multiplatform` 壳层，合并 `commonMain` 与 `androidMain` 到 `app/src/main/kotlin`，消除全部 21 组 `expect/actual`；将 `composeResources` 字符串与资源迁入 Android 原生 `app/src/main/res/`，简化 `app/build.gradle.kts` 为单一依赖声明。
3. **数据与身份 100% 兼容**：保留 `applicationId`（`com.wild0408.nanxinshiguang`）、Room3 schema、Wire proto（`schedule_style.proto` / `widget_snapshot.proto`）、DataStore key、ICS UID 域、WebDAV 默认路径、桌面小组件与提醒服务；严守 `network_security_config.xml` 禁止 `<domain-config>` 红线。

## 2. 目标软件架构

```text
app/src/main/kotlin/com/wild0408/nanxinshiguang/
├── MainActivity.kt / ShiguangApplication.kt
├── data/                 # 数据层：db(Room3)、model、repository、api(Ktor)、portal、parser、sync、di(Koin)
├── tool/                 # 工具层：AppLog、FileManager、SecureCrypto、UpdateTool、ZipUtils、CalendarAccountManager
├── service/              # 后台提醒与系统服务
├── widget/               # 桌面小组件
└── ui/
    ├── theme/            # NanxinTheme（同步 GlassEnvironment、NexioMaterial、LocalMaterialNoneEnabled 等）
    ├── navigation/       # Destination、AppRouter、AppNavHost（NexioUI 预测性返回与统一转场）
    ├── components/       # DocumentPageScaffold、AppBottomBar、HorizontalPageSwitch、OverlayDropdownMenu 等
    ├── viewmodel/        # 各业务域 ViewModel 与 UiState
    ├── schedule/         # 周课表（SoftGlass 课程卡 + 壁纸）、今日课表（含每日一言）
    ├── service/          # 校园服务、成绩中心、劳动积分、电费中心、校园公交地图
    ├── portal/           # 统一门户账户与密钥导入导出、门户 WebView 绑定
    └── settings/         # 我的/设置、外观与材质、课表/课程/作息管理、快捷操作、备份、语言、更多与许可
```

## 3. NexioUI / SoftGlass 硬性规范

- **主题环境同步**：根 `NanxinTheme` 内通过 `SideEffect` 同步 `GlassEnvironment.update(isDark, hasWallpaper, density)` 与 `NexioMaterial.level`，注入 `LocalMaterialNoneEnabled`、`LocalUseFakeProgressiveBlur`、`LocalNexioPredictiveBackEnabled`，用 `NexioIndication` 覆盖 `LocalIndication`。
- **`layerBackdrop` 红线**：`Modifier.background(surfaceColor)` 必须写在 `Modifier.layerBackdrop(...)` 之后；`mustRecord` 以 `Float.NaN` 初始化确保首帧必录；无材质档位（`NexioMaterial.isNone()`）短路 `layerBackdrop` 且 `LocalOverlayDialogBackdrop` 为 `null`。
- **分层防循环**：主壳采用 `surfaceBackdrop + tabBackdrops -> mainContentBackdrop`（供底栏采样），再合成 `mainContentBackdrop + bottomBarSampleBackdrop -> overlayGlassBackdrop` 注入 `LocalOverlayDialogBackdrop`。
- **根宿主与二级页**：根 `Scaffold` 必挂 `popupHost = { NexioPopupHost() }`；二级页统一使用 `DocumentPageScaffold`，在 `LocalOverScrollState` 内创建 `rememberTopBarMaterialState`，观察 `minOf(contentOffset, heightOffset)`。
- **零重组与预测性返回**：4 个主 Tab 常驻（`beyondPageCount = tabs.size`），切页动画期不读 `currentPage`；预测性返回下外部状态在 `DisposableEffect.onDispose` 幂等清理。

## 4. 分阶段实施路线

- **阶段 1**：工程去 KMP 化，合并源码与 `expect/actual`，迁移资源到 Android `res/`，接入 `NexioUI 0.1.2` + `SoftGlass 0.1.4`，清理旧 UI 依赖并保证数据/业务层与单元测试全绿。
- **阶段 2**：搭建 `NanxinTheme`、`AppRouter` / `AppNavHost`、`MainShell`、`DocumentPageScaffold`、`AppBottomBar`、`HorizontalPageSwitch`、`OverlayDropdownMenu`。
- **阶段 3**：重构 4 个一级页（今日课表、周课表、校园服务、我的/设置）。
- **阶段 4**：分域迁移全部 24 个二级页（校园服务 → 门户 → 课表与课程 → 系统与外观）。
- **阶段 5**：清理旧代码、更新 `NOTICE`、验证 Debug/Release 构建与单元测试、同步更新本地知识库。
