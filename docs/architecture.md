# 南信拾光（`com.wild0408.nanxinshiguang`）工程架构规范

> 适用范围：南信拾光 KMP 多端工程。宿主源码路径与构建命令见 [多端宿主规范](KMP多端宿主工程规范.md)。
> 文档定位：全工程最高架构主规范（Master Architecture Standard）；所有业务模块、校园服务接入与代码评审以此为准。  
> 规范用词：**必须 / 严禁** = CI 门禁或强制合入红线；**应该** = 默认工程规范，偏离需在 PR 中记录理由；**可以** = 可选实现。

---

## 1. 技术栈与 Android 宿主蓝图

### 1.1 工程基线与技术栈

| 维度 | 选型与基线 | 说明 |
|---|---|---|
| 模块形态 | `build-logic/` 约定插件 + 6 模块根 Gradle 工程 + iOS/鸿蒙原生宿主 | `build-logic/` 提供 `nanxin.kmp.library` / `nanxin.cmp.library` 离线兼容约定插件；模块链 `:third_party:softglass` → `:third_party:nexioui` → `:shared` → `:ui-shared` → `:app` / `:desktopApp`；`iosApp/` 链接 `:ui-shared` 静态框架，`ohos/` 独立构建直接复用根 `shared/`、`ui-shared/` 与 `third_party/` 同一份源码 |
| 编译环境 | AGP 9.5.3 / Kotlin 2.5.0 / Gradle 9.9.3 / Java 21 / `minSdk 26` / `compileSdk 37.1` / `targetSdk 37` | 启用 R8 混淆压缩与分 ABI 打包（`armeabi-v7a`、`arm64-v8a`、`x86_64`） |
| UI 与动效 | Jetpack Compose + 本地统一 **NexioUI (0.2.1)** + **SoftGlass (0.1.12)** | 源码统一收敛至 `third_party/{nexioui,softglass}`（含 `commonMain` / `androidMain` / `skikoMain`），四端单一真相源、零远程 JitPack/maven-repo 依赖 |
| 依赖注入 | Android: Koin 4.2.2 + `koin-compiler`；多端共享壳: 纯 Kotlin `MultiplatformAppGraph` + `LocalMultiplatformApp` | Android 唯一根 `@ComponentScan` 构造器注入，数据/核心层零服务定位器；`:ui-shared` 使用纯 Kotlin 手动图（100% 兼容鸿蒙，零 Koin OHOS 依赖），彻底消除二级路由参数透传 |
| ViewModel 与导航 | 官方 KMP `androidx.lifecycle.ViewModel`（`SharedFeatureViewModels`）+ 类型安全 `@Serializable SharedRoute` / `DestinationRouteBridge` | `BusMap`、`FreeClassroom`、`Library`、`Bulletin`、`BulletinDetail`、`CampusMap`、`Electricity`、`Express`、`CampusCard` 9 个业务域已统一到共享 `Shared*ViewModel` 基类；Android `Destination` 与跨端 `SharedRoute` 具备编译期穷尽桥接与双端 Parity 单元测试 |
| 网络与序列化 | Ktor 3.5.2 (CIO/Darwin/Curl) + `kotlinx.serialization` + `HttpClientFactory` + `CampusRequest` | 统一直连工厂、纯 `suspend`（零 `runBlocking`）校园隧道路由与四端校园 VPN 隧道 |
| 本地持久化 | Room 3.0.2 (`androidx.room3`) / Jetpack DataStore（Wire Proto + Preferences） / `JsonFileStore<T>` / `SecureCrypto` | 分级持久化、原子落盘、`core/data` 层零 `SharedPreferences` |
| 后台与系统集成 | WorkManager (`KoinWorkerFactory`) / AppWidget / Quick Settings Tile / CameraX + ZXing | 薄壳入口，通过 `WidgetRefreshTrigger` 等端口解耦，业务逻辑收敛在 `feature/*` 与 `core/*` |

### 1.1.1 仓库顶层模块拓扑（规范化目录）

```text
nanxinshiguang/
├── build-logic/                         # Gradle 约定插件复合构建（nanxin.kmp.library / nanxin.cmp.library）
├── third_party/                         # 四端共享设计系统与玻璃渲染引擎（单一真相源）
│   ├── softglass/                       # :third_party:softglass (SoftGlass 0.1.12 + 融球透明层补丁)
│   └── nexioui/                         # :third_party:nexioui   (NexioUI 0.2.1，依赖 :third_party:softglass)
├── shared/                              # :shared — 纯 Kotlin 跨平台领域模型、协议客户端、VPN 隧道与持久化
├── ui-shared/                           # :ui-shared — Compose Multiplatform 41 个共享业务页与 PlatformUiHost 端口
├── app/                                 # :app — Android 原生主端（Room/WorkManager/Widget/Tile/ColorOS 适配）
├── desktopApp/                          # :desktopApp — Windows/macOS/Linux Compose Desktop 宿主与原生安装包配置
├── iosApp/                              # iOS SwiftUI 宿主（XcodeGen，链接 :ui-shared 静态框架）
├── ohos/                                # 鸿蒙 Kotlin/Native 编译桥接（直接复用根 shared/ui-shared/third_party）
├── ohosApp/                             # HarmonyOS NEXT Stage 模型 ArkTS + N-API 宿主
├── docs/                                # 架构主规范、多端宿主规范与协议审计文档
└── tools/                               # 本地发布、图标生成与 Gitee 镜像同步脚本
```

### 1.2 Core + Feature-First 实际目录结构

`app/src/main/kotlin/com/wild0408/nanxinshiguang/` 下**顶层包目录严格且仅包含 `core`、`feature`、`service`、`widget` 四个目录**（由 `ArchitectureBoundaryTest.noLegacyTopLevelPackages` 强约束），外加根入口 `MyApplication.kt` 与 `MainActivity.kt`：

```text
app/src/main/kotlin/com/wild0408/nanxinshiguang/
├── MyApplication.kt                     # 唯一 @ComponentScan("com.wild0408.nanxinshiguang") AppModule、ScheduleAppConfig 与 WorkManager 工厂装配
├── MainActivity.kt                      # 单 Activity 宿主、外部文件 Intent 入口与前台 RealtimeServiceRefreshCoordinator 触发
│
├── core/                                # 基础设施与跨功能协调层（10 个子包）
│   ├── common/                          # AppDispatchers, AppCoroutineScope, AppLog, AppStrings, WidgetRefreshTrigger, StartupSnapshots, FileManager, IcsExportTool, ZipUtils
│   ├── di/                              # SharedModule, DatabaseModule, DataStoreModule, PlatformServices (AppStorage / 版本信息)
│   ├── host/                            # AndroidHostBootstrap, AndroidDeepLinkParser
│   ├── navigation/                      # Destination, DestinationRouteBridge, NanxinApp, AppNavHost, AppRouter, SecondaryScreenHost, ThinFeatureScreenBindings, SettingsAndGradeScreenBindings, AppChannels
│   ├── network/                         # CampusRequest, CampusRoutePolicy (typealias -> :shared), CampusHosts, CampusNetworkState, AndroidCampusNetworkDetector, AndroidBulletinHttpTransport, AndroidLibraryHttpTransport, CampusVpnGateway, CampusVpnRuntimeBridge, VpnAuthClient, VpnTunnel, tunnel/KotlinVpnTunnel
│   ├── storage/                         # JsonFileStore<T>, SecureCrypto, db/main/(MainAppDatabase + DAOs + DatabaseMigrations), db/widget/(WidgetDatabase + DAOs)
│   ├── account/                         # AccountScopedStore, AccountSessionCoordinator (DefaultAccountSessionCoordinator)
│   ├── sync/                            # RealtimeServiceRefreshCoordinator, AppStartupPreloader, SyncManager, WallpaperPreloader, WidgetDataStore, WidgetDataSynchronizer
│   ├── platform/                        # CalendarAccountManager, oem/(RomDetector, OemHapticFeedback, OemLauncherBadgeManager, OemLiveNotificationDecorator, OemSettingsNavigator, ExternalFileImportBus, SystemShareAndClipboard)
│   └── ui/                              # Android 宿主 UI 适配（AndroidPlatformUiHost 等；跨端共享 UI 组件与控制器位于 :ui-shared）
│
├── feature/                             # 18 个垂直业务域（与 :shared / :ui-shared 1:1 严格对齐），域内按 data / ui 分层
│   ├── booking/                         # 场馆预约 (data/ + ui/)
│   ├── bulletin/                        # 信息公告与附件预览 (data/ + ui/；复用 :shared BulletinPublicClient 与 :ui-shared BulletinController)
│   ├── bus/                             # 校园公交 (ui/；复用 :shared BusRepository 与 :ui-shared BusMapController)
│   ├── campuscard/                      # 校园一卡通 (data/ + ui/；复用 :shared CampusCardApi)
│   ├── campusmap/                       # 校园地图 (data/ + ui/；复用 :shared CampusMapClient 与 :ui-shared CampusMapController)
│   ├── classroom/                       # 空教室查询 (ui/；复用 :ui-shared FreeClassroomController)
│   ├── electricity/                     # 宿舍电费 (data/ + ui/；复用 :shared ElectricityApi)
│   ├── exam/                            # 考试安排 (data/ + ui/)
│   ├── express/                         # 校园快递取件码 (data/ + ui/；复用 :shared ExpressRepository)
│   ├── grade/                           # 成绩中心、学业概览、劳动积分(LaborScore*)与双创学分(InnovationCredit*) (data/ + ui/)
│   ├── library/                         # 图书馆（ui/；复用 :shared KtorLibraryClient 与 :ui-shared LibraryController）
│   ├── onboarding/                      # 首次引导流程与后台预同步 (data/ + ui/)
│   ├── pocketuni/                       # PU 第二课堂（独立账号体系） (data/ + ui/)
│   ├── portal/                          # 统一门户（PortalSession / PortalCredentialRepository / PortalNativeBinder / 账号 / 绑定 / 扫码） (data/ + ui/)
│   ├── schedule/                        # 课表核心（今日/周课表、作息、导入导出、自动同步、每日一言） (data/ + ui/)
│   ├── servicehub/                      # 服务聚合首页（ui/: ServiceScreen, ServiceHubCards, ServiceOverviewViewModel）
│   ├── settings/                        # 设置与子域分组：data/(含 update/) + ui/(含 schedule/、update/、widgetgallery/、easteregg/)
│   └── sevenma/                         # 7MA 校园出行（data/: SevenMaRepository + SevenMaWsClient + ui/；HTTP 协议复用 :shared SevenMaApiClient）
│
├── service/                             # 【Manifest 冻结包名】Receiver / TileService / WorkManager Worker 薄壳
│   ├── BulletinSubscriptionWorker.kt
│   ├── CourseAlarmReceiver.kt
│   ├── CourseNotificationWorker.kt
│   ├── DndSchedulerWorker.kt
│   ├── notification/                    # ScheduleRescheduleReceiver, ScheduleMaintenanceWorker, NotificationChannels, NotificationDeliveryGuard, NotificationIds, CourseNotificationRenderer, BulletinNotificationRenderer
│   └── tile/                            # NextCourseTileService, ClassDndTileService
└── widget/                              # 【Manifest 冻结包名】AppWidgetProvider / RemoteViewsService 薄壳
    ├── AndroidWidgetRefreshTrigger.kt   # 实现 core/common/WidgetRefreshTrigger，解耦数据层与小组件层
    ├── BaseWidgetProvider.kt | WidgetCourseHelper.kt | WidgetMidnightRefreshReceiver.kt | WidgetPinHelper.kt | WidgetRepository.kt | WidgetSyncWorkers.kt | WidgetUpdateHelper.kt | WorkManagerHelper.kt
    └── tiny/ | compact/ | double_days/ | list_vertical/ | electricity/ | bulletin/
```

> **Manifest 兼容性红线**：`service/` 与 `widget/` 下所有已在 `AndroidManifest.xml` 注册的 `BroadcastReceiver`、`Service`、`TileService`、`AppWidgetProvider` **必须保留现有包名与类名**，防止覆盖安装后用户桌面小组件失效、快捷磁贴丢失或系统闹钟广播失配。它们仅作为系统薄壳入口，禁止编写核心业务编排与协议解析，所有逻辑必须委托给 `feature/*` 与 `core/*`。

---

## 2. 依赖拓扑、分层铁律与 13 条架构守卫

### 2.1 依赖拓扑图

```mermaid
flowchart TD
    NAV["core/navigation (NanxinApp / SecondaryScreenHost / Destination)"]
    SYS["service/ 与 widget/ (Manifest 薄壳 + AndroidWidgetRefreshTrigger)"]
    HUB_UI["feature/servicehub/ui (ServiceScreen / ServiceHubCards)"]
    HUB_VM["feature/servicehub/ui (ServiceOverviewViewModel)"]
    F_UI["feature/<domain>/ui (Screen + ViewModel)"]
    F_DATA["feature/<domain>/data (Repository + Api/Client + Parser + Models)"]
    PORTAL["feature/portal/data (PortalSession / PortalCredentialRepository)"]
    CORE_COORD["core/account & core/sync (AccountSessionCoordinator / RealtimeServiceRefreshCoordinator)"]
    CORE_UI["core/ui (NanxinTheme / MainTabScaffold / DocumentPageScaffold / NexioIcon)"]
    CORE_NET["core/network (HttpClientFactory / CampusRequest / CampusRoutePolicy / VPN)"]
    CORE_STO["core/storage (Room 3 / JsonFileStore / SecureCrypto)"]
    CORE_COM["core/common & core/platform (AppDispatchers / AppCoroutineScope / AppLog / WidgetRefreshTrigger)"]

    NAV --> F_UI
    NAV --> HUB_UI
    NAV --> CORE_UI
    SYS --> F_DATA
    SYS --> CORE_STO
    SYS -.实现端口.-> CORE_COM
    HUB_UI --> HUB_VM
    HUB_UI --> CORE_UI
    HUB_VM --> F_DATA
    HUB_VM --> CORE_NET
    F_UI --> CORE_UI
    F_UI --> F_DATA
    F_DATA --> PORTAL
    F_DATA --> CORE_NET
    F_DATA --> CORE_STO
    F_DATA --> CORE_COM
    CORE_COORD --> F_DATA
    CORE_COORD --> PORTAL
    CORE_COORD --> CORE_COM
    CORE_NET --> CORE_COM
    CORE_STO --> CORE_COM
    CORE_UI --> CORE_COM
```

### 2.2 五条架构铁律

1. **铁律一：基础层与协调层边界清晰**
   - 纯基础设施子包（`core/common`、`core/network`、`core/storage`、`core/platform`、`core/ui`）零业务反向依赖；仅应用装配/协调子包（`core/di`、`core/navigation`、`core/account`、`core/sync`）负责受控聚合 `feature/*`。
   - `core/common`、`core/network`、`core/storage`、`core/sync`、`core/account`、`core/platform` 严禁依赖任何 `ViewModel`。
2. **铁律二：UI 严禁穿透 ViewModel 直连数据与基础设施层**
   - 任何 `*Screen.kt` 或非 ViewModel 的 UI Composable 文件（位于 `core/ui/`、`core/navigation/`、`feature/*/ui/`）严禁使用 `koinInject` 注入 `*Repository`、`*Api`、`*Client`、`*Gateway`、`*Detector`、`*Database`、`*Dao`、`PortalSession` 或 `OnboardingBackgroundSyncer`。
   - 页面只能通过 `koinViewModel()` 订阅 ViewModel 暴露的不可变状态与副作用流。
3. **铁律三：Feature 间受控协作，严禁私自横向耦合**
   - `feature/A` 严禁私自导入 `feature/B/ui/**` 或穿透到其他域的私有实现。
   - 跨 feature 协作仅允许三条受控通道：
     1. 业务域 `data` 层依赖 `feature/portal/data` 暴露的统一认证契约（`PortalSession` / `PortalCredentialRepository`）；
     2. `feature/servicehub/ui` 通过 `ServiceOverviewViewModel`（以及 `PortalAccountViewModel`、`BulletinViewModel`）只读订阅各域本地缓存状态；
     3. 页面跳转全部通过 `core/navigation/Destination` 密封路由解耦。
4. **铁律四：数据层与核心基础设施零表现框架及小组件泄漏**
   - `feature/*/data/`、`core/network/`、`core/storage/`、`core/sync/`、`core/account/`、`core/di/` 严禁导入 `androidx.compose.*`、`com.wild0408.nanxinshiguang.widget.*` 或旧 `ui.*`。
   - 数据层需要触发桌面小组件刷新时，通过 `core/common/WidgetRefreshTrigger` 端口接口反向注入（Android 实现位于 `widget/AndroidWidgetRefreshTrigger.kt`）。
   - 所有 `*Parser.kt` 必须保持纯 Kotlin/JVM 函数，不依赖 `Context`、网络客户端或本地文件系统。
5. **铁律五：基础设施单出口与零历史遗留**
   - 全仓统一使用 `HttpClientFactory` / `CampusRequest`、`JsonFileStore<T>`、`SecureCrypto`、`AppLog`、`AppDispatchers`、`AppCoroutineScope`、`NexioIcon` 与 `core/ui/components/` 脚手架。
   - 严禁出现 `X509TrustManager`、非 `AppLog` 的 `android.util.Log`、`androidx.compose.material3.*`、`GlobalContext.get()` / `KoinPlatform.getKoin()`、`<domain-config>`、`*.android.kt`、`runBlocking`（数据与核心层）、`SharedPreferences`（数据与核心层）及任何非四分顶层包目录。

### 2.3 自动化架构守卫（`ArchitectureBoundaryTest` — 13 条规则全仓零违例）

`app/src/test/kotlin/com/wild0408/nanxinshiguang/ArchitectureBoundaryTest.kt` 随 `:app:testDebugUnitTest` 每次执行。以下全部 **13 条规则均已达成零违例（基线白名单全部归零，全仓强约束）**，任何新增违规立即阻断测试：

| # | 测试规则方法名 | 强约束校验内容 | 当前状态 |
|---|---|---|---|
| 1 | `uiLayerMustNotInjectDataOrInfraDirectly` | `ui/`、`core/ui/`、`core/navigation/`、`feature/*/ui/`（非 ViewModel）严禁 `koinInject` 任何 `*Repository`/`*Api`/`*Client`/`*Gateway`/`*Detector`/`*Database`/`*Dao`/`PortalSession`/`OnboardingBackgroundSyncer` | 已达成零违例（全仓强约束） |
| 2 | `dataLayerMustNotDependOnComposeOrWidgetOrUi` | `data/`、`feature/*/data/`、`core/network/`、`core/storage/`、`core/sync/`、`core/account/`、`core/di/` 严禁导入 `androidx.compose.*`、`com.wild0408.nanxinshiguang.widget.*`、`com.wild0408.nanxinshiguang.ui.*` | 已达成零违例（全仓强约束） |
| 3 | `toolAndCoreMustNotDependOnViewModels` | `tool/`、`core/common/`、`core/network/`、`core/storage/`、`core/sync/`、`core/account/`、`core/platform/` 严禁导入 `.ui.viewmodel.*` 或任何 `*ViewModel` | 已达成零违例（全仓强约束） |
| 4 | `noTrustAllX509TrustManager` | 全仓生产源码严禁出现 `X509TrustManager` | 已达成零违例（全仓强约束） |
| 5 | `noDirectAndroidUtilLogOutsideAppLog` | 除 `AppLog*.kt` 外，全仓生产源码严禁导入或直接调用 `android.util.Log` | 已达成零违例（全仓强约束） |
| 6 | `noMaterial3ImportsInUi` | UI 层（`ui/`、`core/ui/`、`core/navigation/`、`feature/*/ui/`）严禁 `import androidx.compose.material3.*` | 已达成零违例（全仓强约束） |
| 7 | `noGlobalKoinLookupInData` | `data/`、`core/`、`feature/*/data/` 严禁调用 `GlobalContext.get(` 或 `KoinPlatform.getKoin(` | 已达成零违例（全仓强约束） |
| 8 | `networkSecurityConfigMustNotHaveDomainConfig` | `app/src/main/res/xml/network_security_config.xml` 严禁包含 `<domain-config` | 已达成零违例（全仓强约束） |
| 9 | `noLegacyKmpAndroidSuffixFiles` | 全仓生产源码严禁存在历史 KMP `*.android.kt` 后缀文件 | 已达成零违例（全仓强约束） |
| 10 | `noRunBlockingInDataOrCore` | `data/`、`core/`、`feature/*/data/` 严禁出现 `runBlocking` | 已达成零违例（全仓强约束） |
| 11 | `noSharedPreferencesInDataOrCore` | `data/`、`core/`、`feature/*/data/` 严禁出现 `SharedPreferences` 或 `getSharedPreferences` | 已达成零违例（全仓强约束） |
| 12 | `noLegacyTopLevelPackages` | `app/src/main/kotlin/com/wild0408/nanxinshiguang/` 下顶层目录必须且仅包含 `core`、`feature`、`service`、`widget` | 已达成零违例（全仓强约束） |
| 13 | `noGiantKotlinFilesOver1200Lines` | 全仓（`:app` + `:shared` + `:ui-shared`）生产 Kotlin 源码单文件 CI 硬上限 **1,200 行**（防止巨石文件回归；UI 400–600 行 / Data 500–700 行为按职责评审的软基线，不强迫机械按行切分） | 已达成零违例（全仓强约束） |

---

## 3. Koin 依赖注入规范

### 3.1 单一根扫描与模块分层

- **唯一 `@ComponentScan`**：全工程只在根包 `MyApplication.kt` 的 `AppModule` 上声明唯一一次 `@ComponentScan("com.wild0408.nanxinshiguang")`，并通过 `@Module(includes = [SharedModule::class, DatabaseModule::class, DataStoreModule::class])` 显式装配 `core/di/` 下的三个子模块，再由 `@KoinApplication(modules = [AppModule::class]) class ScheduleAppConfig` 启动容器。**严禁**在任何子模块上重复声明 `@ComponentScan`。
- **注解优先**：
  - 单实现且构造参数可由容器直接解析的 `Repository`、协调器、工具类标注 `@Single`（需绑定接口或基类时使用 `@Single(binds = [...])`）；
  - 所有 ViewModel 标注 `@KoinViewModel`；
  - 第三方实例与命名依赖集中在 `core/di/`：
    - `SharedModule`：API 客户端、网络探测器、`CampusVpnGateway`、`VpnAuthClient`、`PortalSession`、`UpdateCoordinator`、`FileSystem`、`@Named("FilesDir")` / `@Named("CacheDir")`；
    - `DatabaseModule`：`MainAppDatabase`、`WidgetDatabase` 及其全部 Room DAO；
    - `DataStoreModule`：Wire Proto（`ScheduleGridStyleProto`）与全部命名 `DataStore<Preferences>`；
    - `PlatformServices`：`AppStorage`（`AndroidAppStorage`）、`@Named("AppVersionCode")`、`@Named("AppVersionName")`。
- **WorkManager 集成**：`MyApplication` 实现 `Configuration.Provider` 并唯一挂载 `KoinWorkerFactory`，避免重复初始化竞态。

### 3.2 零服务定位器与 `CampusVpnRuntimeBridge` 破环

- **禁止服务定位器**：`core/**`、`feature/*/data/**` 中严禁使用 `GlobalContext.get()` 或 `KoinPlatform.getKoin()`（由 `noGlobalKoinLookupInData` 强校验）。仅 Android 框架直接实例化的入口（`MyApplication`、`MainActivity`、`BroadcastReceiver`、`AppWidgetProvider`、`TileService`）允许在最外层获取依赖。
- **使用 Koin 托管桥接器破除构造期环路**：在统一门户与校园 VPN 链路中，`PortalSession` 访问双创/图书馆等域时需要按需走 `CampusVpnGateway`，而 `VpnAuthClient` 换取隧道凭据又需要复用 `PortalSession` 的会话 Cookie。工程通过 `core/network/CampusVpnRuntimeBridge`（`@Single`）在 Koin 图内优雅破环，零全局静态定位器：

```mermaid
flowchart LR
    CRED["PortalCredentialRepository"] --> SESSION["PortalSession"]
    DET["CampusNetworkDetector"] --> SESSION
    BRIDGE["CampusVpnRuntimeBridge (@Single)"] --> SESSION
    SESSION --> VPNAUTH["VpnAuthClient"]
    CRED --> VPNAUTH
    VPNAUTH --> GW["CampusVpnGateway (@Single createdAtStart=true)"]
    GW -.attachGateway.-> BRIDGE
```

- `SharedModule.providePortalSession` 仅注入 `PortalCredentialRepository`、`CampusNetworkDetector` 与 `CampusVpnRuntimeBridge`；
- `SharedModule.provideCampusVpnGateway` 标注 `@Single(createdAtStart = true)`，在 Koin 启动装配期创建由 `KotlinVpnTunnel` 驱动的 `CampusVpnGateway`，绑定 `tunnel.onTunnelDead = { gateway.invalidate(it) }`，并立即调用 `vpnRuntimeBridge.attachGateway(gateway)` 完成挂载。

### 3.3 平台与共享代码归属

| 目录 | 代码归属 |
| --- | --- |
| `shared/src/commonMain/.../feature` | 业务模型、协议解析和跨端仓库。禁止依赖 Compose 或宿主类型。 |
| `ui-shared/src/commonMain/.../feature` | 按业务放置可复用的页面、组件和展示逻辑。 |
| `ui-shared/src/commonMain/.../app` | `MultiplatformAppGraph` / `LocalMultiplatformApp` 承载纯 Kotlin 依赖图；`MainTabScaffold` 管理四端主导航、页面预热和背景采样；`SharedMainTabShell` 绑定跨端数据，`@Serializable SharedRoute` 定义类型安全二级路由，`NanxinMultiplatformRoot` 负责组装与路由栈。 |
| `ui-shared/src/commonMain/.../core/ui/viewmodel` | `SharedFeatureViewModels.kt` 托管官方 KMP `androidx.lifecycle.ViewModel` 基类（`SharedBusMapViewModel`、`SharedFreeClassroomViewModel`、`SharedLibraryViewModel`、`SharedBulletinViewModel`、`SharedBulletinDetailViewModel`、`SharedCampusMapViewModel`、`SharedElectricityViewModel`、`SharedExpressViewModel`、`SharedCampusCardViewModel`），同时服务于 KMP 端 `viewModel(key = ...)` 与 Android 端 `@KoinViewModel` 子类。 |
| `app/src/main/.../core/navigation` | Android 的 `AppRouter` 处理深链、返回栈和更新提示，通过 `MainTabScaffold` 注入页面，并通过 `DestinationRouteBridge` 与跨端 `SharedRoute` 保持编译期穷尽映射。保留 Room、DataStore 和现有持久化路径，避免同时写入两套存储。 |
| `desktopApp`、`iosApp`、`ohosApp` | 挂载共享根入口，承接窗口、系统交互和生命周期。鸿蒙的 Kotlin 适配位于 `ohos/src/ohosMain`。 |

新增能力先确认宿主是否可用。通过 `PlatformUiHost` 和能力标记注入平台行为，通用算法留在共享层。Android 的短信权限、通知监听、微件、磁贴和后台任务仍由 `:app` 管理。

---

## 4. MVVM 与单向数据流（UDF）规范

### 4.1 状态与副作用契约

- **状态（State）**：每个 ViewModel 对外暴露只读不可变状态流（`StateFlow<XxxUiState>` 或领域状态流），使用内部 `MutableStateFlow.asStateFlow()` 或 `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialState)`。
- **副作用（Effect）**：一次性事件（Toast 提示、导航跳转、打开系统浏览器、触发震动、关闭弹层）**应该**通过 `Channel<XxxUiEffect>(Channel.BUFFERED)` + `receiveAsFlow()`（或等价一次性事件流）发出，由 UI 在 `LaunchedEffect` 中消费。**严禁**将一次性弹窗/跳转长期滞留在 `UiState` 中。
- **用户意图（Intent）**：UI 仅通过明确方法（如 `refresh()`、`loadLocalCaches()`、`refreshNetworkProbe()`）向 ViewModel 上报事件，禁止在 Composable 内直接拼装业务请求写回 Repository。
- **完备状态建模**：数据页状态必须显式区分：
  - `initialLoading`（无缓存首载）
  - `refreshing`（保留已有快照的增量刷新）
  - `data`（缓存或最新快照，附带更新时间）
  - `empty`（确认成功但业务无记录）
  - `requiresBinding` / `NotLoggedIn`（未绑定或登录失效）
  - `error`（可诊断的错误分类与可操作中文提示）
  - `submitting`（写操作互斥态）
  - **严禁**用一个布尔位兼任首载、下拉刷新与提交态，**严禁** catch `Throwable` 后返回空列表伪装成功。

### 4.2 文件组织与体量护栏

单文件体量采用**「软评审基线 + 1,200 行 CI 硬上限」**双层治理（CI 由 `ArchitectureBoundaryTest.noGiantKotlinFilesOver1200Lines` 强制守护）：

| 文件类型 | 命名与归属规则 | 软评审基线（按职责拆分） | CI 硬上限 | 超限拆分方式 |
|---|---|---|---|---|
| `ViewModel` | **一文件一 VM**，文件名与类名一致（`FooViewModel.kt` -> `class FooViewModel`） | ≤ 450 行 | 1,200 行 | 状态类抽至 `FooUiState.kt`；复杂编排/归并算法下沉至同域纯 helper（如 `ScheduleCourseMerger.kt`）；禁止多页面共用巨型 VM |
| `Screen` / UI | 位于 `feature/<domain>/ui/<Feature>Screen.kt` | 400–600 行 | 1,200 行 | 按视觉区块拆分至同包组件文件（`Cards`、`Sheets`、`Chart` 等），主 Screen 只负责脚手架、状态收集与槽位组装 |
| `Repository` / Data | 位于 `feature/<domain>/data/<Feature>Repository.kt` | 500–700 行 | 1,200 行 | 数据模型归 `*Models.kt`，解析归 `*Parser.kt`，传输/协议归 `*Transport.kt` / `*Http.kt` / `*Api.kt`，JSON 快照读写委托 `JsonFileStore<T>` 或 Room DAO |

**务实文件拆分四原则**：
1. **固定角色命名**：UI 侧统一按 `Screen` / `Cards` / `Sheets` / `Chart` 角色命名，数据侧统一按 `Models` / `Parser` / `Transport` / `Repository` 角色命名，避免泛化 `Helper`/`Utils` 堆积。
2. **`internal` + 领域前缀可见性**：拆出的同域子文件默认使用 `internal` 可见性并携带领域前缀（如 `GradeCenterCards`、`PortalHttpTransport`、`WeeklyScheduleSheets`），防止内部符号泄漏到跨模块公共 API。
3. **单向 `@Immutable` Props**：UI 子组件仅接收 `@Immutable` 数据快照与回调 Lambda，严禁在子组件中注入 `ViewModel` 或持有可变业务状态。
4. **按职责而非按行数机械切分**：内聚性高的文件不因接近软基线而被强行拆碎；仅在存在清晰独立职责边界或逼近 1,200 行 CI 硬上限时拆分。

---

## 5. 网络、校园 VPN 与 TLS 安全规范

### 5.1 统一 `HttpClientFactory` 与全 `suspend` `CampusRequest`

- **唯一直连工厂 `core/network/HttpClientFactory`**：
  - 提供 `HttpClientFactory.defaultJson`（`Json { ignoreUnknownKeys = true }`）与 `HttpClientFactory.createDirectClient(...)`，统一配置连接/请求/Socket 超时（默认 10s/15s/15s）、可选 JSON `ContentNegotiation`、受控重定向及 CIO endpoint Keep-Alive/重试参数，并始终使用系统默认 TLS 证书校验。
  - **严禁**业务模块私自裸建忽略证书校验的客户端。
- **全 `suspend` 校园路由入口 `core/network/CampusRequest`（零 `runBlocking`）**：
  - `CampusRequest` 为原生挂起（`suspend`）校园路由执行器，提供 `openConnection(...)` 与 `executeWithConnection(...)`；路由判定、校内网探测、隧道协商（`gateway.ensureReady()`）与失效重建（`gateway.invalidate(engineId)`）全链路挂起在 IO 调度器执行，彻底无 `runBlocking`（由 `noRunBlockingInDataOrCore` 强约束）。
  - **隧道失败与业务错误隔离**：`CampusRequest.executeWithConnection` 仅在走隧道且抛出传输层 `IOException` 时挂起失效旧引擎并重建重试 1 次，消除后台唤醒命中死隧道导致的首刷失败；业务 HTTP 4xx/5xx 响应通过返回值交由调用方处理，绝不误杀健康隧道。
  - 隧道不可用或建连失败时记录脱敏日志（`AppLog.w`）并安全降级直连，由目标返回真实错误。

### 5.2 精确主机白名单 `CampusRoutePolicy`

- `core/network/CampusRoutePolicy.needsTunnel(host)`（判定“目标主机是否需要隧道”）与 `CampusNetworkDetector`（探测“当前是否处于校内直连网络”，实现为 `AndroidCampusNetworkDetector`）严格正交。
- **精确 host 白名单（严禁通配）**：当前仅收纳实测校外受限的精确校园业务域：
  - `bulletin.nuist.edu.cn`（信息公告详情）
  - `elib.nuist.edu.cn`（图书馆 OPAC 与借阅）
  - `cxxf.nuist.edu.cn`（双创学分系统）
  - `cxcyjy.nuist.edu.cn`（双创换票平台）
- **引导与认证域强制直连**：`CampusRoutePolicy.VPN_CONTROLLER_HOST`（`client.vpn.nuist.edu.cn`）及 `authserver` 等统一认证域必须保持直连；**严禁**配置 `*.nuist.edu.cn` 后缀通配，否则建隧道与 CAS 登录互为前提形成死锁。
- 变更白名单必须同步更新 `core/network/CampusRoutePolicyTest.kt`，覆盖大小写、显式端口、伪造后缀域名与外域用例。

### 5.3 TLS 安全与 `network_security_config.xml` 绝对红线

- **严格系统证书校验（零 `trustAll`）**：全工程严禁出现自定义 `X509TrustManager`（由 `noTrustAllX509TrustManager` 强约束）、信任全部证书的 `SSLContext` 或放行任意主机的 `HostnameVerifier`。所有 HTTPS 连接必须执行完整的系统证书链与主机名校验。
- **`network_security_config.xml` 禁止 `<domain-config>` 红线**（由 `networkSecurityConfigMustNotHaveDomainConfig` 强约束）：
  - `app/src/main/res/xml/network_security_config.xml` 必须仅保留全局 `<base-config cleartextTrafficPermitted="false">` 与 `<certificates src="system" />`。
  - **绝对禁止在该文件中添加任何 `<domain-config>`**。原因：Android 的 `RootTrustManager` 一旦检测到存在按域名配置（`hasPerDomainConfigs() == true`），就会强制拒绝不带 `hostname` 参数的 `checkServerTrusted(X509Certificate[], String)` 重载并抛出 `CertificateException`。Ktor CIO 的 `TLSClientHandshake` 正是调用该重载，因此添加 `<domain-config>` 会导致应用内所有 Ktor HTTPS 请求全线失败，而浏览器/OkHttp 表面正常。
  - 历史明文源（如校园公交 `http://www.ns-res.cn`、`http://47.96.16.23:8080`）通过 Ktor CIO 原始 Socket 通信，不受 Android `HttpURLConnection`/`WebView` 明文策略检查限制，因此严禁为迁就明文服务而放宽全局明文策略或新增 `<domain-config>`。

---

## 6. 持久化分层、账号隔离与实时刷新治理

### 6.1 四级持久化分层

| 层级 | 技术载体 | 适用场景 | 强制要求 |
|---|---|---|---|
| **L1 关系型数据** | Room 3 (`core/storage/db/main/MainAppDatabase` & `core/storage/db/widget/WidgetDatabase`) | 课表、课程实例、作息表、成绩表、电费历史、一卡通缓存、小组件快照 | 导出 `schemas/` 并维护 `DatabaseMigrations.kt`；DAO 全 `suspend` / `Flow` |
| **L2 轻量配置与元数据** | Jetpack DataStore（`core/di/DataStoreModule.kt`：Wire Proto `ScheduleGridStyleProto` + 命名 `DataStore<Preferences>`） | 应用设置、外观样式、每日一言、接口配置、门户/PU 凭据元数据、劳动分/学业摘要/场馆偏好 | 仅异步协程读写；Wire schema 定义在 `app/src/main/proto/` |
| **L3 整块文档快照缓存** | 统一 `JsonFileStore<T>`（`core/storage/JsonFileStore.kt`） | 公告状态、校园地图 POI 等整块 JSON 文档持久化 | 内置 `Mutex` + `AppDispatchers.io` + `<file>.tmp` 原子替换（`readOrNull()` / `write()` / `delete()`），防半写损坏 |
| **L4 高敏凭据存储** | `SecureCrypto`（`core/storage/SecureCrypto.kt`） | 统一门户/PU 凭据、Passkey、加密业务缓存（Android Keystore `AES/GCM/NoPadding`；跨设备迁移使用 PBKDF2 口令派生 `PasswordCryptoResult`） | 密文落盘；在 `backup_rules.xml` / `data_extraction_rules.xml` 中排除云备份 |

**持久化硬约束**：
1. **严禁构造器同步磁盘 I/O**：Repository / Store 禁止在 `init {}` 或构造函数中同步读文件或解码 JSON；必须以内存默认值起态并通过 `suspend` 方法或异步协程懒加载。
2. **数据层与核心层零 `SharedPreferences`**：`core/**`、`feature/*/data/**` 严禁出现 `SharedPreferences` 或 `getSharedPreferences`（由 `noSharedPreferencesInDataOrCore` 强约束）。
3. **优先复用 `JsonFileStore<T>`**：整块 JSON 文件缓存一律使用 `JsonFileStore<T>`，避免在业务仓库中手写裸 `File.writeText` / `readText`。

### 6.2 `AccountSessionCoordinator` 与 `AccountScopedStore` 账号隔离契约

为彻底根治账号切换、解绑后的「串号」与「幽灵缓存」，所有按统一身份认证账号隔离的本地缓存仓库实现 `core/account/AccountScopedStore`，由 `core/account/AccountSessionCoordinator`（Koin 绑定 `DefaultAccountSessionCoordinator`）统一治理：

```kotlin
package com.wild0408.nanxinshiguang.core.account

interface AccountScopedStore {
    val storeName: String
    suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String)
    suspend fun onAccountUnbound()
}
```

- **显式注入、零反射、零服务定位器**：`DefaultAccountSessionCoordinator` 通过构造器显式聚合全部 6 个统一门户作用域仓库（`ExamScheduleRepository`、`InnovationCreditRepository`、`AcademicSummaryRepository`、`GradeRepository`、`CampusCardRepository`、`LaborScoreRepository`）；新增账号作用域仓库时同步在 `DefaultAccountSessionCoordinator` 中显式注册。
- **精确区分同账号重绑与跨账号切换**：
  - `onAccountBound(studentId)`：首次绑定或同账号重绑时，保留按账号隔离的本地缓存且**不递增** `accountEpoch`；跨账号切换（含「解绑 A -> 绑定不同账号 B」）时，在 `transitionMutex` 下原子递增 `accountEpoch`、更新 `activeAccountId`，并逐一调度各 `AccountScopedStore.onAccountSwitched(previousAccountId, newAccountId)` 清理旧账号数据。
  - `onAccountUnbound()`：原子递增 `accountEpoch`、清空 `activeAccountId`，并调度全部 `AccountScopedStore.onAccountUnbound()` 清理内存态与敏感状态；单个 store 异常时记录 `AppLog.w` 并隔离，不阻塞其余 store 清理。
- **防旧请求回写（`accountEpoch` 校验）**：异步刷新协调器（如 `RealtimeServiceRefreshCoordinator`）在拉取远程数据前捕获 `accountEpoch`，写回缓存前再次核对 `accountEpoch` 是否变化；若会话代际已变则直接丢弃结果，绝不污染新账号。

### 6.3 实时服务刷新治理（`RealtimeServiceRefreshCoordinator`）

`core/sync/RealtimeServiceRefreshCoordinator.kt`（Koin 绑定 `DefaultRealtimeServiceRefreshCoordinator`）统一接管应用回到前台（`MainActivity` 触发 `refreshOnAppStart()`）时的服务数据静默刷新：
- **5 分钟 TTL 冷却**：默认冷却窗口 `DEFAULT_MIN_REFRESH_INTERVAL_MS = 5 * 60 * 1000L`；冷却期内自动跳过重复前台刷新，传入 `force = true`、调用 `resetCooldown()` 或检测到 `accountEpoch` 变化时立即放行；
- **并发防重与单源隔离**：通过 `refreshMutex.tryLock()` 去重并发前台触发；按顺序独立刷新一卡通（`CampusCardRepository`）、电费（`ElectricityRepository`）、成绩（`PortalSession` + `GradeRepository`）与考试安排（`ExamScheduleRepository`），单源异常仅记 `AppLog.w` 并保留本地缓存；
- **会话代际守卫**：刷新过程中若 `accountEpoch` 发生变化，丢弃旧账号成绩写入并立即重置冷却窗口供新账号刷新。

---

## 7. UI 纯净度规范（100% NexioUI + SoftGlass）

1. **零 Material 3**：全工程 UI 层彻底禁止 `import androidx.compose.material3.*`（由 `noMaterial3ImportsInUi` 强约束）。所有文本、卡片、按钮、图标按钮、开关、弹窗、底栏与顶栏一律使用 `com.haooz.nexioui.*` 与 `core/ui/` 封装；图标渲染使用 `core/ui/components/NexioPrimitives.kt` 中的纯 Compose Foundation 原语 **`NexioIcon`**，图标资源按 [NexioUI 图标按需移植规范](NexioUI图标按需移植规范.md) 引入。
2. **统一页面脚手架（`core/ui/components/`）**：
   - **一级 Tab 页面**（今日课表、周课表、服务、设置）必须使用 `MainTabScaffold`，将内容层录入主壳传入的 `contentBackdrop`，供悬浮液态玻璃底栏与顶部 `ProgressiveBlurTopBar` 采样，避免采样循环。
   - **二级功能页面**必须使用 `DocumentPageScaffold`，统一接管 `CollapsibleTopAppBar`、`SharedScrollBehavior`、`LayerBackdrop`、`LocalOverScrollState`、`LocalOverlayDialogBackdrop`、系统安全区（IME / 状态栏 / 导航栏）与返回按钮。
3. **Backdrop 与材质渲染铁律**：
   - `Modifier.background(NexioTheme.colorScheme.surface)` **必须位于** `Modifier.layerBackdrop(...)` **之后**，保证纯色底采样 coverage 恒为 1；
   - `NexioMaterial.isNone()` 时必须短路 `layerBackdrop` 且令 `LocalOverlayDialogBackdrop` 为 `null`，避免无材质模式下产生额外离屏绘制；
   - **严禁**业务页面自行创建第二套 `LayerBackdrop` 或复制私有模糊/玻璃着色器逻辑。
4. **滚动、动效与无障碍**：
   - 滚动容器配合 `Modifier.overScrollVertical().nestedScroll(scrollBehavior.nestedScrollConnection)`；
   - 卡片与按钮使用统一动效原语（`core/ui/components/MotionPrimitives.kt`），触控热区满足无障碍基线，避免图标 `contentDescription` 与卡片文本重复播报，关键数值使用等宽数字（`fontFeatureSettings = "tnum"`）。

---

## 8. 并发、日志、测试与 PR 门禁

### 8.1 并发与协程治理

- **统一调度器注入 `AppDispatchers`（`core/common/AppDispatchers.kt`）**：

```kotlin
interface AppDispatchers {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}
```

  默认由 `@Single class DefaultAppDispatchers` 注入；Repository、Store 与同步组件通过构造器注入 `AppDispatchers`，确保单元测试可无缝切换测试调度器。
- **进程级作用域注入 `AppCoroutineScope`（`core/common/AppCoroutineScope.kt`）**：由 Koin 提供 `@Single class AppCoroutineScope(dispatchers: AppDispatchers) : CoroutineScope`（`SupervisorJob() + dispatchers.io`），供应用级后台任务与预热使用。**严禁**在业务类中私建野作用域或使用 `GlobalScope`。
- **取消协作**：所有 `try / catch (e: Exception)` 必须显式放行 `CancellationException`（`if (e is CancellationException) throw e`）。

### 8.2 统一日志 `AppLog` 与隐私红线

- 全工程统一通过 `core/common/AppLog`（`v` / `d` / `i` / `w` / `e`）输出日志，**严禁**直接调用 `android.util.Log.*`（由 `noDirectAndroidUtilLogOutsideAppLog` 强约束）或 `println`。`AppLog.v` / `AppLog.d` 默认仅在 `BuildConfig.DEBUG` 输出，且底层由 `runCatching` 保护以兼容纯 JVM 单元测试。
- **零敏感信息落日志**：严禁记录真实学号、密码、Passkey、Cookie、Token、完整 CAS 重定向 URL、完整接口响应原文、个人成绩单或一卡通/电费账单明细。允许记录的诊断字段仅限：脱敏 `host`、HTTP 状态码、路由类别（直连/隧道）、耗时（ms）、错误分类与单向哈希摘要。

### 8.3 测试矩阵与 PR CI 门禁

每个 PR 合并前必须满足以下自动化与人工门禁：

| 门禁类型 | 执行项 / 验证内容 | 必须通过 |
|---|---|---|
| **架构守卫** | `ArchitectureBoundaryTest` 全部 **13 条**零违例强约束规则 | 是 |
| **单元测试** | `:app:testDebugUnitTest`（涵盖纯 Parser 正常与畸形 fixture、`CampusRoutePolicyTest`、`JsonFileStoreTest`、`AccountSessionCoordinatorTest`、`RealtimeServiceRefreshCoordinatorTest`、Repository 与逻辑测试） | 是 |
| **编译构建** | `:app:assembleDebug`（发版前附加 `:app:assembleRelease` R8 规则校验） | 是 |
| **格式与补丁检查** | `git diff --check`（无尾随空格与冲突标记） | 是 |
| **真机回归（涉及网络/VPN/UI 变更时）** | 校内 Wi-Fi、校外蜂窝、网络切换断网恢复、账号切换解绑、深色模式、大字号与 TalkBack 无障碍检查 | 按变更范围 |

> 校园服务首页聚合规则、具体接入步骤、可直接复用的 Kotlin 代码模板及合入 Checklist，请参阅配套子规范：[服务页面与服务接入规范](service-page-and-integration.md)。
